const test = require('node:test');
const assert = require('node:assert/strict');

let makePage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { makePage = factory; } };
global.DateInput = { toAscii: value => String(value ?? ''), format: value => value, formatLong: value => value };
global.Calendar = { digits: value => String(value) };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/transport-check-ins.js');

const original = {
    studentId: 5, kind: 'BOARDING', tripDate: '2025-11-02', occurredAt: '2025-11-02T06:30:20.123456Z', revision: 1
};

function page(mode = 'list') {
    const result = makePage(mode);
    result.$nextTick = () => {};
    result.$refs = {};
    result.schoolId = 1;
    result.timeZone = 'America/Chicago';
    return result;
}

test('requires an offset for a repeated time and rejects nonexistent school-local time', () => {
    const checkIns = page();
    checkIns.tripDate = original.tripDate;
    checkIns.form.time = '01:30';
    assert.deepEqual(checkIns.offsetOptions.map(option => option.value),
        ['2025-11-02T06:30:00.000Z', '2025-11-02T07:30:00.000Z']);
    assert.match(checkIns.formatInstant(checkIns.offsetOptions[0].value), /UTC−05:00/);
    assert.match(checkIns.formatInstant(checkIns.offsetOptions[1].value), /UTC−06:00/);
    assert.equal(checkIns.readInstant(), null);
    assert.ok(checkIns.errors.offset);
    checkIns.form.offset = checkIns.offsetOptions[1].value;
    assert.equal(checkIns.readInstant(), '2025-11-02T07:30:00.000Z');

    checkIns.tripDate = '2025-03-09';
    checkIns.form.time = '02:30';
    assert.equal(checkIns.readInstant(), null);
    assert.ok(checkIns.errors.time);
});

test('resolves school time with a fixed Java zone offset', () => {
    const checkIns = page();
    checkIns.timeZone = 'UTC+03:30';
    checkIns.tripDate = '2025-11-02';
    checkIns.form.time = '01:30';
    assert.equal(checkIns.readInstant(), '2025-11-01T22:00:00.000Z');
});

test('preserves the prior instant through an unchanged timestamp and reviews stale corrections before retrying', async () => {
    const checkIns = page('detail');
    checkIns.tripDate = original.tripDate;
    checkIns.route = { studentId: original.studentId, kind: original.kind };
    checkIns.record = original;
    checkIns.openCorrection();
    checkIns.form.reason = 'تصحیح';
    const requests = [];
    const updated = { ...original, occurredAt: '2025-11-02T07:45:00Z', revision: 2 };
    checkIns.request = async (method, path, data) => {
        if (method === 'GET') return [original, updated];
        requests.push({ method, path, data });
        throw Object.assign(new Error('نسخه قدیمی است.'), { type: '/transport-check-in-stale', status: 409 });
    };

    await checkIns.saveCorrection();
    assert.equal(requests[0].data.occurredAt, original.occurredAt);
    assert.equal(requests[0].data.expectedRevision, 1);
    assert.equal(checkIns.stale, true);
    assert.equal(checkIns.form.reason, 'تصحیح');
    await checkIns.saveCorrection();
    assert.equal(requests.length, 1);

    await checkIns.reloadCorrection();
    assert.equal(checkIns.stale, false);
    assert.equal(checkIns.form.reason, 'تصحیح');
    await checkIns.saveCorrection();
    assert.equal(requests[1].data.expectedRevision, 2);
});

test('ignores an old school response after switching schools', async () => {
    const checkIns = page();
    checkIns.route = {};
    checkIns.tripDate = original.tripDate;
    let settleOldSchool;
    checkIns.request = async (method, suffix) => {
        if (checkIns.schoolId === 1) return new Promise(resolve => { settleOldSchool = resolve; });
        if (suffix === '/choices') return { timeZone: 'Asia/Tehran', students: [{ id: 10, name: 'دانش‌آموز' }] };
        return { items: [{ id: 200 }], page: 0, hasNext: false };
    };

    const oldLoad = checkIns.load();
    await checkIns.changeSchool(2);
    settleOldSchool({ items: [{ id: 100 }], page: 0, hasNext: false });
    await oldLoad;

    assert.deepEqual(checkIns.items, [{ id: 200 }]);
    assert.equal(checkIns.timeZone, 'Asia/Tehran');
    assert.equal(checkIns.studentLabel(10), 'دانش‌آموز');
});

test('keeps a duplicate recording draft and links to the existing audit', async () => {
    const checkIns = page();
    checkIns.tripDate = '2025-11-03';
    checkIns.students = [{ id: 5, name: 'دانش‌آموز' }];
    checkIns.openRecord();
    checkIns.form.studentId = '5';
    checkIns.form.time = '15:00';
    checkIns.request = async () => {
        throw Object.assign(new Error('ثبت تکراری است.'), { type: '/transport-check-in-already-recorded', status: 409 });
    };

    await checkIns.saveRecord();

    assert.equal(checkIns.form.time, '15:00');
    assert.equal(checkIns.editing, true);
    assert.equal(checkIns.duplicateHref, '/manage-transport/check-in?schoolId=1&studentId=5&tripDate=2025-11-03&kind=BOARDING');
});

test('void writes an explicit null only after confirmation', async () => {
    const checkIns = page('detail');
    checkIns.tripDate = original.tripDate;
    checkIns.route = { studentId: original.studentId, kind: original.kind };
    checkIns.record = original;
    checkIns.$refs.voidDialog = {
        open: false,
        showModal() { this.open = true; },
        close() { this.open = false; }
    };
    checkIns.openCorrection();
    checkIns.form.action = 'void';
    checkIns.form.reason = 'ثبت اشتباه';
    const writes = [];
    checkIns.request = async (method, path, data) => {
        if (method === 'GET') return [original, { ...original, occurredAt: null, revision: 2 }];
        writes.push(data);
        return { ...original, occurredAt: null, revision: 2 };
    };

    await checkIns.submitVoid();
    await checkIns.saveCorrection();
    assert.deepEqual(writes, []);
    assert.equal(checkIns.$refs.voidDialog.open, true);
    await checkIns.submitVoid();
    assert.deepEqual(writes, [{ expectedRevision: 1, occurredAt: null, reason: 'ثبت اشتباه' }]);
    assert.equal(checkIns.record.revision, 2);
});
