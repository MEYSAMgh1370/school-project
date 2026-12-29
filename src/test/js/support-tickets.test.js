const test = require('node:test');
const assert = require('node:assert/strict');

let factory;
global.document = { addEventListener: (_, ready) => ready() };
global.Alpine = { data: (_, make) => { factory = make; } };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/support-tickets.js');

test('a late response cannot restore tickets after returning to the same school', async () => {
    const page = factory(false);
    let finish;
    let requests = 0;
    page.request = () => {
        requests++;
        if (requests === 1) return new Promise(resolve => { finish = resolve; });
        return Promise.resolve({ items: [{ id: requests }], page: 0, hasNext: false });
    };

    const stale = page.changeSchool(1);
    await page.changeSchool(2);
    await page.changeSchool(1);
    finish({ items: [{ id: 99 }], page: 0, hasNext: false });
    await stale;

    assert.deepEqual(page.tickets, [{ id: 3 }]);
});

test('a failed reply retains typed text and a second submit cannot race the first', async () => {
    const page = factory(false);
    page.schoolId = 5;
    page.selected = { id: 8, status: 'OPEN' };
    page.replyBody = 'پاسخ آزمایشی';
    let reject;
    const calls = [];
    page.request = (...args) => {
        calls.push(args);
        return new Promise((_, fail) => { reject = fail; });
    };

    const pending = page.sendReply();
    await page.sendReply();
    reject(new Error('ارتباط با سرور برقرار نشد.'));
    await pending;

    assert.deepEqual(calls, [['POST', '/8/replies', { body: 'پاسخ آزمایشی' }]]);
    assert.equal(page.replyBody, 'پاسخ آزمایشی');
    assert.equal(page.busy, false);
    assert.match(page.error, /ارتباط/);
});
