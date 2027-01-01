const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/approval-queue.js');

function pageFor(schoolId = 1) {
    const page = createPage();
    page.$dispatch = () => {};
    page.schoolId = schoolId;
    page.focus = () => {};
    page.$nextTick = () => {};
    return page;
}

function deferred() {
    let resolve;
    const promise = new Promise(accept => { resolve = accept; });
    return { promise, resolve };
}

test('history carries the exact cutoff across pages and retries and resets it for a new search', async () => {
    const page = pageFor();
    const requests = [];
    const initialCutoff = '2026-12-08T18:24:34.123456Z';
    const searchCutoff = '2026-12-08T18:25:35.234567Z';
    let failsOnce = true;
    page.request = async (method, path) => {
        assert.equal(method, 'GET');
        const url = new URL(path, 'http://test');
        assert.equal(url.pathname, '/history');
        assert.equal(url.searchParams.get('size'), '25');
        const number = Number(url.searchParams.get('page'));
        const query = url.searchParams.get('q');
        requests.push([number, query, url.searchParams.get('asOf')]);
        if (number === 1 && failsOnce) {
            failsOnce = false;
            throw new Error('Request failed');
        }
        return { items: [{ id: number + 1 }], page: number, totalPages: 3,
            asOf: query ? searchCutoff : initialCutoff };
    };
    await page.switchList(true);
    await page.changePage(1);
    assert.equal(page.retry, true);
    await page.load();
    assert.equal(page.page, 2);
    assert.equal(page.pageCount, 3);
    assert.deepEqual(page.visibleItems, [{ id: 2 }]);

    page.query = '  ریاضی + تمرین  ';
    await page.searchHistory();
    await page.changePage(1);
    await page.changePage(-1);
    await page.switchList(true);
    assert.deepEqual(requests, [
        [0, null, null], [1, null, initialCutoff], [1, null, initialCutoff],
        [0, 'ریاضی + تمرین', null], [1, 'ریاضی + تمرین', searchCutoff], [0, 'ریاضی + تمرین', searchCutoff],
        [0, null, null]
    ]);
});

test('late history searches cannot replace newer results or the selected school', async () => {
    const page = pageFor();
    const initial = deferred();
    const search = deferred();
    page.request = (_, path) => {
        if (path === '') return Promise.resolve([{ id: 8 }]);
        return path.includes('&q=') ? search.promise : initial.promise;
    };
    const loading = page.switchList(true);
    page.query = 'ریاضی';
    const searching = page.searchHistory();
    initial.resolve({ items: [{ id: 4 }], page: 0, totalPages: 1, asOf: '2026-12-08T18:24:34Z' });
    await loading;
    assert.equal(page.loading, true);
    assert.deepEqual(page.items, []);
    assert.equal(page.historyAsOf, null);

    await page.selectSchool(2);
    search.resolve({ items: [{ id: 2 }], page: 0, totalPages: 1, asOf: '2026-12-08T18:25:35Z' });
    await searching;
    assert.equal(page.history, false);
    assert.equal(page.historyQuery, '');
    assert.equal(page.historyAsOf, null);
    assert.deepEqual(page.items, [{ id: 8 }]);
});

test('a decided snapshot loads on demand and can be retried after a failed request', async () => {
    const page = pageFor();
    page.history = true;
    const summary = { id: 8, title: 'Assignment' };
    let attempts = 0;
    page.request = async (method, path) => {
        assert.deepEqual([method, path], ['GET', '/8']);
        if (++attempts === 1) throw new Error('Request failed');
        return { ...summary, instructions: 'Reviewed instructions', note: 'Decision note' };
    };
    await page.openItem(summary);
    assert.equal(page.detailRetry, true);
    assert.deepEqual(page.selected, summary);
    assert.equal(page.error, 'Request failed');

    await page.openItem(page.selected);
    assert.equal(page.detailLoading, false);
    assert.equal(page.detailRetry, false);
    assert.equal(page.selected.instructions, 'Reviewed instructions');
    assert.equal(page.selected.note, 'Decision note');
});

test('closing a history detail invalidates its response even if the same item is reopened', async () => {
    const page = pageFor();
    page.history = true;
    const first = deferred();
    const second = deferred();
    const summary = { id: 8, title: 'Assignment' };
    let attempts = 0;
    page.request = () => (++attempts === 1 ? first.promise : second.promise);
    const opening = page.openItem(summary);
    page.closeItem();
    const reopening = page.openItem(summary);

    first.resolve({ ...summary, note: 'Old response' });
    await opening;
    assert.equal(page.detailLoading, true);
    assert.deepEqual(page.selected, summary);
    second.resolve({ ...summary, note: 'Latest response' });
    await reopening;
    assert.equal(page.selected.note, 'Latest response');
});

test('a reviewer can reject a pending assignment after approval is blocked by author eligibility', async () => {
    const page = pageFor();
    const assignment = { id: 3, instructions: 'Original instructions' };
    page.loaded = true;
    page.items = [assignment];
    await page.openItem(assignment);
    page.note = 'The teacher is no longer assigned to this class.';
    page.request = async (_, path, body) => {
        assert.equal(path, '/3/decision');
        if (body.decision === 'APPROVED') {
            throw Object.assign(new Error('Author ineligible'), { type: 'homework-author-ineligible' });
        }
        assert.equal(body.note, 'The teacher is no longer assigned to this class.');
        return { id: 3, status: 'REJECTED' };
    };
    await page.decide('APPROVED');
    assert.equal(page.error, 'Author ineligible');
    assert.deepEqual(page.selected, assignment);
    await page.decide('REJECTED');
    assert.deepEqual(page.items, []);
    assert.equal(page.selected, null);
});

test('only the live unfiltered queue publishes school counts after successful decisions', async () => {
    const page = pageFor(7);
    const events = [];
    page.$dispatch = (name, detail) => events.push([name, detail]);
    page.request = async () => [{ id: 1 }, { id: 2 }];
    await page.load();
    page.query = 'no matches';
    page.selected = page.items[0];
    page.request = async () => { throw new Error('offline'); };
    await page.decide('APPROVED');
    assert.equal(events.length, 1);
    page.request = async (_, path, body) => ({ id: page.selected.id, status: body.decision });
    await page.decide('APPROVED');
    page.selected = page.items[0];
    await page.decide('REJECTED');
    page.request = async () => ({ items: [{ id: 1 }], page: 0, totalPages: 1 });
    await page.switchList(true);
    assert.deepEqual(events, [2, 1, 0].map(count => ['approval-count', { schoolId: 7, count }]));
});
