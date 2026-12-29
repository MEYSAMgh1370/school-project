const test = require('node:test');
const assert = require('node:assert/strict');

let factory;
global.document = { addEventListener: (_, ready) => ready() };
global.Alpine = { data: (_, make) => { factory = make; } };
global.SchoolApi = { messageOf: error => error.message };
require('../../main/resources/static/js/counseling.js');

test('a late note response cannot restore private notes after a school switch', async () => {
    const page = factory('notes');
    page.$nextTick = () => {};
    page.schoolId = 1;
    let finish;
    page.request = (_, suffix) => suffix.startsWith('/')
        ? new Promise(resolve => { finish = resolve; })
        : Promise.resolve({ items: [], page: 0, hasNext: false });
    const opened = page.openNotes({ id: 8 });
    await page.changeSchool(2);
    await page.changeSchool(1);
    finish({ items: [{ id: 1, body: 'private' }], page: 0, hasNext: false });
    await opened;

    assert.deepEqual(page.notes, []);
    assert.equal(page.selected, null);
});

test('a lost connection preserves the draft and concurrent submits send only one request', async () => {
    const page = factory('notes');
    page.schoolId = 1;
    page.selected = { id: 8 };
    page.noteBody = 'پیش‌نویس';
    const writes = [];
    let reject;
    page.request = (...args) => {
        writes.push(args);
        return new Promise((_, fail) => { reject = fail; });
    };
    const submitted = page.saveNote();
    await page.saveNote();
    reject(new Error('network unavailable'));
    await submitted;

    assert.deepEqual(writes, [['POST', '/8', { body: 'پیش‌نویس' }]]);
    assert.equal(page.noteBody, 'پیش‌نویس');
    assert.equal(page.busy, false);
});

test('a date outside the calendar range becomes a field error', () => {
    global.DateInput = {
        parse: () => { throw new RangeError('outside calendar range'); },
        toAscii: value => value
    };
    const page = factory('staff');
    page.form.startDate = '9999/01/01';
    page.form.startTime = '14:30';
    assert.equal(page.formInstant('startDate', 'startTime'), null);
    assert.ok(page.errors.startDate);
});

test('rescheduling preserves exact untouched instants and requires a choice for a newly entered repeated hour', async () => {
    const oldZone = process.env.TZ;
    process.env.TZ = 'America/Chicago';
    try {
        global.Calendar = { digits: value => String(value) };
        global.DateInput = {
            parse: value => value || null,
            format: value => value,
            toAscii: value => value,
            isoOf: value => [
                value.getFullYear(), String(value.getMonth() + 1).padStart(2, '0'),
                String(value.getDate()).padStart(2, '0')
            ].join('-')
        };
        const editing = factory('staff');
        editing.$nextTick = () => {};
        const appointment = {
            id: 10, revision: 2, studentId: 4, counselorUserId: 5,
            startsAt: '2026-11-01T07:30:27.123456Z', endsAt: '2026-11-01T08:00:12.654321Z'
        };
        const writes = [];
        editing.write = async (method, path, payload) => writes.push([method, path, payload]);

        editing.startReschedule(appointment);
        editing.form.endTime = '02:15';
        await editing.saveAppointment();
        assert.deepEqual(writes.pop(), ['PUT', '/10/schedule', {
            startsAt: appointment.startsAt, endsAt: '2026-11-01T08:15:00.000Z', expectedRevision: 2
        }]);

        editing.startReschedule(appointment);
        editing.form.startOffset = editing.timeOffsets('start')[0].value;
        await editing.saveAppointment();
        assert.deepEqual(writes.pop(), ['PUT', '/10/schedule', {
            startsAt: '2026-11-01T06:30:00.000Z', endsAt: appointment.endsAt, expectedRevision: 2
        }]);

        const shortAppointment = { ...appointment, endsAt: '2026-11-01T07:30:27.123457Z' };
        editing.startReschedule(shortAppointment);
        await editing.saveAppointment();
        assert.deepEqual(writes.pop(), ['PUT', '/10/schedule', {
            startsAt: shortAppointment.startsAt, endsAt: shortAppointment.endsAt, expectedRevision: 2
        }]);

        const booking = factory('staff');
        booking.form.startDate = '2026-11-01';
        booking.form.startTime = '01:30';
        assert.equal(booking.formInstant('startDate', 'startTime'), null);
        assert.ok(booking.errors.startOffset);
        assert.equal(booking.timeOffsets('start').length, 2);
    } finally {
        if (oldZone === undefined) delete process.env.TZ;
        else process.env.TZ = oldZone;
    }
});

test('duplicate booking names include the record identifier only when needed', () => {
    global.Calendar = { digits: value => String(value) };
    const page = factory('staff');
    const choices = [{ id: 12, name: 'علی' }, { id: 13, name: 'علی' }, { id: 14, name: 'سارا' }];
    assert.notEqual(page.choiceLabel(choices[0], choices), page.choiceLabel(choices[1], choices));
    assert.equal(page.choiceLabel(choices[2], choices), 'سارا');
});
