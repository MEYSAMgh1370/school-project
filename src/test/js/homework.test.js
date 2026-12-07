const test = require('node:test');
const assert = require('node:assert/strict');

const pages = {};
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (name, factory) => { pages[name] = factory; } };
global.window = global;
require('../../main/resources/static/js/digits.js');
require('../../main/resources/static/js/list-search.js');
require('../../main/resources/static/js/homework.js');

for (const name of ['homeworkPage', 'myHomeworkPage']) {
    test(name + ' displays, paginates and filters asynchronously loaded assignments', () => {
        const page = pages[name]();
        assert.equal(page.visibleItems.length, 0);
        const assignments = Array.from({length: 26}, (_, id) => ({id, title: 'Assignment ' + id, className: 'Math'}));
        page.applyList(name === 'homeworkPage' ? [assignments, []] : assignments.map(assignment => ({assignment})));
        assert.equal(page.visibleItems.length, 25);
        assert.equal(page.pageCount, 2);
        page.page = 2;
        assert.equal(page.visibleItems.length, 1);
        page.page = 1;
        page.query = 'Assignment 24';
        assert.equal(page.pageCount, 1);
        const [item] = page.visibleItems;
        assert.equal((item.assignment || item).id, 24);
    });
}

test('reopening a revised answer restores feedback for that submission until explicitly sent', async () => {
    const page = pages.homeworkPage();
    page.focus = () => {};
    page.selected = {id: 5};
    const latest = {id: 2, revision: 2, answer: 'revised'};
    const peer = {id: 3, revision: 1};
    let sends = 0;
    page.request = async (method, path, body) => {
        if (method === 'GET') return [latest, peer];
        sends++;
        if (body.expectedRevision !== latest.revision) throw new Error('Answer changed');
        return {...latest, returnedAt: '2026-12-06', feedback: body.feedback};
    };
    page.showError = error => { page.error = error.message; };
    page.openReview({id: 2, revision: 1, answer: 'original'});
    page.feedback = 'Teacher draft';
    await page.returnFeedback();
    assert.equal(page.error, 'Answer changed');
    page.closeReview();
    await Promise.resolve();
    page.openReview(page.submissions[1]);
    assert.equal(page.feedback, '');
    page.closeReview();
    await Promise.resolve();
    page.openReview(page.submissions[0]);
    assert.equal(page.review.answer, 'revised');
    assert.equal(page.feedback, 'Teacher draft');
    assert.equal(sends, 1);
    await page.returnFeedback();
    assert.equal(page.review.feedback, 'Teacher draft');
    assert.equal(sends, 2);
    assert.equal(page.feedbackDrafts[2], undefined);
});
