const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/school-posts.js');

function newPage(publisher = false) {
    const page = createPage(publisher);
    page.$refs = {};
    return page;
}

function list(...items) {
    return { items, page: 0, hasNext: false, serverTime: new Date().toISOString() };
}

test('a late feed response cannot restore a previous school’s messages', async () => {
    const page = newPage();
    let resolvePrevious;
    const previous = new Promise(resolve => { resolvePrevious = resolve; });
    SchoolApi.request = schoolId => schoolId === 1 ? previous : Promise.resolve(list({ id: 2 }));

    const firstLoad = page.changeSchool(1);
    await page.changeSchool(2);
    resolvePrevious(list({ id: 1 }));
    await firstLoad;

    assert.equal(page.schoolId, 2);
    assert.deepEqual(page.items, [{ id: 2 }]);
});

test('a late publish response cannot overwrite the new draft after switching schools', async () => {
    const page = newPage(true);
    let resolvePublish;
    const pending = new Promise(resolve => { resolvePublish = resolve; });
    SchoolApi.request = async (schoolId, method, url) => {
        if (method === 'POST') return pending;
        if (url.endsWith('/audiences')) return [{ code: 'STUDENT', displayName: 'دانش‌آموز' }];
        return list({ id: schoolId });
    };

    await page.changeSchool(1);
    Object.assign(page.draft, { title: 'پیام اول', body: 'متن پیام', audience: 'ALL' });
    const publish = page.publishPost();
    await page.changeSchool(2);
    await page.changeSchool(1);
    page.draft.title = 'پیش‌نویس تازه';
    resolvePublish();
    await publish;

    assert.equal(page.draft.title, 'پیش‌نویس تازه');
    assert.equal(page.notice, '');
});

test('expired stories leave the displayed list when visibility is rechecked', async () => {
    const page = newPage();
    const live = { id: 1, expiresAt: new Date(Date.now() + 60_000).toISOString() };
    const expired = { id: 2, expiresAt: new Date(Date.now() - 60_000).toISOString() };
    SchoolApi.request = async (_, __, url) => url.includes('kind=STORY') ? list(live, expired) : list();

    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        assert.deepEqual(page.items, [live]);

        live.expiresAt = expired.expiresAt;
        page.removeExpiredStories();
        assert.deepEqual(page.items, []);
    } finally {
        page.destroy();
    }
});

test('retrying with the same recipient roles reuses the request ID even if their order changes', async () => {
    const page = newPage(true);
    const requestIds = [];
    SchoolApi.request = async (_, method, url, payload) => {
        if (method === 'POST') {
            requestIds.push(payload.requestId);
            if (requestIds.length === 1) throw new Error('Response lost');
        }
        return url.endsWith('/audiences') ? [] : list();
    };
    await page.changeSchool(1);
    Object.assign(page.draft, { title: 'پیام', body: 'متن', audience: 'ROLES', roleCodes: ['STUDENT', 'PARENT'] });
    await page.publishPost();
    page.draft.roleCodes.reverse();
    await page.publishPost();
    assert.match(requestIds[0], /^[0-9a-f]{32}$/);
    assert.equal(requestIds[1], requestIds[0]);
    assert.equal(page.pendingPublication, null);
});

test('a terminal publication retry keeps the draft and waits for a new publish action', async () => {
    const page = newPage(true);
    const publications = [];
    SchoolApi.request = async (_, method, url, payload) => {
        if (method === 'POST') {
            publications.push(payload);
            if (publications.length === 1) throw new Error('Response lost');
            if (publications.length === 2) {
                throw Object.assign(new Error('Post gone'), {
                    status: 404, type: 'https://example.test/errors/school-post-not-found'
                });
            }
        }
        return url.endsWith('/audiences') ? [] : list();
    };

    await page.changeSchool(1);
    Object.assign(page.draft, { title: 'پیام', body: 'متن', audience: 'ALL' });
    await page.publishPost();
    await page.publishPost();

    const [first, retry] = publications;
    assert.deepEqual(retry, first);
    assert.equal(publications.length, 2);
    assert.equal(page.pendingPublication, null);
    assert.equal(page.draft.title, first.title);
    assert.equal(page.draft.body, first.body);
    assert.equal(page.blocked, false);

    await page.publishPost();
    assert.notEqual(publications[2].requestId, first.requestId);
    assert.equal(publications[2].title, first.title);
});

test('permission loss on publish clears the management page and invalidates a pending feed response', async () => {
    const page = newPage(true);
    let resolveRefresh;
    const refresh = new Promise(resolve => { resolveRefresh = resolve; });
    let delayFeed = false;
    SchoolApi.request = async (_, method, url) => {
        if (method === 'POST') {
            throw Object.assign(new Error('Permission revoked'), { status: 403, blocking: true });
        }
        if (url.endsWith('/audiences')) return [];
        return delayFeed ? refresh : list({ id: 1 });
    };

    await page.changeSchool(1);
    Object.assign(page.draft, { title: 'پیام', body: 'متن', audience: 'ALL' });
    delayFeed = true;
    const loading = page.load(0, true);
    await page.publishPost();
    resolveRefresh(list({ id: 2 }));
    await loading;

    assert.equal(page.error, 'Permission revoked');
    assert.equal(page.blocked, true);
    assert.equal(page.canCompose, false);
    assert.equal(page.checkingExpiry, false);
    assert.deepEqual(page.items, []);
    assert.equal(page.draft.title, '');
});

test('a CSRF rejection preserves the announcement draft and request ID for retry', async () => {
    const page = newPage(true);
    const requestIds = [];
    SchoolApi.request = async (_, method, url, payload) => {
        if (method === 'POST') {
            requestIds.push(payload.requestId);
            if (requestIds.length === 1) {
                throw Object.assign(new Error('Token rejected'), { status: 403, blocking: false, csrfRejected: true });
            }
        }
        return url.endsWith('/audiences') ? [] : list({ id: 1 });
    };
    await page.changeSchool(1);
    Object.assign(page.draft, { title: 'پیام', body: 'متن', audience: 'ALL' });
    await page.publishPost();
    assert.equal(page.blocked, false);
    assert.equal(page.draft.body, 'متن');
    assert.deepEqual(page.items, [{ id: 1 }]);
    assert.equal(page.error, 'Token rejected');
    await page.publishPost();
    assert.deepEqual(requestIds, [requestIds[0], requestIds[0]]);
});

test('withdrawal from an unavailable school clears the management page', async () => {
    const page = newPage(true);
    let closed = false;
    page.$refs.withdrawDialog = { close() { closed = true; } };
    SchoolApi.request = async (_, method, url) => {
        if (method === 'DELETE') {
            throw Object.assign(new Error('School unavailable'), {
                status: 404, type: 'https://example.test/errors/school-not-found'
            });
        }
        return url.endsWith('/audiences') ? [] : list({ id: 1 });
    };

    await page.changeSchool(1);
    page.pendingWithdrawal = page.items[0];
    await page.withdrawPost();

    assert.equal(closed, true);
    assert.equal(page.blocked, true);
    assert.equal(page.pendingWithdrawal, null);
    assert.deepEqual(page.items, []);
    assert.equal(page.error, 'School unavailable');
});

test('a browser clock ahead of the server does not hide an active story', async () => {
    const browserNow = Date.now();
    const serverTime = new Date(browserNow - 120_000).toISOString();
    const live = { id: 1, expiresAt: new Date(browserNow - 60_000).toISOString() };
    const page = newPage();
    SchoolApi.request = async (_, __, url) => ({
        ...list(...(url.includes('kind=STORY') ? [live] : [])), serverTime
    });
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        assert.deepEqual(page.items, [live]);
    } finally {
        page.destroy();
    }
});

test('a delayed feed response is revalidated before displaying a story near expiry', async (t) => {
    const serverTime = Date.parse('2026-12-23T12:00:00Z');
    const expiresAt = new Date(serverTime + 1_000).toISOString();
    let elapsed = 0;
    t.mock.method(Date, 'now', () => serverTime + elapsed);
    t.mock.method(performance, 'now', () => elapsed);
    let storyRequests = 0;
    const page = newPage();
    SchoolApi.request = async (_, __, url) => {
        if (!url.includes('kind=STORY')) return list();
        if (++storyRequests === 1) {
            elapsed += 5_000;
            return { ...list({ id: 1, expiresAt }), serverTime: new Date(serverTime).toISOString() };
        }
        return { ...list(), serverTime: new Date(serverTime + elapsed).toISOString() };
    };
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        assert.equal(storyRequests, 2);
        assert.deepEqual(page.items, []);
    } finally {
        page.destroy();
    }
});

test('the publisher counts time spent waiting for audience roles after the feed arrives', async (t) => {
    const serverTime = Date.parse('2026-12-23T12:00:00Z');
    const expiresAt = new Date(serverTime + 1_000).toISOString();
    let elapsed = 0;
    t.mock.method(Date, 'now', () => serverTime + elapsed);
    t.mock.method(performance, 'now', () => elapsed);
    let sendRoles;
    const roles = new Promise(resolve => { sendRoles = resolve; });
    const page = newPage(true);
    page.schoolId = 1;
    page.kind = 'STORY';
    SchoolApi.request = async (_, __, url) => url.endsWith('/audiences') ? roles : {
        ...list({ id: 1, expiresAt }), serverTime: new Date(serverTime).toISOString()
    };
    try {
        const loading = page.load(0);
        await Promise.resolve();
        elapsed += 5_000;
        sendRoles([]);
        await loading;
        assert.deepEqual(page.items, []);
    } finally {
        page.destroy();
    }
});

test('the expiry timer rechecks a displayed story before removing it after a slow feed request', async (t) => {
    const origin = Date.parse('2026-12-23T12:00:00Z');
    const at = offset => new Date(origin + offset).toISOString();
    const story = { id: 1, expiresAt: at(20_000) };
    let elapsed = 0;
    t.mock.method(Date, 'now', () => origin + elapsed);
    t.mock.method(performance, 'now', () => elapsed);
    let requests = 0;
    let resolveRecheck;
    const recheck = new Promise(resolve => { resolveRecheck = resolve; });
    const page = newPage();
    SchoolApi.request = async (_, __, url) => {
        if (!url.includes('kind=STORY')) return list();
        if (++requests === 2) return recheck;
        elapsed = 8_000;
        return { ...list(story), serverTime: at(8_000) };
    };
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        elapsed = 12_000;
        const refresh = page.removeExpiredStories();
        assert.equal(requests, 2);
        assert.deepEqual(page.items, [story]);

        elapsed = 16_000;
        resolveRecheck({ ...list(story), serverTime: at(16_000) });
        await refresh;
        assert.deepEqual(page.items, [story]);
        elapsed = 20_000;
        page.removeExpiredStories();
        assert.deepEqual(page.items, []);
        assert.equal(requests, 2);
    } finally {
        page.destroy();
    }
});

test('a transient recheck failure leaves confirmed active stories visible but access denial clears them', async (t) => {
    const origin = Date.parse('2026-12-23T12:00:00Z');
    const at = offset => new Date(origin + offset).toISOString();
    const uncertain = { id: 1, expiresAt: at(1_000) };
    const active = { id: 2, expiresAt: at(90_000) };
    let elapsed = 0;
    t.mock.method(Date, 'now', () => origin + elapsed);
    t.mock.method(performance, 'now', () => elapsed);
    let requests = 0;
    const page = newPage();
    SchoolApi.request = async (_, __, url) => {
        if (!url.includes('kind=STORY')) return list();
        if (++requests === 1) {
            elapsed = 5_000;
            return { ...list(uncertain, active), serverTime: at(0) };
        }
        const status = requests === 2 ? 503 : 403;
        throw Object.assign(new Error('Feed error'), { status });
    };
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        assert.deepEqual(page.items, [active]);
        assert.equal(page.retryPage, 0);
        assert.equal(page.blocked, false);

        await page.load(page.retryPage, true);
        assert.deepEqual(page.items, []);
        assert.equal(page.blocked, true);
    } finally {
        page.destroy();
    }
});

test('a late recheck cannot extend the lifetime proved by the previous server clock', async (t) => {
    const origin = Date.parse('2026-12-23T12:00:00Z');
    const at = offset => new Date(origin + offset).toISOString();
    const story = { id: 1, expiresAt: at(20_000) };
    let elapsed = 0;
    let requests = 0;
    let sendRecheck;
    const recheck = new Promise(resolve => { sendRecheck = resolve; });
    t.mock.method(Date, 'now', () => origin + elapsed);
    t.mock.method(performance, 'now', () => elapsed);
    const page = newPage();
    SchoolApi.request = async (_, __, url) => {
        if (!url.includes('kind=STORY')) return list();
        if (++requests === 2) return recheck;
        elapsed = 4_000;
        return { ...list(story), serverTime: at(4_000) };
    };
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        elapsed = 16_000;
        const refresh = page.removeExpiredStories();
        assert.deepEqual(page.items, [story]);
        elapsed = 22_000;
        sendRecheck({ ...list(story), serverTime: at(16_000) });
        await refresh;
        assert.deepEqual(page.items, []);
        assert.equal(requests, 2);
    } finally {
        page.destroy();
    }
});

test('resuming after device sleep refreshes the feed even when its monotonic clock paused', async (t) => {
    const origin = Date.parse('2026-12-23T12:00:00Z');
    const story = { id: 1, expiresAt: new Date(origin + 60_000).toISOString() };
    let wall = origin;
    let elapsed = 0;
    let requests = 0;
    t.mock.method(Date, 'now', () => wall);
    t.mock.method(performance, 'now', () => elapsed);
    const page = newPage();
    SchoolApi.request = async (_, __, url) => ({
        ...list(...(url.includes('kind=STORY') && ++requests === 1 ? [story] : [])),
        serverTime: new Date(wall).toISOString()
    });
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        assert.deepEqual(page.items, [story]);
        wall += 600_000;
        elapsed += 100;
        await page.refreshStoriesOnResume();
        assert.equal(requests, 2);
        assert.deepEqual(page.items, []);
    } finally {
        page.destroy();
    }
});

test('returning to the tab removes stories already expired, even during a pending refresh', async (t) => {
    const origin = Date.parse('2026-12-23T12:00:00Z');
    const at = offset => new Date(origin + offset).toISOString();
    const expiredBeforeReturn = { id: 1, expiresAt: at(60_000) };
    const expiresDuringRefresh = { id: 2, expiresAt: at(180_000) };
    const active = { id: 3, expiresAt: at(600_000) };
    let elapsed = 0;
    let requests = 0;
    let sendRefresh;
    const refreshReply = new Promise(resolve => { sendRefresh = resolve; });
    t.mock.method(Date, 'now', () => origin + elapsed);
    t.mock.method(performance, 'now', () => elapsed);
    const page = newPage();
    SchoolApi.request = async (_, __, url) => {
        if (!url.includes('kind=STORY')) return list();
        if (++requests === 2) return refreshReply;
        return { ...list(expiredBeforeReturn, expiresDuringRefresh, active), serverTime: at(0) };
    };
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        elapsed = 120_000;
        const refresh = page.refreshStoriesOnResume();
        assert.equal(requests, 2);
        assert.deepEqual(page.items, [expiresDuringRefresh, active]);

        elapsed = 190_000;
        page.refreshStoriesOnResume();
        assert.equal(requests, 2);
        assert.deepEqual(page.items, [active]);

        sendRefresh({ ...list(expiresDuringRefresh, active), serverTime: at(120_000) });
        await refresh;
        assert.deepEqual(page.items, [active]);
    } finally {
        page.destroy();
    }
});

test('a feed request interrupted by device sleep is repeated before rendering its stories', async (t) => {
    const origin = Date.parse('2026-12-23T12:00:00Z');
    const story = { id: 1, expiresAt: new Date(origin + 60_000).toISOString() };
    let wall = origin;
    let requests = 0;
    t.mock.method(Date, 'now', () => wall);
    t.mock.method(performance, 'now', () => 0);
    const page = newPage();
    SchoolApi.request = async (_, __, url) => {
        if (!url.includes('kind=STORY') || ++requests > 1) return list();
        const beforeSleep = list(story);
        wall += 600_000;
        return beforeSleep;
    };
    try {
        await page.changeSchool(1);
        await page.selectKind('STORY');
        assert.equal(requests, 2);
        assert.deepEqual(page.items, []);
    } finally {
        page.destroy();
    }
});

test('the publisher refreshes a pre-sleep feed if the audience lookup finishes after wake', async (t) => {
    const origin = Date.parse('2026-12-23T12:00:00Z');
    const story = { id: 1, expiresAt: new Date(origin + 60_000).toISOString() };
    let wall = origin;
    let requests = 0;
    let sendRoles;
    const roles = new Promise(resolve => { sendRoles = resolve; });
    t.mock.method(Date, 'now', () => wall);
    t.mock.method(performance, 'now', () => 0);
    const page = newPage(true);
    page.schoolId = 1;
    page.kind = 'STORY';
    SchoolApi.request = async (_, __, url) => url.endsWith('/audiences')
        ? roles : list(...(++requests === 1 ? [story] : []));
    try {
        const loading = page.load(0);
        await Promise.resolve();
        wall += 600_000;
        sendRoles([]);
        await loading;
        assert.equal(requests, 2);
        assert.deepEqual(page.items, []);
    } finally {
        page.destroy();
    }
});

for (const timing of ['during a request', 'after a response']) {
    test(`a backward clock jump ${timing} triggers a fresh story read`, async (t) => {
        const origin = Date.parse('2026-12-23T12:00:00Z');
        const story = { id: 1, expiresAt: new Date(origin + 60_000).toISOString() };
        let wall = origin;
        let reads = 0;
        t.mock.method(Date, 'now', () => wall);
        t.mock.method(performance, 'now', () => 0);
        const page = newPage();
        SchoolApi.request = async (_, __, url) => {
            if (!url.includes('kind=STORY') || ++reads > 1) return list();
            if (timing === 'during a request') wall -= 600_000;
            return { ...list(story), serverTime: new Date(origin).toISOString() };
        };
        try {
            await page.changeSchool(1);
            await page.selectKind('STORY');
            if (timing === 'after a response') {
                assert.deepEqual(page.items, [story]);
                wall -= 600_000;
                await page.removeExpiredStories();
            }
            assert.equal(reads, 2);
            assert.deepEqual(page.items, []);
        } finally {
            page.destroy();
        }
    });
}

test('video-only drafts use multipart, reuse a retry ID and reset it for a different file', async () => {
    const page = newPage(true);
    const submissions = [];
    SchoolApi.request = async (_, method, url, body) => {
        if (method !== 'POST') return url.endsWith('/audiences') ? [] : list();
        assert.ok(body instanceof FormData);
        submissions.push(JSON.parse(await body.get('post').text()));
        assert.equal(body.get('video').name, 'clip.mp4');
        throw new Error('Response lost');
    };
    await page.changeSchool(1);
    Object.assign(page.draft, { kind: 'STORY', audience: 'ALL' });
    page.chooseVideo(new File(['first'], 'clip.mp4'));
    await page.publishPost();
    await page.publishPost();
    page.chooseVideo(new File(['other'], 'clip.mp4'));
    await page.publishPost();
    assert.equal(submissions.length, 3);
    assert.equal(submissions[0].requestId, submissions[1].requestId);
    assert.notEqual(submissions[0].requestId, submissions[2].requestId);
    page.chooseVideo(new File(['wrong'], 'clip.txt'));
    assert.ok(page.validateDraft().video);
    page.destroy();
});

test('moving to text discards a pending video and expiry closes the viewer', async () => {
    const page = newPage();
    page.$refs.storyDialog = {
        showModal() { this.open = true; },
        close() { this.open = false; }
    };
    const video = { id: 1, hasVideo: true, expiresAt: new Date(5000) };
    const text = { id: 2, expiresAt: new Date(6000) };
    page.items = [video, text];
    let resolve;
    SchoolApi.request = () => new Promise(done => { resolve = done; });
    const first = page.openStory(video);
    page.moveStory(1);
    resolve(new Blob(['late']));
    await first;
    assert.equal(page.playbackUrl, '');
    assert.equal(page.activeStory, text);
    page.pruneAndScheduleStories(6000);
    assert.equal(page.activeStory, null);
    assert.equal(page.$refs.storyDialog.open, false);
});

test('school API leaves the multipart boundary to the browser and reads media with the school header', async t => {
    global.window = {};
    require('../../main/resources/static/js/school-api.js');
    const api = window.SchoolApi;
    document.cookie = 'XSRF-TOKEN=token';
    const form = new FormData();
    form.append('video', new File(['video'], 'clip.mp4'));
    t.mock.method(global, 'fetch', async (_, request) => {
        assert.equal(request.headers['X-School-ID'], 42);
        if (request.method === 'POST') {
            assert.equal(request.headers['X-XSRF-TOKEN'], 'token');
            assert.equal(request.headers['Content-Type'], undefined);
            assert.equal(request.body, form);
            return Response.json({ hasVideo: true });
        }
        return new Response('video', { headers: { 'Content-Type': 'video/mp4' } });
    });
    assert.ok((await api.request(42, 'POST', '/posts', form, {})).hasVideo);
    const media = await api.request(42, 'GET', '/posts/1/video', undefined, {}, { binary: true });
    assert.equal(media.type, 'video/mp4');
    assert.equal(await media.text(), 'video');
});

test('story mode applies to both the publisher draft and the feed with a school parameter', async () => {
    const previous = global.location;
    try {
        global.location = { search: '?school=7&stories' };
        SchoolApi.request = async (_, __, url) => url.endsWith('/audiences') ? [] : list();
        for (const publisher of [true, false]) {
            const page = newPage(publisher);
            await page.changeSchool(7);
            assert.equal(page.kind, 'STORY');
            if (publisher) assert.equal(page.draft.kind, 'STORY');
            page.destroy();
        }
    } finally {
        global.location = previous;
    }
});

test('dashboard composer retrieves audiences on demand and never publishes after role or school changes', async () => {
    const page = createPage(true, false, true);
    page.$refs = { composer: { showModal() {} } };
    const nav = { selectedSchoolId: 7, permissions: [] };
    page.$store = { nav };
    const calls = [];
    let reply;
    SchoolApi.request = (school, method, path) => {
        calls.push([school, method, path]);
        return new Promise(resolve => { reply = resolve; });
    };
    page.init();
    await page.openComposer();
    assert.deepEqual(calls, []);
    nav.permissions = ['SCHOOL_POST_MANAGE'];
    const first = page.openComposer();
    page.resetComposer();
    reply([{ code: 'TEACHER' }]);
    await first;
    assert.equal(page.availableRoles, null);
    const second = page.openComposer();
    reply([]);
    await second;
    assert.equal(page.draft.kind, 'STORY');
    Object.assign(page.draft, { title: 'Title', body: 'Body', audience: 'ALL' });
    nav.selectedSchoolId = 9;
    await page.publishPost();
    nav.selectedSchoolId = 7;
    nav.permissions = [];
    await page.publishPost();
    assert.deepEqual(calls, Array(2).fill([7, 'GET', '/api/admin/schools/7/school-posts/audiences']));
});

test('a failed story publication focuses the dialog error without losing its draft', async () => {
    const page = createPage(true, false, true);
    page.$store = { nav: { selectedSchoolId: 7, permissions: ['SCHOOL_POST_MANAGE'] } };
    let focused = false;
    page.$nextTick = callback => callback();
    page.$refs = { composer: { open: true }, publishError: { focus: () => { focused = true; } } };
    SchoolApi.request = async () => [];
    await page.openComposer();
    Object.assign(page.draft, { title: 'عنوان', body: 'الف'.repeat(300), audience: 'ALL' });
    SchoolApi.request = async () => { throw Object.assign(new Error('offline'), { status: 503 }); };
    await page.publishPost();
    assert.match(page.error, /انتشار استوری تأیید نشد/);
    assert.equal(focused, true);
    assert.equal(page.draft.body.length, 900);
    assert.equal(page.busy, null);
});

test('moving between long text stories starts at the top in both directions', async () => {
    const page = newPage();
    page.$refs.storyDialog = { open: true };
    page.$refs.storyStage = { scrollTop: 420 };
    page.items = [{ id: 10 }, { id: 12 }];
    page.activeStory = page.items[0];
    await page.moveStory(1);
    assert.equal(page.$refs.storyStage.scrollTop, 0);
    page.$refs.storyStage.scrollTop = 640;
    await page.moveStory(-1);
    assert.equal(page.$refs.storyStage.scrollTop, 0);
});

test('scrolling, multi-touch and video interaction do not turn a story', () => {
    const page = newPage();
    const moves = [];
    page.moveStory = step => moves.push(step);
    const point = (clientX, clientY) => ({ clientX, clientY, identifier: 1 });
    const start = (touches = [point(100, 300)], tagName = 'P') =>
        page.startStorySwipe({ touches, target: { tagName } });
    const end = (x, y) => page.swipeStory({ changedTouches: [point(x, y)] });
    start();
    end(178, 85);
    start();
    end(160, 300);
    start();
    start([point(100, 300), point(120, 300)]);
    end(200, 300);
    start([point(100, 300)], 'VIDEO');
    end(210, 280);
    assert.deepEqual(moves, []);
    start();
    end(210, 280);
    end(210, 280);
    start();
    end(20, 320);
    assert.deepEqual(moves, [1, -1]);
});

test('a pending dashboard publication blocks exit and keeps the same draft after a failed attempt', async () => {
    const page = createPage(true, false, true);
    page.$store = { nav: { selectedSchoolId: 7, permissions: ['SCHOOL_POST_MANAGE'] } };
    page.$nextTick = fn => fn();
    let closed = 0;
    let focused;
    page.$refs = {
        composer: { open: true, close() { closed++; } },
        publishError: { focus() {} },
        keepStory: { focus() { focused = 'keep'; } },
        publishStory: { focus() { focused = 'publish'; } }
    };
    page.$dispatch = () => {};
    SchoolApi.request = async () => [];
    await page.openComposer();
    Object.assign(page.draft, { title: 'کلاس', body: 'برنامهٔ امروز مدرسه', audience: 'ALL' });
    const requests = [];
    let failRequest;
    SchoolApi.request = (_, method, url, body) => {
        requests.push(body);
        return new Promise((_, reject) => { failRequest = reject; });
    };
    const publishing = page.publishPost();
    let prevented = 0;
    const event = { preventDefault() { prevented++; } };
    page.requestComposerClose();
    page.guardComposerExit(event);
    assert.equal(closed, 0);
    assert.equal(prevented, 1);
    assert.equal(page.confirmDiscard, false);
    failRequest(Object.assign(new Error('offline'), { status: 503 }));
    await publishing;
    page.guardComposerExit(event);
    assert.equal(prevented, 2);
    page.requestComposerClose();
    assert.equal(page.confirmDiscard, true);
    assert.equal(focused, 'keep');
    assert.equal(closed, 0);
    page.requestComposerClose();
    assert.equal(page.confirmDiscard, false);
    assert.equal(focused, 'publish');
    SchoolApi.request = async (_, method, url, body) => requests.push(body);
    await page.publishPost();
    assert.equal(closed, 1);
    assert.ok(requests[0].requestId);
    assert.deepEqual(requests[1], requests[0]);
    page.guardComposerExit(event);
    assert.equal(prevented, 2);
});
