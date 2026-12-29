const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/surveys.js');

function memberPage() {
    const page = createPage(false);
    page.$nextTick = () => {};
    return page;
}

test('a previous school request cannot replace a list after returning to the same school', async () => {
    const page = memberPage();
    let finishFirstRead;
    let requestCount = 0;
    page.request = () => {
        requestCount++;
        if (requestCount === 1) return new Promise(resolve => { finishFirstRead = resolve; });
        return Promise.resolve({ items: [{ id: requestCount }], page: 0, hasNext: false });
    };

    const earlierRead = page.changeSchool(1);
    await page.changeSchool(2);
    await page.changeSchool(1);
    finishFirstRead({ items: [{ id: 99 }], page: 0, hasNext: false });
    await earlierRead;

    assert.deepEqual(page.items, [{ id: 3 }]);
});

test('an in-flight ballot submits once and a recoverable failure keeps the chosen option', async () => {
    const page = memberPage();
    page.schoolId = 5;
    page.optionId = 2;
    const survey = { id: 8, options: [{ id: 2, label: 'بعد از زنگ آخر' }], voted: false };
    page.items = [survey];
    let rejectVote;
    const calls = [];
    page.request = (method, path, body) => {
        calls.push({ method, path, body });
        return new Promise((_, reject) => { rejectVote = reject; });
    };

    const vote = page.vote(survey);
    await page.vote(survey);
    rejectVote(new Error('ارتباط با سرور برقرار نشد.'));
    await vote;

    assert.deepEqual(calls, [{ method: 'POST', path: '/8/vote', body: { optionId: 2 } }]);
    assert.equal(page.optionId, 2);
    assert.equal(page.items[0].voted, false);
    assert.equal(page.busy, null);
    assert.match(page.error, /ارتباط/);
});
