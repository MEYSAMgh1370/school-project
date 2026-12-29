const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
global.SchoolApi = { messageOf: error => error.message };
global.DateInput = { parse: () => '2026-12-23', format: () => '۱۴۰۵/۱۰/۰۲' };
require('../../main/resources/static/js/disciplinary-records.js');

function pageFor(staff) {
    const page = createPage(staff);
    page.$nextTick = () => {};
    return page;
}

test('a delayed read cannot restore data after a school round trip', async () => {
    const page = pageFor(false);
    let firstRead;
    let calls = 0;
    page.request = (_, path) => {
        if (path === '/students') return Promise.resolve([{ id: page.schoolId, name: 'دانش‌آموز' }]);
        calls++;
        if (calls === 1) return new Promise(resolve => { firstRead = resolve; });
        return Promise.resolve([{ id: calls }]);
    };

    const outdated = page.changeSchool(1);
    await page.changeSchool(2);
    await page.changeSchool(1);
    firstRead([{ id: 99 }]);
    await outdated;

    assert.deepEqual(page.items, [{ id: 3 }]);
    assert.equal(page.loading, false);
});

test('a stale correction keeps its input and needs explicit acceptance of the current revision', async () => {
    const page = pageFor(true);
    page.schoolId = 1;
    const record = { id: 10, studentId: 5, title: 'سابقه', details: 'شرح قبلی', revision: 1 };
    page.openRecord(record);
    page.startCorrection();
    page.form.details = 'شرح اصلاح‌شده';
    page.form.reason = 'تصحیح گزارش';
    const writes = [];
    page.request = async (method, path, body) => {
        if (method === 'GET') {
            assert.equal(path, '?studentId=5&beforeId=11');
            return [{ ...record, details: 'تغییر هم‌زمان', revision: 2 }];
        }
        writes.push(body);
        if (body.expectedRevision === 1) throw Object.assign(new Error('conflict'), { status: 409 });
        return { ...record, ...body, revision: 3 };
    };

    await page.save();
    assert.equal(page.stale, true);
    assert.equal(page.form.details, 'شرح اصلاح‌شده');
    await page.reviewCurrent();
    assert.equal(page.selected.details, 'تغییر هم‌زمان');
    await page.save();
    assert.equal(writes.length, 1);
    page.stale = false;
    await page.save();

    assert.deepEqual(writes.map(write => write.expectedRevision), [1, 2]);
    assert.equal(writes[1].incidentDate, '2026-12-23');
    assert.equal(writes[1].reason, 'تصحیح گزارش');
    assert.equal(page.selected.revision, 3);
});
