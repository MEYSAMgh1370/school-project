const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/school-portal.js');

test('a denied portal mutation clears the previously loaded draft and controls', async () => {
    const page = createPage();
    SchoolApi.request = async (_, method) => {
        if (method === 'GET') {
            return { slug: 'school', revision: 1, draft: { introduction: 'معرفی مدرسه' } };
        }
        throw Object.assign(new Error('Permission revoked'), { status: 403, blocking: true });
    };

    await page.load(1);
    assert.equal(page.form.introduction, 'معرفی مدرسه');
    await page.update('publish', 'POST', '/publication');

    assert.equal(page.settings, null);
    assert.equal(page.form.introduction, '');
    assert.equal(page.busy, '');
    assert.equal(page.error, 'Permission revoked');
});

test('the portal preserves an unsaved draft on CSRF rejection and reads the current token on retry', async (t) => {
    global.window = {};
    require('../../main/resources/static/js/school-api.js');
    global.SchoolApi = window.SchoolApi;
    document.cookie = 'XSRF-TOKEN=old-token';
    const tokens = [];
    t.mock.method(global, 'fetch', async (_, request) => {
        if (request.method === 'GET') {
            return Response.json({ revision: 1, draft: { introduction: 'Saved' } });
        }
        tokens.push(request.headers['X-XSRF-TOKEN']);
        if (tokens.length === 1) {
            document.cookie = 'XSRF-TOKEN=current-token';
            return new Response(null, { status: 403, headers: { 'X-CSRF-Rejected': 'true' } });
        }
        return Response.json({ revision: 2, draft: { introduction: JSON.parse(request.body).introduction } });
    });
    const page = createPage();
    await page.load(1);
    page.form.introduction = 'Unsaved';
    await page.update('save', 'PUT', '', page.form);
    assert.equal(page.settings.revision, 1);
    assert.equal(page.form.introduction, 'Unsaved');
    assert.ok(page.error);
    await page.update('save', 'PUT', '', page.form);
    assert.deepEqual(tokens, ['old-token', 'current-token']);
    assert.equal(page.settings.revision, 2);
    assert.equal(page.settings.draft.introduction, 'Unsaved');
});
