// منطقِ خالصِ صفحه‌ی «فاکتورهای من» (مانده، تخفیف، قسط بعدی) بدون مرورگر و Alpine.
const test = require('node:test');
const assert = require('node:assert/strict');

let factory = null;
global.document = { addEventListener: (name, cb) => { if (name === 'alpine:init') cb(); } };
global.Alpine = { data: (name, fn) => { if (name === 'myInvoicesPage') factory = fn; } };
require('../../main/resources/static/js/my-invoices.js');

const page = () => factory();

test('payable and remaining account for the discount', () => {
    const p = page();
    const invoice = { amount: 1000, discountTotal: 200, amountPaid: 300 };
    assert.equal(p.payable(invoice), 800);
    assert.equal(p.remaining(invoice), 500);
});

test('missing discount behaves like a plain invoice; remaining never negative', () => {
    const p = page();
    assert.equal(p.discount({ amount: 1000, amountPaid: 0 }), 0);
    assert.equal(p.remaining({ amount: 1000, amountPaid: 0 }), 1000);
    assert.equal(p.remaining({ amount: 1000, discountTotal: 100, amountPaid: 1200 }), 0);
});

test('installmentsOf tolerates a missing list', () => {
    const p = page();
    assert.deepEqual(p.installmentsOf({}), []);
    assert.deepEqual(p.installmentsOf({ installments: null }), []);
});

test('next installment is the first non-paid one by seq', () => {
    const p = page();
    const invoice = {
        installments: [
            { id: 12, seq: 2, status: 'UNPAID' },
            { id: 11, seq: 1, status: 'PAID' },
            { id: 13, seq: 3, status: 'UNPAID' }
        ]
    };
    assert.equal(p.nextInstallmentId(invoice), 12);
    assert.equal(p.nextInstallmentId({ installments: [{ id: 1, seq: 1, status: 'PAID' }] }), null);
    assert.equal(p.nextInstallmentId({}), null);
});

test('an undated installment is detected', () => {
    const p = page();
    assert.equal(p.isUndated({ dueDate: null }), true);
    assert.equal(p.isUndated({}), true);
    assert.equal(p.isUndated({ dueDate: '' }), true);
    assert.equal(p.isUndated({ dueDate: '2026-11-01' }), false);
});

test('next installment prefers a dated unpaid one and falls back to an undated unpaid one', () => {
    const p = page();
    const mixed = {
        installments: [
            { id: 1, seq: 1, status: 'UNPAID', dueDate: null },
            { id: 2, seq: 2, status: 'PAID', dueDate: '2026-10-01' },
            { id: 3, seq: 3, status: 'PARTIAL', dueDate: '2026-12-01' }
        ]
    };
    assert.equal(p.nextInstallmentId(mixed), 3);
    const onlyUndated = {
        installments: [
            { id: 4, seq: 2, status: 'UNPAID', dueDate: null },
            { id: 5, seq: 1, status: 'PAID', dueDate: '2026-10-01' },
            { id: 6, seq: 3, status: 'UNPAID', dueDate: null }
        ]
    };
    assert.equal(p.nextInstallmentId(onlyUndated), 4);
    assert.equal(p.nextInstallmentId({ installments: [{ id: 7, seq: 1, status: 'PAID', dueDate: null }] }), null);
});

test('installment rows start collapsed and toggle per invoice', () => {
    const p = page();
    const invoice = { id: 7 };
    assert.equal(p.isExpanded(invoice), false);
    p.toggleInstallments(invoice);
    assert.equal(p.isExpanded(invoice), true);
    assert.equal(p.isExpanded({ id: 8 }), false);
    p.toggleInstallments(invoice);
    assert.equal(p.isExpanded(invoice), false);
});

test('hasPendingDiscount needs a positive amount and a deadline', () => {
    const p = page();
    assert.equal(p.hasPendingDiscount({ pendingDiscount: 500, pendingDiscountDeadline: '2026-11-01' }), true);
    assert.equal(p.hasPendingDiscount({ pendingDiscount: 0, pendingDiscountDeadline: '2026-11-01' }), false);
    assert.equal(p.hasPendingDiscount({ pendingDiscount: 500, pendingDiscountDeadline: null }), false);
    assert.equal(p.hasPendingDiscount({}), false);
});

test('OVERDUE has a label and a class', () => {
    const p = page();
    assert.equal(p.statusLabel('OVERDUE'), 'سررسید گذشته');
    assert.equal(p.statusClass('OVERDUE'), 'is-danger');
});

test('student label prefers the name and falls back to the numbered label', () => {
    global.Calendar = { digits: (v) => String(v) };
    const p = page();
    assert.equal(p.studentLabel({ studentId: 7, studentName: ' سارا احمدی ' }), 'سارا احمدی');
    assert.equal(p.studentLabel({ studentId: 7, studentName: null }), 'دانش‌آموز #7');
    assert.equal(p.studentLabel({ studentId: 7, studentName: '   ' }), 'دانش‌آموز #7');
    p.invoices = [{ studentId: 7, studentName: 'سارا احمدی' }];
    p.studentFilter = 7;
    assert.equal(p.studentFilterLabel(), 'سارا احمدی');
    p.studentFilter = 9;
    assert.equal(p.studentFilterLabel(), 'دانش‌آموز #9');
});

test('changing schools drops the child filter, invoices and expanded rows before the next response', async () => {
    let change;
    global.window = {
        location: { search: '?school=1&student=8' },
        addEventListener(name, handler) { if (name === 'school-changed') change = handler; }
    };
    const view = page();
    view.$store = { nav: { selectedSchoolId: 1 } };
    const urls = [];
    global.fetch = async url => {
        urls.push(url);
        return { ok: true, json: async () => [{ id: urls.length, studentId: urls.length + 7 }] };
    };
    view.init();
    await new Promise(resolve => setImmediate(resolve));
    assert.equal(view.studentFilter, 8);
    view.expanded = { 1: true };
    change({ detail: { id: 2 } });
    assert.equal(view.studentFilter, null);
    assert.deepEqual(view.invoices, []);
    assert.deepEqual(view.expanded, {});
    await new Promise(resolve => setImmediate(resolve));
    assert.deepEqual(urls, ['/api/me/schools/1/invoices', '/api/me/schools/2/invoices']);
    assert.deepEqual(view.visibleInvoices(), [{ id: 2, studentId: 9 }]);
});

test('late invoice JSON cannot replace another school or override a newer request for the same school', async () => {
    const view = page();
    const pending = [];
    global.fetch = async () => ({ ok: true, json: () => new Promise(resolve => pending.push(resolve)) });
    view.schoolId = 1;
    const first = view.load();
    await Promise.resolve();
    view.schoolId = 2;
    const second = view.load();
    await Promise.resolve();
    pending[1]([{ studentId: 9 }]);
    await second;
    pending[0]([{ studentId: 8 }]);
    await first;
    assert.deepEqual(view.invoices, [{ studentId: 9 }]);
    let reject;
    global.fetch = () => new Promise((_, fail) => { reject = fail; });
    const old = view.load();
    global.fetch = async () => ({ ok: true, json: async () => [{ studentId: 11 }] });
    await view.load();
    reject(new Error('offline'));
    await old;
    assert.equal(view.error, '');
    assert.deepEqual(view.invoices, [{ studentId: 11 }]);
});
