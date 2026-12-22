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
