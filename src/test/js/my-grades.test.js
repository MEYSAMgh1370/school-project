const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, init) => init() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
require('../../main/resources/static/js/my-grades.js');

function deferred() {
    let resolve;
    const promise = new Promise(done => { resolve = done; });
    return { promise, resolve };
}

const success = studentId => ({ ok: true, json: async () => [{ studentId }] });

test('late grade data cannot replace the selected school or become personal grades', async () => {
    const page = createPage();
    page.schoolId = 1;
    page.wardRefs = [{ schoolId: 2, studentId: 9, name: 'سارا', own: false }];
    page.grades = [{ studentId: 7 }];
    const oldBody = deferred();
    global.fetch = async url => url.includes('/1/')
        ? { ok: true, json: () => oldBody.promise }
        : success(9);
    const previous = page.load();
    await Promise.resolve();
    page.schoolId = 2;
    const current = page.load();
    assert.deepEqual(page.grades, []);
    await current;
    oldBody.resolve([{ studentId: 7 }]);
    await previous;
    assert.deepEqual(page.grades, [{ studentId: 9 }]);
    assert.equal(page.selectedGroup().label, 'سارا');
    assert.equal(page.groups().length, 1);
});

test('a superseded error cannot end loading, even when returning to the first school', async () => {
    const page = createPage();
    page.schoolId = 1;
    const oldError = deferred();
    const current = deferred();
    global.fetch = async () => ({ ok: false, json: () => oldError.promise });
    const previous = page.load();
    await Promise.resolve();
    page.schoolId = 2;
    global.fetch = async () => success(9);
    await page.load();
    page.schoolId = 1;
    global.fetch = () => current.promise;
    const latest = page.load();
    oldError.resolve({ detail: 'old error' });
    await previous;
    assert.equal(page.loading, true);
    assert.equal(page.error, '');
    current.resolve(success(7));
    await latest;
    assert.equal(page.loading, false);
    assert.equal(page.selectedStudentId, 7);
});

test('the report opens the requested child and clears that request on school change', async () => {
    let change;
    global.window = {
        location: { search: '?school=1&student=8' },
        addEventListener: (_, handler) => { change = handler; }
    };
    global.localStorage = { getItem: () => '2' };
    document.querySelectorAll = () => [
        { dataset: { schoolId: '1', studentId: '7', name: 'علی' } },
        { dataset: { schoolId: '1', studentId: '8', name: 'مریم' } }
    ];
    global.fetch = async () => success(8);
    const page = createPage();
    page.$store = { nav: { selectedSchoolId: 1 } };
    page.init();
    assert.equal(page.schoolId, 1);
    await new Promise(resolve => setImmediate(resolve));
    assert.equal(page.selectedGroup().label, 'مریم');
    change({ detail: { id: null } });
    assert.equal(page.selectedStudentId, null);
    assert.equal(page.requestedStudentId, null);
    assert.deepEqual(page.grades, []);
});

test('changing the child replaces the current report URL and retains the selection on reload', async () => {
    const state = { view: 'report' };
    let replacements = 0;
    global.window = {
        location: new URL('https://example.test/my-grades?school=1&student=8&source=dock#results'),
        history: {
            state,
            replaceState(previous, _, url) {
                assert.equal(previous, state);
                replacements++;
                window.location = new URL(url);
            }
        },
        addEventListener() {}
    };
    document.querySelectorAll = () => [7, 8].map(id => ({
        dataset: { schoolId: '1', studentId: String(id), name: String(id) }
    }));
    global.fetch = async () => success(8);
    const openReport = async () => {
        const page = createPage();
        page.$store = { nav: { selectedSchoolId: 1 } };
        page.init();
        await new Promise(resolve => setImmediate(resolve));
        return page;
    };
    const page = await openReport();
    assert.equal(page.selectedStudentId, 8);
    let focused = false;
    page.$refs = { pickerToggle: { focus() { focused = true; } } };
    page.pickerOpen = true;
    page.select(7);
    assert.equal(page.pickerOpen, false);
    assert.equal(focused, true);
    assert.equal(page.requestedStudentId, 7);
    assert.equal(window.location.search, '?school=1&student=7&source=dock');
    assert.equal(window.location.hash, '#results');
    assert.equal((await openReport()).selectedStudentId, 7);
    page.select(999);
    assert.equal(page.selectedStudentId, 7);
    assert.equal(replacements, 1);
    window.location = new URL('https://example.test/my-grades');
    page.select(8);
    assert.equal(window.location.searchParams.get('school'), '1');
    assert.equal(window.location.searchParams.get('student'), '8');
});
