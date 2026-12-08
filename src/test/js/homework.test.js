const test = require('node:test');
const assert = require('node:assert/strict');

const pages = {};
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (name, factory) => { pages[name] = factory; } };
global.window = global;
require('../../main/resources/static/js/digits.js');
require('../../main/resources/static/js/list-search.js');
require('../../main/resources/static/js/jalali.js');
require('../../main/resources/static/js/calendar.js');
require('../../main/resources/static/js/date-input.js');
require('../../main/resources/static/js/homework.js');

for (const name of ['homeworkPage', 'myHomeworkPage']) {
    test(name + ' displays, paginates and filters asynchronously loaded assignments', () => {
        const page = pages[name]();
        assert.equal(page.visibleItems.length, 0);
        const assignments = Array.from({length: 26}, (_, id) => ({id, title: 'Assignment ' + id, className: 'Math'}));
        page.applyList(name === 'homeworkPage' ? [assignments, [], {required: false}]
            : assignments.map(assignment => ({assignment})));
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

test('teacher sends a revision with the original review round and retains edits after failure', async () => {
    const page = pages.homeworkPage();
    page.focus = () => {};
    const dueAt = new Date(2030, 4, 15, 18, 30).toISOString();
    const assignment = {id: 8, classId: 1, reviewId: 15, reviewStatus: 'CHANGES_REQUESTED',
        title: 'عنوان تکلیف', instructions: 'شرح تکلیف', dueAt};
    page.selected = assignment;
    page.items = [assignment];
    page.startRevision();
    page.draft.title = 'عنوان اصلاح‌شده';
    page.showError = error => { page.error = error.message; };

    let sendAttempts = 0;
    const rounds = [{id: 19, status: 'PENDING'}, {id: 15, status: 'CHANGES_REQUESTED', decidedAt: dueAt}];
    page.request = async (method, path, body) => {
        if (method === 'GET' && path === '/8/reviews') return rounds;
        assert.deepEqual([method, path, body], ['PUT', '/8/review', {
            previousReviewId: 15, title: 'عنوان اصلاح‌شده', instructions: assignment.instructions, dueAt
        }]);
        if (++sendAttempts === 1) throw new Error('Unavailable');
        return {...assignment, title: body.title, reviewId: 19, reviewStatus: 'PENDING'};
    };
    await page.create();
    assert.equal(page.error, 'Unavailable');
    assert.equal(page.draft.title, 'عنوان اصلاح‌شده');
    assert.equal(page.revisionFrom, 15);
    await page.create();
    assert.equal(page.revisionFrom, null);
    assert.equal(page.selected.reviewId, 19);
    assert.deepEqual(page.approvalHistory, [rounds[1]]);
});

test('a revision preserves the original instant in a repeated hour until the deadline is edited', async t => {
    t.mock.method(Date, 'now', () => Date.parse('2030-11-01T00:00:00Z'));
    const previousTimezone = process.env.TZ;
    process.env.TZ = 'America/New_York';
    t.after(() => {
        if (previousTimezone === undefined) delete process.env.TZ;
        else process.env.TZ = previousTimezone;
    });

    const dueAt = '2030-11-03T06:30:42.123456Z';
    const page = pages.homeworkPage();
    page.focus = () => {};
    page.selected = {id: 8, classId: 1, reviewId: 15, reviewStatus: 'CHANGES_REQUESTED',
        title: 'عنوان تکلیف', instructions: 'شرح تکلیف', dueAt};
    page.startRevision();
    assert.equal(DateInput.toAscii(page.draft.time), '01:30');
    page.draft.title = 'عنوان اصلاح‌شده';
    page.draft.time = '۱:۳۰';
    const deadlines = [];
    page.sendForApproval = async body => { deadlines.push(body.dueAt); };

    await page.create();
    page.draft.time = '۲:۳۰';
    await page.create();

    assert.deepEqual(deadlines, [dueAt, '2030-11-03T07:30:00.000Z']);
});

test('publication conflict refreshes the school policy and keeps the assignment open', async () => {
    const page = pages.homeworkPage();
    page.selected = {id: 8};
    page.showError = error => { page.error = error.message; };
    page.request = async (method, path) => {
        if (method === 'GET' && path === '/publication-policy') return {required: true};
        if (method === 'GET' && path === undefined) return [{id: 8}];
        assert.deepEqual([method, path], ['PUT', '/8/publication']);
        throw Object.assign(new Error('Review required'), {status: 409});
    };
    await page.publish();
    assert.equal(page.approvalRequired, true);
    assert.equal(page.selected.id, 8);
    assert.equal(page.error, 'Review required');
});

test('approval history is ignored when the page switches schools', async () => {
    const page = pages.homeworkPage();
    page.selected = {id: 8};
    let complete;
    page.request = () => new Promise(resolve => { complete = resolve; });
    const lookup = page.loadApprovalHistory();
    page.generation++;
    page.resetDetail();
    complete([{id: 1, decidedAt: '2026-12-07T14:00:00Z'}]);
    await lookup;
    assert.equal(page.selected, null);
    assert.deepEqual(page.approvalHistory, []);
    assert.equal(page.loadingApproval, false);
});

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
