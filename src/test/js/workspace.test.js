const test = require('node:test');
const assert = require('node:assert/strict');

const components = {};
global.document = { cookie: '', addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (name, factory) => { components[name] = factory; } };
global.ListSearch = { matches: (text, fields) => fields.some(value => value.includes(text)) };
require('../../main/resources/static/js/dashboard.js');
require('../../main/resources/static/js/people.js');

const reviewer = id => ({ selectedSchoolId: id, permissions: ['APPROVAL_QUEUE_MANAGE'] });

test('review counts use only the count endpoint and ignore a previous school response', async () => {
    const review = components.dashboardMetric('homework-approvals/count', 'APPROVAL_QUEUE_MANAGE');
    let finish;
    const calls = [];
    global.SchoolApi = { request: (id, method, url) => {
        calls.push([id, method, url]);
        return id === 1 ? new Promise(resolve => { finish = resolve; }) : Promise.resolve(2);
    } };
    const first = review.refresh(reviewer(1));
    await review.refresh(reviewer(2));
    finish(1);
    await first;
    assert.equal(review.value, 2);
    await review.refresh({ selectedSchoolId: 2, permissions: [] });
    assert.equal(review.value, null);
    assert.deepEqual(calls, [
        [1, 'GET', '/api/admin/schools/1/homework-approvals/count'],
        [2, 'GET', '/api/admin/schools/2/homework-approvals/count']
    ]);
});

test('a failed dashboard count can be retried and zero is a valid result', async () => {
    const review = components.dashboardMetric('homework-approvals/count', 'APPROVAL_QUEUE_MANAGE');
    global.SchoolApi = { request: async () => { throw new Error('offline'); } };
    await review.refresh(reviewer(1));
    assert.equal(review.error, true);
    assert.equal(review.loading, false);
    global.SchoolApi.request = async () => 0;
    await review.refresh(reviewer(1));
    assert.equal(review.error, false);
    assert.equal(review.value, 0);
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
});
