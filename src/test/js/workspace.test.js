const test = require('node:test');
const assert = require('node:assert/strict');

const components = {};
global.document = { cookie: '', addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (name, factory) => { components[name] = factory; } };
global.ListSearch = { matches: (text, fields) => fields.some(value => value.includes(text)) };
require('../../main/resources/static/js/dashboard.js');
require('../../main/resources/static/js/people.js');

const examViewer = id => ({ selectedSchoolId: id, permissions: ['EXAM_VIEW'] });

test('exam counts use only the count endpoint and ignore a previous school response', async () => {
    const metric = components.dashboardMetric('exams/active-count', 'EXAM_VIEW');
    let finish;
    const calls = [];
    global.SchoolApi = { request: (id, method, url) => {
        calls.push([id, method, url]);
        return id === 1 ? new Promise(resolve => { finish = resolve; }) : Promise.resolve(2);
    } };
    const first = metric.refresh(examViewer(1));
    await metric.refresh(examViewer(2));
    finish(1);
    await first;
    assert.equal(metric.value, 2);
    await metric.refresh({ selectedSchoolId: 2, permissions: [] });
    assert.equal(metric.value, null);
    assert.deepEqual(calls, [
        [1, 'GET', '/api/admin/schools/1/exams/active-count'],
        [2, 'GET', '/api/admin/schools/2/exams/active-count']
    ]);
});

test('a failed dashboard count can be retried and zero is a valid result', async () => {
    const metric = components.dashboardMetric('exams/active-count', 'EXAM_VIEW');
    global.SchoolApi = { request: async () => { throw new Error('offline'); } };
    await metric.refresh(examViewer(1));
    assert.equal(metric.error, true);
    assert.equal(metric.loading, false);
    global.SchoolApi.request = async () => 0;
    await metric.refresh(examViewer(1));
    assert.equal(metric.error, false);
    assert.equal(metric.value, 0);
});

test('member role filter combines with free text before pagination', () => {
    const page = components.peoplePage();
    page.members = ['STUDENT', 'TEACHER', 'TEACHER'].map((roleCode, i) =>
        ({ roleCode, email: 'user' + i, fullName: 'عضو' }));
    page.roleFilter = 'TEACHER';
    page.shown = 1;
    assert.equal(page.remainingCount(), 1);
    page.filterText = 'user2';
    assert.deepEqual(page.visibleMembers(), [page.members[2]]);
    page.filterText = 'user0';
    assert.deepEqual(page.visibleMembers(), []);
    page.roleFilter = '';
    assert.deepEqual(page.visibleMembers(), [page.members[0]]);
});

const response = data => ({ ok: true, json: async () => data });

test('memberships provide custom role filters and a distinct headcount without ROLE_MANAGE', async () => {
    const page = components.peoplePage();
    const rows = [
        { userId: 7, roleCode: 'TEACHER' },
        { userId: 7, roleCode: 'DEPUTY' },
        { userId: 9, roleCode: 'DEPUTY' }
    ];
    global.fetch = async url => url.endsWith('/roles') ? { ok: false, status: 403 } : response(rows);
    await page.changeSchool(1);
    assert.equal(page.memberCount, 2);
    assert.deepEqual(page.filterRoleCodes, ['TEACHER', 'DEPUTY']);
    assert.equal(page.labelFor('DEPUTY'), 'DEPUTY');
    assert.equal(page.roleCodes.includes('DEPUTY'), false);
    page.roleFilter = 'DEPUTY';
    assert.deepEqual(page.visibleMembers(), rows.slice(1));
});

test('changing schools clears the invitation draft and ignores an earlier visit to the same school', async () => {
    const page = components.peoplePage();
    let finish;
    global.fetch = () => new Promise(resolve => { finish = resolve; });
    const first = page.changeSchool(1);
    page.adding = true;
    page.form = { email: 'old@example.com', fullName: 'مدیر', roleCode: 'SCHOOL_ADMIN' };
    page.invite = { link: 'old' };
    page.roleFilter = 'DEPUTY';
    page.customRoles = [{ code: 'DEPUTY' }];
    page.members = [{ userId: 1 }];
    const fresh = [{ userId: 2, roleCode: 'TEACHER' }];
    global.fetch = async url => response(url.endsWith('/roles') ? [] : fresh);
    const second = page.changeSchool(2);
    assert.deepEqual(page.form, { email: '', fullName: '', roleCode: 'STUDENT' });
    assert.equal(page.adding, false);
    assert.equal(page.invite, null);
    assert.equal(page.roleFilter, '');
    assert.deepEqual(page.customRoles, []);
    assert.deepEqual(page.members, []);
    await second;
    await page.changeSchool(1);
    finish(response([{ userId: 1 }]));
    await first;
    assert.deepEqual(page.members, fresh);
});

test('a late creation response cannot send an invite from the new school or close its form', async () => {
    const page = components.peoplePage();
    page.schoolId = 1;
    let finish;
    const calls = [];
    global.fetch = (url, options) => {
        calls.push(url);
        if (options.method === 'POST') return new Promise(resolve => { finish = resolve; });
        return Promise.resolve(response([]));
    };
    const pending = page.addMember();
    await page.changeSchool(2);
    page.adding = true;
    page.form.email = 'new@example.com';
    finish(response({ member: { membershipId: 11, hasPassword: false },
        invitation: { issued: true, emailSent: false, inviteToken: 'stale' } }));
    await pending;
    assert.equal(page.adding, true);
    assert.equal(page.form.email, 'new@example.com');
    assert.equal(page.invite, null);
    assert.equal(page.submitting, false);
    assert.deepEqual(calls, [
        '/api/admin/schools/1/memberships/with-invite',
        '/api/admin/schools/2/memberships',
        '/api/admin/schools/2/roles'
    ]);
});

test('a delayed invitation body cannot expose the previous school’s activation link', async () => {
    const page = components.peoplePage();
    page.schoolId = 1;
    let finish;
    const body = new Promise(resolve => { finish = resolve; });
    global.fetch = async () => ({ ok: true, json: () => body });
    const pending = page.sendInvite({ membershipId: 5 });
    await Promise.resolve();
    global.fetch = async () => response([]);
    await page.changeSchool(2);
    finish({ issued: true, emailSent: false, inviteToken: 'stale' });
    await pending;
    assert.equal(page.invite, null);
    assert.equal(page.error, '');
});

test('adding a member returns the manual activation link in one write and suppresses double submits', async () => {
    const page = components.peoplePage();
    page.schoolId = 3;
    global.location = { origin: 'https://school.test' };
    const writes = [];
    global.fetch = async (url, options) => {
        if (options.method !== 'POST') return response([]);
        writes.push([url, options.headers['X-School-ID']]);
        return response({ member: { fullName: 'سارا', hasPassword: false },
            invitation: { issued: true, emailSent: false, inviteToken: 'example' } });
    };
    await Promise.all([page.addMember(), page.addMember()]);
    assert.deepEqual(writes, [['/api/admin/schools/3/memberships/with-invite', 3]]);
    assert.equal(page.invite.link, 'https://school.test/activate?token=example');
});

test('an earlier list query cannot erase a newly added member in the same school', async () => {
    const page = components.peoplePage();
    page.schoolId = 1;
    let finish;
    global.fetch = () => new Promise(resolve => { finish = resolve; });
    const first = page.load();
    global.fetch = async url => response(url.endsWith('/roles') ? [] : [{ userId: 12 }]);
    await page.load();
    finish(response([]));
    await first;
    assert.equal(page.members[0].userId, 12);
});

test('school links use the current tab even when another tab changed local storage', () => {
    const stores = {};
    let bind;
    global.window = { location: { origin: 'https://school.test' }, matchMedia: () => ({ matches: false }) };
    global.document.documentElement = { dataset: {} };
    global.localStorage = { getItem: key => key === 'selectedSchoolId' ? '2' : null };
    global.Alpine.store = (key, value) => value ? (stores[key] = value) : stores[key];
    global.Alpine.directive = (key, handler) => { if (key === 'school-link') bind = handler; };
    require('../../main/resources/static/js/navbar.js');
    stores.nav.selectedSchoolId = 1;
    let href = '/school-posts?stories#draft';
    const element = { getAttribute: () => href, setAttribute: (_, url) => { href = url; } };
    let refresh;
    bind(element, { expression: '' }, { effect: callback => { refresh = callback; } });
    refresh();
    const url = new URL(href, window.location.origin);
    assert.equal(url.searchParams.get('school'), '1');
    assert.ok(url.searchParams.has('stories'));
    assert.equal(url.hash, '#draft');
    stores.nav.selectedSchoolId = 3;
    refresh();
    assert.equal(new URL(href, window.location.origin).searchParams.get('school'), '3');

    href = '/my-grades';
    bind(element, { expression: '' }, { effect: callback => { refresh = callback; } });
    Object.assign(stores.nav, { selectedRole: 'PARENT', wardId: 8, wardSchoolId: 3 });
    refresh();
    assert.equal(href, '/my-grades?school=3&student=8');
    stores.nav.wardId = 7;
    refresh();
    assert.equal(href, '/my-grades?school=3&student=7');
    stores.nav.selectedRole = 'STUDENT';
    refresh();
    assert.equal(href, '/my-grades?school=3');
    stores.nav.selectedRole = 'PARENT';
    stores.nav.selectedSchoolId = 2;
    refresh();
    assert.equal(href, '/my-grades?school=2');
    href = '/my-invoices';
    bind(element, { expression: '' }, { effect: callback => callback() });
    assert.equal(href, '/my-invoices?school=2');
});

test('mobile links preserve school URLs and never invent a missing role destination', () => {
    const nav = components.schoolNavbar({}, {});
    const link = pathname => ({
        pathname, href: pathname + '?school=9', style: {},
        querySelector: () => ({ textContent: pathname })
    });
    const links = ['/dashboard', '/surveys', '/my-invoices', '/my-grades', '/my-homework'].map(link);
    nav.$root = { querySelectorAll: () => links };
    nav.$nextTick = fn => fn();
    global.location = { pathname: '/my-grades' };
    nav.updateMobileLinks('STUDENT', 9, []);
    assert.deepEqual(nav.pages.map(p => p.path), ['/dashboard', '/my-homework', '/my-grades', '/surveys']);
    links[4].style.display = 'none';
    nav.updateMobileLinks('PARENT', 9, []);
    assert.equal(nav.position, 1);
    assert.deepEqual(nav.pages.map(p => p.href), [
        '/dashboard?school=9', '/my-grades?school=9', '/my-invoices?school=9', '/surveys?school=9'
    ]);
    nav.updateMobileLinks('DEPUTY', 9, []);
    assert.deepEqual(nav.pages.map(p => p.path), ['/dashboard', '/surveys', '/my-invoices', '/my-grades']);
});

test('a late approval count cannot restore a badge after switching schools', async () => {
    const nav = components.schoolNavbar({}, {});
    nav.selectedSchoolId = 1;
    nav.permissions = ['APPROVAL_QUEUE_MANAGE'];
    let finish;
    global.fetch = () => new Promise(resolve => { finish = resolve; });
    const first = nav.refreshPending();
    nav.selectedSchoolId = 2;
    global.fetch = async () => response(3);
    await nav.refreshPending();
    finish(response(8));
    await first;
    assert.equal(nav.pending, 3);
    nav.permissions = [];
    await nav.refreshPending();
    assert.equal(nav.pending, 0);
});

test('opening, failing and cancelling an invitation preserves the list error and retry', async () => {
    const page = components.peoplePage();
    page.schoolId = 1;
    page.$nextTick = fn => fn();
    const button = { focus() {} };
    page.$refs = { addTrigger: button, inviteEmail: button };
    global.fetch = async () => ({ ok: false, json: async () => ({ detail: 'list failed' }) });
    await page.load();
    page.openAdd();
    global.fetch = async () => ({ ok: false, json: async () => ({ detail: 'duplicate' }) });
    await page.addMember();
    assert.equal(page.addError, 'duplicate');
    page.closeAdd();
    assert.equal(page.error, 'list failed');
    page.openAdd();
    assert.equal(page.addError, '');
    page.closeAdd();
    global.fetch = async () => response([]);
    await page.load();
    assert.equal(page.error, '');
});

test('the queue supersedes stale count requests and ignores other schools', async () => {
    const nav = components.schoolNavbar({}, {});
    nav.selectedSchoolId = 7;
    nav.permissions = ['APPROVAL_QUEUE_MANAGE'];
    let finish;
    global.fetch = () => new Promise(resolve => { finish = resolve; });
    const inFlight = nav.refreshPending();
    nav.setPending({ schoolId: 7, count: 2 });
    nav.setPending({ schoolId: 8, count: 5 });
    finish(response(9));
    await inFlight;
    assert.equal(nav.pending, 2);
    nav.permissions = [];
    await nav.refreshPending();
    nav.setPending({ schoolId: 7, count: 1 });
    assert.equal(nav.pending, 0);
});

test('button-only attendance edits block swipes until reverted or saved', () => {
    require('../../main/resources/static/js/attendance.js');
    const page = components.attendancePage();
    const nav = components.schoolNavbar({}, {});
    const original = { studentId: 1, status: null, note: null };
    page.applyRoll({ students: [original] });
    global.document.querySelector = () => page.hasRollChanges() || page.saving;
    assert.equal(nav.swipeBlocked(), false);
    page.setStatus(page.rows[0], 'ABSENT');
    assert.equal(nav.swipeBlocked(), true);
    page.setStatus(page.rows[0], 'PRESENT');
    assert.equal(nav.swipeBlocked(), false);
    page.setStatus(page.rows[0], 'LATE');
    assert.equal(nav.swipeBlocked(), true);
    page.applyRoll({ students: [{ ...original, status: 'LATE' }] });
    assert.equal(nav.swipeBlocked(), false);
    page.rows[0].note = 'late';
    assert.equal(nav.swipeBlocked(), true);
    page.clearRoll();
    assert.equal(nav.swipeBlocked(), false);
});

test('the drawer focuses close and restores the actual opener for either trigger', () => {
    const nav = components.schoolNavbar({}, {});
    const close = {};
    nav.$refs = { drawer: { querySelector: () => close } };
    nav.$root = { querySelector: () => null };
    nav.$nextTick = fn => fn();
    let focused;
    global.window.ModalFocus = {
        focusFirst: (_, target) => { focused = target; },
        restore: target => { focused = target; }
    };
    for (const opener of [{ name: 'burger' }, { name: 'dock' }]) {
        nav.toggleMenu(opener);
        nav.syncMenuFocus(true);
        assert.equal(focused, close);
        nav.menuOpen = false;
        nav.syncMenuFocus(false);
        assert.equal(focused, opener);
    }
});

function editableRoll() {
    require('../../main/resources/static/js/attendance.js');
    const page = components.attendancePage();
    Object.assign(page, { schoolId: 1, classId: '4', day: '2026-10-25', dayText: '2026-10-25', loaded: true });
    global.Calendar = { digits: String };
    require('../../main/resources/static/js/date-input.js');
    global.DateInput = { ...window.DateInput, parse: String, format: String };
    page.applyRoll({ recordable: true, students: [{ studentId: 1, studentName: 'A' }, { studentId: 2, studentName: 'B' }] });
    return page;
}

test('each attendance save sends the latest selection and refreshes the baseline', async () => {
    const page = editableRoll();
    const sent = [];
    global.SchoolApi.request = async (_, method, url, body) => {
        sent.push(body.marks);
        return { recordable: true, students: [{ studentId: 1, studentName: 'A', ...body.marks[0] }, { studentId: 2, studentName: 'B' }] };
    };
    for (const status of ['ABSENT', 'LATE', 'PRESENT']) {
        page.setStatus(page.visibleRows()[0].row, status);
        assert.equal(page.hasRollChanges(), true);
        await page.save();
        assert.equal(page.hasRollChanges(), false);
        assert.equal(page.countOf(status), status === 'PRESENT' ? 2 : 1);
    }
    assert.deepEqual(sent.map(marks => marks.map(mark => mark.status)), [['ABSENT'], ['LATE'], []]);
});

test('edits made during a save follow student IDs and require an explicit second save', async () => {
    const page = editableRoll();
    let finish;
    global.SchoolApi.request = () => new Promise(resolve => { finish = resolve; });
    page.setStatus(page.rows[0], 'ABSENT');
    const first = page.save();
    page.setStatus(page.rows[0], 'LATE');
    page.setStatus(page.rows[1], 'ABSENT');
    page.rows[1].note = 'new note';
    page.rows[1].excused = true;
    finish({ recordable: true, students: [{ studentId: 2 }, { studentId: 1, status: 'ABSENT' }] });
    await first;
    assert.equal(page.hasRollChanges(), true);
    assert.equal(page.countOf('LATE'), 1);
    assert.match(page.notice, /دوباره ثبت کنید/);
    let next;
    global.SchoolApi.request = async (_, method, url, body) => {
        next = body.marks;
        return { recordable: true, students: next };
    };
    await page.save();
    assert.deepEqual(next, [
        { studentId: 2, status: 'ABSENT', excused: true, note: 'new note' },
        { studentId: 1, status: 'LATE', excused: false, note: null }
    ]);
    assert.equal(page.hasRollChanges(), false);
});

test('an old attendance response cannot replace a newly loaded visit to the same roll', async () => {
    const page = editableRoll();
    let finish;
    global.SchoolApi.request = () => new Promise(resolve => { finish = resolve; });
    const first = page.save();
    page.rollSeq++;
    page.applyRoll({ recordable: true, students: [{ studentId: 3 }] });
    page.setStatus(page.rows[0], 'ABSENT');
    finish({ recordable: true, students: [{ studentId: 1 }] });
    await first;
    assert.equal(page.rows[0].studentId, 3);
    assert.equal(page.hasRollChanges(), true);
    assert.equal(page.saving, false);
});

test('tablet sidebar recovers lost focus without moving focus from visible controls', () => {
    require('../../main/resources/static/js/navbar.js');
    const nav = components.schoolNavbar({}, {});
    nav.desktop = true;
    nav.$nextTick = fn => fn();
    const current = {};
    nav.$refs = { drawer: { contains: () => true, querySelector: () => current } };
    const calls = [];
    global.window.ModalFocus = { focusFirst: (_, link) => calls.push(link) };
    global.document.body = {};
    for (const target of [document.body, { getClientRects: () => [] }, { getClientRects: () => [{}] }]) {
        document.activeElement = target;
        nav.syncMenuFocus(false);
    }
    assert.deepEqual(calls, [current, current]);
});

test('saving locks the roll selection while edits to the current students remain possible', async () => {
    const page = editableRoll();
    let finish;
    global.SchoolApi.request = () => new Promise(resolve => { finish = resolve; });
    page.setStatus(page.rows[0], 'ABSENT');
    const save = page.save();
    const select = { value: '5' };
    page.onClassChange(select);
    page.changeDay('2026-10-24');
    assert.equal(select.value, '4');
    assert.equal(page.classId, '4');
    assert.equal(page.day, '2026-10-25');
    assert.equal(page.canSave(), false);
    finish({ recordable: true, students: [{ studentId: 1, status: 'ABSENT' }] });
    await save;
    assert.equal(page.countOf('ABSENT'), 1);
    assert.equal(page.canSave(), true);
});

test('a failed day change invalidates the old roster and cannot submit the previous marks', async () => {
    const page = editableRoll();
    const calls = [];
    global.SchoolApi = {
        request: async (_, method) => { calls.push(method); throw new Error('offline'); },
        messageOf: error => error.message
    };
    page.setStatus(page.rows[0], 'ABSENT');
    let discard;
    page.$dispatch = (_, request) => { discard = request; };
    page.dayText = '2026-10-24';
    page.onDayInput();
    assert.equal(page.dayText, '2026-10-25');
    assert.equal(page.countOf('ABSENT'), 1);
    assert.deepEqual(calls, []);
    discard.proceed();
    assert.equal(page.roll, null);
    assert.equal(page.day, '2026-10-24');
    assert.equal(page.canSave(), false);
    await Promise.resolve();
    assert.equal(page.error, 'offline');
    await page.save();
    assert.deepEqual(calls, ['GET']);
});

test('a slow previous-day roster cannot become valid for another date, class or school', async () => {
    const page = editableRoll();
    for (const [field, next] of [['day', '2026-10-24'], ['classId', '5'], ['schoolId', 2]]) {
        const original = page[field];
        page[field] = next;
        assert.equal(page.canSave(), false);
        page[field] = original;
    }
    let finish;
    global.SchoolApi.request = () => new Promise(resolve => { finish = resolve; });
    const first = page.loadRoll();
    global.SchoolApi.request = async () => [];
    page.changeDay('2026-10-24');
    finish({ recordable: true, students: [{ studentId: 1 }] });
    await first;
    assert.equal(page.roll, null);
    assert.equal(page.canSave(), false);
});

test('active mobile links and school re-selection leave drafts intact', () => {
    const nav = components.schoolNavbar({}, {});
    nav.position = 2;
    let prevented = 0;
    const event = { button: 0, preventDefault() { prevented++; } };
    nav.keepCurrentPage(event, 2);
    nav.keepCurrentPage(event, 1);
    nav.keepCurrentPage({ ...event, ctrlKey: true }, 2);
    assert.equal(prevented, 1);
    nav.selectedSchoolId = 7;
    nav.schoolOpen = true;
    nav.$refs = { discardDialog: {} };
    nav.$root = { querySelector: () => null };
    nav.$nextTick = fn => fn();
    document.querySelector = () => true;
    let applied = 0;
    nav.applySchool = () => { applied++; };
    nav.askDiscard = request => { nav.discardRequest = request; };
    window.ModalFocus = { restore() {} };
    nav.selectSchool(7);
    assert.equal(nav.schoolOpen, false);
    assert.equal(nav.discardRequest, null);
    nav.selectSchool(8);
    nav.closeDiscard(false);
    assert.equal(applied, 0);
    nav.selectSchool(8);
    nav.closeDiscard(true);
    assert.equal(applied, 1);
});

test('the dashboard and menu share one approval result, including retry and a live count', async () => {
    const nav = components.schoolNavbar({}, {});
    nav.selectedSchoolId = 1;
    nav.permissions = ['APPROVAL_QUEUE_MANAGE'];
    const store = Alpine.store('nav');
    const calls = [];
    global.fetch = async url => {
        calls.push(url);
        return calls.length === 1 ? { ok: false, status: 503 } : response(4);
    };
    await nav.refreshPending();
    assert.equal(store.pendingError, true);
    await nav.refreshPending();
    assert.equal(store.pendingError, false);
    assert.equal(nav.pending, 4);
    assert.equal(store.pending, 4);
    nav.setPending({ schoolId: 1, count: 0 });
    assert.equal(store.pending, 0);
    assert.deepEqual(calls, Array(2).fill('/api/admin/schools/1/homework-approvals/count'));
});

test('copy feedback clears on school change even for a pending clipboard request', async t => {
    const page = components.schoolEntryLinks();
    let finish;
    const original = Object.getOwnPropertyDescriptor(global, 'navigator');
    Object.defineProperty(global, 'navigator', {
        configurable: true, value: { clipboard: { writeText: () => new Promise(resolve => { finish = resolve; }) } }
    });
    t.after(() => {
        if (original) Object.defineProperty(global, 'navigator', original);
        else delete global.navigator;
    });
    const pending = page.copy('first');
    page.resetFeedback();
    finish();
    await pending;
    assert.equal(page.successMessage, '');
    const next = page.copy('second');
    finish();
    await next;
    assert.ok(page.successMessage);
    page.resetFeedback();
    assert.equal(page.successMessage, '');
});

test('membership confirmation restores the opener on cancel and on a successful retry', async () => {
    const page = components.peoplePage();
    page.schoolId = 1;
    page.$refs = { confirmModal: {}, addTrigger: {} };
    page.$nextTick = callback => callback();
    const opener = {};
    const restored = [];
    window.ModalFocus = { focusFirst() {}, restore: button => restored.push(button) };
    const member = { membershipId: 5, active: true };
    page.askDeactivate(member, opener);
    page.closeConfirm();
    assert.deepEqual(restored, [opener]);
    page.askDeactivate(member, opener);
    global.fetch = async () => ({ ok: false, json: async () => ({ detail: 'retry' }) });
    await page.deactivate();
    assert.equal(page.confirm.error, 'retry');
    assert.equal(restored.length, 1);
    global.fetch = async () => response([]);
    await page.deactivate();
    assert.equal(page.confirm, null);
    assert.deepEqual(restored, [opener, opener]);
});

test('an unavailable attendance deep link requires an explicit selection even after changing day', async () => {
    const page = editableRoll();
    const calls = [];
    page.initialClass = '11';
    global.SchoolApi.request = async (_, method, url) => {
        calls.push(url);
        return [{ classId: 2 }, { classId: 3 }];
    };
    await page.loadClasses(false);
    assert.equal(page.classId, '');
    assert.equal(page.roll, null);
    assert.equal(page.canSave(), false);
    page.setDay('2026-10-24');
    await page.loadClasses(true);
    assert.equal(page.classId, '');
    assert.equal(calls.length, 2);
    assert.ok(calls.every(url => url.includes('/classes?day=')));
    page.initialClass = '3';
    page.loadRoll = () => { calls.push(page.classId); };
    await page.loadClasses(false);
    assert.equal(calls.at(-1), '3');
    await page.loadClasses(false);
    assert.equal(calls.at(-1), '2');
});

test('attendance uses the active school zone at midnight with the server date as fallback', () => {
    const page = editableRoll();
    const now = new Date('2026-12-28T22:00:00Z');
    page.$root = { querySelector: key => ({ dataset: {
        zone: key.includes('"1"') ? 'Asia/Tehran' : 'UTC', today: '2026-12-28'
    } }) };
    assert.equal(page.schoolToday(now), '2026-12-29');
    page.schoolId = 2;
    assert.equal(page.schoolToday(now), '2026-12-28');
    page.$root.querySelector = () => ({ dataset: { zone: 'invalid', today: '2026-12-29' } });
    assert.equal(page.schoolToday(now), '2026-12-29');
});

test('transient dialog changes do not set or clear the underlying page draft', () => {
    const nav = components.schoolNavbar({}, {});
    const dialogInput = { target: { closest: selector => selector.includes('dialog.edu-dialog') } };
    nav.trackEdit(dialogInput);
    assert.equal(nav.edited, false);
    nav.trackEdit({ target: { closest: () => null } });
    nav.trackEdit(dialogInput);
    assert.equal(nav.edited, true);
});

test('both phone forms share a write lock and a separate dashboard draft survives a panel save', async () => {
    const state = { profilePhone: { saved: '09121111111', submitting: false } };
    const form = components.phoneNumberField();
    const panel = components.phoneNumberField(true);
    form.$store = panel.$store = state;
    panel.$dispatch = (event, previous) => {
        assert.equal(event, 'phone-updated');
        form.syncSavedPhone(previous);
    };
    let reply;
    let writes = 0;
    global.fetch = () => {
        writes++;
        return new Promise(resolve => { reply = resolve; });
    };
    form.phoneNumber = '09122222222';
    const first = form.save();
    assert.equal(panel.submitting, true);
    panel.phoneNumber = '09123333333';
    await panel.save();
    assert.equal(writes, 1);
    form.phoneNumber = '09124444444';
    reply({ ok: true });
    await first;
    assert.equal(form.phoneNumber, '09124444444');
    assert.equal(state.profilePhone.saved, '09122222222');
    const second = panel.save();
    reply({ ok: true });
    await second;
    assert.equal(form.phoneNumber, '09124444444');
    assert.equal(state.profilePhone.saved, '09123333333');
    assert.equal(form.submitting, false);
});

test('the gradebook and roll request the same school day across midnight', () => {
    require('../../main/resources/static/js/grades.js');
    const grades = components.gradesPage();
    const roll = editableRoll();
    const now = new Date('2026-12-28T22:00:00Z');
    grades.schoolId = roll.schoolId = 1;
    grades.$root = roll.$root = { querySelector: () => ({ dataset: { zone: 'Asia/Tehran' } }) };
    assert.equal(grades.todayIso(now), '2026-12-29');
    assert.equal(grades.todayIso(now), roll.schoolToday(now));
});

test('year retry recovers a failed request and rejects a late response from another school', async () => {
    require('../../main/resources/static/js/grades.js');
    const page = components.gradesPage();
    page.schoolId = 1;
    let finish;
    global.fetch = () => new Promise(resolve => { finish = resolve; });
    const old = page.loadCurrentYear();
    page.schoolId = 2;
    global.fetch = async () => ({ ok: false, status: 503 });
    await page.loadCurrentYear();
    assert.equal(page.yearError, true);
    assert.equal(page.noYear, false);
    assert.equal(page.yearLoading, false);
    global.fetch = async () => ({ ok: true, json: async () => ({ current: { code: '1405-1406' } }) });
    await page.loadCurrentYear();
    finish({ ok: true, json: async () => ({ current: null }) });
    await old;
    assert.equal(page.filter.academicYear, '1405-1406');
    assert.equal(page.noYear, false);
    assert.equal(page.yearError, false);
});

test('grade class links follow an accepted change but never a rejected one', () => {
    require('../../main/resources/static/js/grades.js');
    const page = components.gradesPage();
    let href = 'https://school.test/grades?school=1&class=11#book';
    const watchers = {};
    const original = global.window;
    try {
        global.window = {
            location: { get href() { return href; } },
            addEventListener() {},
            history: { replaceState: (_, __, url) => { href = String(url); } }
        };
        page.$store = { nav: { selectedSchoolId: 1 } };
        page.$watch = (key, fn) => { watchers[key] = fn; };
        page.loadClasses = page.loadCourses = page.loadCurrentYear = () => {};
        page.initFilters();
        page.filter.classId = '3';
        watchers['filter.classId']();
        assert.equal(href, 'https://school.test/grades?school=1&class=3#book');
        page.loadedFor = { classId: '3' };
        page.dirtyRows = () => [{}];
        page.filter.classId = '11';
        watchers['filter.classId']();
        assert.equal(page.filter.classId, '3');
        assert.equal(href, 'https://school.test/grades?school=1&class=3#book');
    } finally {
        global.window = original;
    }
});
