const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/notifications.js');

test('a response from the previous school cannot restore its announcements or badge count', async () => {
    const page = createPage();
    const badgeCounts = [];
    page.updateBadge = count => badgeCounts.push(count);
    let resolveFirst;
    const first = new Promise(resolve => { resolveFirst = resolve; });
    const secondItem = { key: 'school-two', read: false };
    SchoolApi.request = schoolId => schoolId === 1
        ? first
        : Promise.resolve({ items: [secondItem], total: 1, unreadCount: 1 });

    const initialLoad = page.selectSchool(1);
    await page.selectSchool(2);
    resolveFirst({ items: [{ key: 'school-one' }], total: 1, unreadCount: 9 });
    await initialLoad;

    assert.equal(page.schoolId, 2);
    assert.deepEqual(page.items, [secondItem]);
    assert.deepEqual(badgeCounts, [1]);
});

test('marking one announcement read refreshes the count for the same school', async () => {
    const page = createPage();
    page.$dispatch = () => {};
    const item = { key: 'exam:7', read: false };
    const requests = [];
    const badgeCounts = [];
    page.updateBadge = count => badgeCounts.push(count);
    SchoolApi.request = async (schoolId, method, path) => {
        requests.push([schoolId, method, path]);
        if (method === 'GET') return { items: [item], total: 1, unreadCount: item.read ? 0 : 1 };
    };

    await page.selectSchool(7);
    await page.markRead(item, { closest: () => ({ querySelector: () => ({}) }) });

    assert.equal(item.read, true);
    assert.equal(page.busyKey, null);
    assert.ok(page.notice);
    assert.deepEqual(requests, [
        [7, 'GET', '/api/me/schools/7/notifications?page=0&size=20'],
        [7, 'PUT', '/api/me/schools/7/notifications/exam%3A7/read'],
        [7, 'GET', '/api/me/schools/7/notifications?page=0&size=20']
    ]);
    assert.deepEqual(badgeCounts, [1, 0]);
});

test('a reminder that disappears before mark-read refreshes the current inbox and badge', async () => {
    const page = createPage();
    page.$dispatch = () => {};
    const item = { key: 'EVENT-9', read: false };
    const badges = [];
    const requests = [];
    page.updateBadge = count => badges.push(count);
    SchoolApi.request = async (_, method, path) => {
        requests.push([method, path]);
        if (method === 'PUT') throw Object.assign(new Error('expired'), { status: 404 });
        return requests.length === 1
            ? { items: [item], total: 1, unreadCount: 1 }
            : { items: [], total: 0, unreadCount: 0 };
    };

    await page.selectSchool(7);
    await page.markRead(item, { closest: () => ({ querySelector: () => ({}) }) });

    assert.deepEqual(page.items, []);
    assert.deepEqual(badges, [1, 0]);
    assert.equal(page.busyKey, null);
    assert.equal(page.error, '');
    assert.deepEqual(requests, [
        ['GET', '/api/me/schools/7/notifications?page=0&size=20'],
        ['PUT', '/api/me/schools/7/notifications/EVENT-9/read'],
        ['GET', '/api/me/schools/7/notifications?page=0&size=20']
    ]);
});

test('event links retain the event key while adding the selected school', () => {
    global.window = { location: { origin: 'https://school.test' } };
    const page = createPage();
    page.schoolId = 7;

    const href = new URL(page.schoolHref('/notifications?event=EVENT-9#details'), window.location.origin);
    assert.equal(href.pathname, '/notifications');
    assert.equal(href.searchParams.get('event'), 'EVENT-9');
    assert.equal(href.searchParams.get('school'), '7');
    assert.equal(href.hash, '#details');
});

test('switching schools clears the event route and ignores a late event response', async () => {
    let replacedPath;
    global.window = {
        location: { origin: 'https://school.test', search: '?event=EVENT-9&school=7' },
        history: { replaceState: (_, __, href) => { replacedPath = href; } }
    };
    const page = createPage();
    page.$store = { nav: { selectedSchoolId: 7 } };
    page.updateBadge = () => {};
    const requests = [];
    let resolveEvent;
    const pendingEvent = new Promise(resolve => { resolveEvent = resolve; });
    SchoolApi.request = (schoolId, method, path) => {
        requests.push([schoolId, method, path]);
        if (path.endsWith('/EVENT-9')) return pendingEvent;
        return Promise.resolve({ items: [], total: 0, unreadCount: 0 });
    };

    const initialLoad = page.init();
    assert.equal(page.loading, true);
    assert.equal(page.eventKey, 'EVENT-9');
    await page.changeSchool(8);
    resolveEvent({ key: 'EVENT-9', title: 'رویداد' });
    await initialLoad;

    assert.equal(page.schoolId, 8);
    assert.equal(page.eventKey, null);
    assert.equal(page.event, null);
    assert.equal(replacedPath, '/notifications?school=8');
    assert.deepEqual(requests, [
        [7, 'GET', '/api/me/schools/7/notifications?size=1'],
        [7, 'GET', '/api/me/schools/7/notifications/EVENT-9'],
        [8, 'GET', '/api/me/schools/8/notifications?page=0&size=20']
    ]);
});

test('a revoked event shows unavailable while temporary failures can be retried', async () => {
    const page = createPage();
    page.updateBadge = () => {};
    let detailOutcome = new Error('temporary failure');
    SchoolApi.request = async (_, __, path) => {
        if (path === '/api/me/schools/7/notifications?size=1') return { unreadCount: 0 };
        if (detailOutcome instanceof Error) throw detailOutcome;
        return detailOutcome;
    };

    await page.selectSchool(7, 'EVENT-9');
    assert.equal(page.eventUnavailable, false);
    assert.equal(page.error, 'temporary failure');

    detailOutcome = { key: 'EVENT-9', title: 'رویداد' };
    await page.loadEvent();
    assert.equal(page.error, '');
    assert.equal(page.event, detailOutcome);

    detailOutcome = Object.assign(new Error('no longer eligible'), { status: 404 });
    await page.selectSchool(7, 'EVENT-9');
    assert.equal(page.event, null);
    assert.equal(page.error, '');
    assert.equal(page.eventUnavailable, true);
});

test('toolbar panel stays idle until opened, filters locally and invalidates a late page after close', async () => {
    const page = createPage(true);
    const oldWindow = global.window;
    global.window = { SchoolApi };
    try {
        let resolve;
        let calls = 0;
        SchoolApi.request = () => { calls++; return new Promise(done => { resolve = done; }); };
        page.init();
        assert.equal(calls, 0);
        page.items = [{ type: 'EXAM' }, { type: 'EVENT' }];
        page.category = 'EVENT';
        assert.deepEqual(page.filtered, [page.items[1]]);
        const pending = page.selectSchool(7);
        page.closePanel();
        resolve({ items: [{ type: 'EXAM' }], total: 1, unreadCount: 1 });
        await pending;
        assert.deepEqual(page.items, []);
        assert.equal(calls, 1);
    } finally {
        global.window = oldWindow;
    }
});

function inboxPair() {
    const page = createPage();
    const panel = createPage(true);
    panel.$refs = { inbox: { open: true } };
    global.window = { SchoolApi };
    const receipts = [];
    const pending = [];
    const button = { closest: () => ({ querySelector: () => ({}) }) };
    let release;
    const delayed = new Promise(resolve => { release = resolve; });
    SchoolApi.request = async (school, method, url) => {
        if (method === 'GET') {
            const items = ['A', 'B', 'C'].map(key => ({ key, read: receipts.includes(key) }));
            return { items, total: items.length, unreadCount: items.filter(i => !i.read).length };
        }
        const key = url.split('/').at(-2);
        if (key === 'A') await delayed;
        receipts.push(key);
    };
    for (const view of [page, panel]) {
        view.updateBadge = count => { view.count = count; };
        view.$dispatch = (name, detail) => {
            assert.equal(name, 'inbox-updated');
            pending.push(page.refreshInbox(detail), panel.refreshInbox(detail));
        };
    }
    return { page, panel, pending, receipts, button, release };
}

test('a panel update during a full-page PUT cannot strand the read lock', async () => {
    const { page, panel, pending, receipts, button, release } = inboxPair();
    await Promise.all([page.selectSchool(5), panel.selectSchool(5)]);
    const first = page.markRead(page.items[0], button);
    await panel.markRead(panel.items[1], button);
    assert.equal(page.busyKey, 'A');
    release();
    await first;
    await Promise.all(pending);
    assert.equal(page.busyKey, null);
    assert.deepEqual([page.count, panel.count], [1, 1]);
    assert.equal(page.items[1].read, true);
    await page.markRead(page.items[2], button);
    await Promise.all(pending);
    assert.deepEqual(receipts, ['B', 'A', 'C']);
    assert.equal(panel.count, 0);
});

test('a successful PUT after panel dismissal refreshes the open page without reviving the panel', async () => {
    const { page, panel, pending, button, release } = inboxPair();
    await Promise.all([page.selectSchool(5), panel.selectSchool(5)]);
    const read = panel.markRead(panel.items[0], button);
    panel.$refs.inbox.open = false;
    panel.closePanel();
    release();
    await read;
    await Promise.all(pending);
    assert.equal(page.count, 2);
    assert.equal(page.items[0].read, true);
    assert.equal(panel.items[0].read, false);
    assert.equal(panel.opener, null);
});

test('an old-school read cannot refresh another school or take its focus', async () => {
    const { page, panel, pending, button, release } = inboxPair();
    await Promise.all([page.selectSchool(5), panel.selectSchool(5)]);
    const read = panel.markRead(panel.items[0], button);
    await Promise.all([page.selectSchool(6), panel.selectSchool(6)]);
    release();
    await read;
    await Promise.all(pending);
    assert.deepEqual([page.count, panel.count], [3, 3]);
    assert.equal(panel.busyKey, null);
});

test('paging resets only the panel scroll and reading moves focus to the item link', async () => {
    const { panel } = inboxPair();
    let focus;
    panel.$nextTick = callback => callback();
    panel.$refs.inboxList = { focus: () => { focus = 'list'; } };
    await panel.selectSchool(5);
    panel.$refs.inbox.scrollTop = 800;
    await panel.load(1);
    assert.equal(panel.$refs.inbox.scrollTop, 0);
    assert.equal(focus, 'list');
    panel.$refs.inbox.scrollTop = 120;
    const button = { closest: () => ({ querySelector: () => ({ focus: () => { focus = 'link'; } }) }) };
    document.activeElement = button;
    await panel.markRead(panel.items[1], button);
    assert.equal(focus, 'link');
    assert.equal(panel.$refs.inbox.scrollTop, 120);
    document.activeElement = null;
});

test('a failed read keeps a row retry and retries the same receipt before any refresh', async () => {
    const { panel, button, receipts } = inboxPair();
    panel.$nextTick = callback => callback();
    await panel.selectSchool(5);
    const send = SchoolApi.request;
    const calls = [];
    SchoolApi.request = async (...args) => {
        calls.push(args.slice(0, 3));
        if (calls.length === 1) throw Object.assign(new Error('unavailable'), { status: 503 });
        return send(...args);
    };
    await panel.markRead(panel.items[1], button);
    assert.deepEqual(panel.readFailure, { key: 'B', message: 'unavailable' });
    assert.equal(panel.error, '');
    assert.equal(panel.retryPage, null);
    await panel.markRead(panel.items[1], button);
    assert.deepEqual(calls[0], [5, 'PUT', '/api/me/schools/5/notifications/B/read']);
    assert.deepEqual(calls[0], calls[1]);
    assert.deepEqual(receipts, ['B']);
    assert.equal(panel.readFailure, null);
});

test('a failed page change focuses its retry and success focuses the requested page', async () => {
    const { panel } = inboxPair();
    let focus;
    panel.$nextTick = callback => callback();
    panel.$refs.retryInbox = { focus: () => { focus = 'retry'; } };
    panel.$refs.inboxList = { focus: () => { focus = 'list'; } };
    await panel.selectSchool(5);
    panel.$refs.inbox.scrollTop = 900;
    const send = SchoolApi.request;
    SchoolApi.request = async () => { throw new Error('offline'); };
    await panel.load(1);
    assert.equal(panel.retryPage, 1);
    assert.equal(panel.page, 0);
    assert.equal(focus, 'retry');
    assert.equal(panel.$refs.inbox.scrollTop, 0);
    SchoolApi.request = send;
    await panel.load(panel.retryPage);
    assert.equal(panel.page, 1);
    assert.equal(panel.error, '');
    assert.equal(focus, 'list');
});
