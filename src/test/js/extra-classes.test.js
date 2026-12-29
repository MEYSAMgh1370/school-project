const test = require('node:test');
const assert = require('node:assert/strict');

let createPage;
global.document = { addEventListener: (_, initialize) => initialize() };
global.Alpine = { data: (_, factory) => { createPage = factory; } };
global.DateInput = { toAscii: String, parse: value => value, format: value => value, formatLong: value => value };
global.Calendar = { digits: String };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/extra-classes.js');

test('resolves both occurrences of a repeated school-local time and rejects a skipped time', () => {
    const page = createPage('staff');
    page.timeZone = 'America/Chicago';
    page.form.startDate = '2025-11-02';
    page.form.startTime = '01:30';
    const [first, second] = page.offsetOptions('start');
    assert.equal(first.value, '2025-11-02T06:30:00.000Z');
    assert.equal(second.value, '2025-11-02T07:30:00.000Z');
    assert.equal(page.readInstant('start'), null);
    assert.ok(page.errors.startOffset);
    page.form.startOffset = second.value;
    assert.equal(page.readInstant('start'), second.value);

    page.form.startDate = '2025-03-09';
    page.form.startTime = '02:30';
    assert.equal(page.readInstant('start'), null);
    assert.ok(page.errors.startTime);
});

test('ignores a response from a school after the viewer switches schools', async () => {
    const page = createPage('mine');
    page.$refs = {};
    let releaseFirstSchool;
    page.request = () => page.schoolId === 1
        ? new Promise(resolve => { releaseFirstSchool = resolve; })
        : Promise.resolve({ items: [{ id: 22 }], page: 0, hasNext: false, timeZone: 'Asia/Tehran' });

    const oldRequest = page.changeSchool(1);
    await page.changeSchool(2);
    releaseFirstSchool({ items: [{ id: 11 }], page: 0, hasNext: false, timeZone: 'UTC' });
    await oldRequest;

    assert.deepEqual(page.items, [{ id: 22 }]);
    assert.equal(page.timeZone, 'Asia/Tehran');
});

test('staff cards and cancellation share distinct labels for duplicate class and teacher names', () => {
    const page = createPage('staff');
    page.classes = [{ id: 21, name: 'پنجم' }, { id: 22, name: 'پنجم' }];
    page.teachers = [{ id: 11, name: 'محمدی' }, { id: 12, name: 'محمدی' }];
    const item = { classId: 21, className: 'پنجم', teacherUserId: 12, teacherName: 'محمدی' };
    assert.equal(page.sessionClass(item), 'پنجم — شناسهٔ 21');
    assert.equal(page.sessionTeacher(item), 'محمدی — شناسهٔ 12');
    const other = { ...item, classId: 22, teacherUserId: 11 };
    assert.notEqual(page.sessionClass(item), page.sessionClass(other));
    assert.notEqual(page.sessionTeacher(item), page.sessionTeacher(other));
    item.teacherName = null;
    assert.equal(createPage('mine').sessionTeacher(item), 'نام معلم در دسترس نیست');
    assert.equal(page.sessionTeacher(item), 'شناسهٔ 12');
});

test('a conflict waits for a visible alert before focusing and preserves the draft', async t => {
    const page = createPage('staff');
    page.editing = true;
    page.timeZone = 'Asia/Tehran';
    page.classes = [{ id: 21 }];
    page.teachers = [{ id: 11 }];
    const draft = {
        title: 'ریاضی', classId: '21', teacherUserId: '11',
        startDate: '2031-02-01', startTime: '14:30', endDate: '2031-02-01', endTime: '15:30'
    };
    page.form = { ...draft };
    const calls = [];
    let visible = false;
    const frames = [];
    global.requestAnimationFrame = callback => frames.push(callback);
    t.after(() => { delete global.requestAnimationFrame; });
    const alert = {
        getClientRects() { return visible ? [{}] : []; },
        focus() { calls.push('focus'); },
        scrollIntoView(options) { calls.push(options.block); }
    };
    page.$root = { querySelector: selector => selector === '[role="alert"]' ? alert : null };
    page.$nextTick = callback => callback();
    page.request = async () => { throw Object.assign(new Error('Overlap'), { status: 409 }); };

    await page.saveSession();

    assert.equal(page.error, 'Overlap');
    assert.equal(page.editing, true);
    assert.deepEqual(page.form, draft);
    assert.equal(page.busy, false);
    assert.deepEqual(calls, []);
    frames.shift()();
    assert.deepEqual(calls, []);
    visible = true;
    frames.shift()();
    assert.equal(frames.length, 0);
    assert.equal(alert.tabIndex, -1);
    assert.deepEqual(calls, ['focus', 'center']);
});

test('deferred error focus stops after closing the form or changing school', () => {
    const page = createPage('staff');
    page.error = 'Overlap';
    page.editing = false;
    page.focusSchedulingError(page.generation);
    page.editing = true;
    const oldGeneration = page.generation++;
    page.focusSchedulingError(oldGeneration);
});

test('saving keeps the list heading available after the submitting form is removed', async () => {
    const page = createPage('staff');
    page.editing = true;
    page.timeZone = 'Asia/Tehran';
    page.classes = [{ id: 21 }];
    page.teachers = [{ id: 11 }];
    page.form = {
        title: 'ریاضی', classId: '21', teacherUserId: '11',
        startDate: '2031-02-01', startTime: '14:30', endDate: '2031-02-01', endTime: '15:30'
    };
    let focused = false;
    page.$refs = { listHeading: {
        isConnected: true, getClientRects: () => [{}], focus() { focused = true; }
    } };
    page.$nextTick = callback => callback();
    page.request = async () => {};
    page.load = async () => {
        assert.equal(page.editing, false);
        page.$refs = {};
    };

    await page.saveSession();
    assert.equal(focused, true);
});

test('returning focus waits for the heading and stops if the school or view changes', t => {
    const page = createPage('staff');
    const frames = [];
    global.requestAnimationFrame = callback => frames.push(callback);
    t.after(() => { delete global.requestAnimationFrame; });
    let visible = false;
    let focuses = 0;
    page.$refs = { listHeading: {
        isConnected: true, getClientRects: () => visible ? [{}] : [], focus() { focuses++; }
    } };
    page.$nextTick = callback => callback();
    page.focusReturn(null);
    frames.shift()();
    assert.equal(focuses, 0);
    visible = true;
    frames.shift()();
    assert.equal(focuses, 1);

    visible = false;
    page.focusReturn(null);
    page.generation++;
    frames.shift()();
    page.focusReturn(null);
    page.editing = true;
    frames.shift()();
    page.editing = false;
    page.failed = true;
    page.focusReturn(null);
    assert.equal(frames.length, 0);
    assert.equal(focuses, 1);
});
