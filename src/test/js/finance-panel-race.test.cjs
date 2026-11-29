const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../../main/resources/static/js/finance.js'), 'utf8');

for (const panel of ['studentInvoices', 'payments', 'discounts', 'installments']) {
    test(panel + ' ignores a previous panel whose response body arrives late', async () => {
        let page;
        const requests = [];
        vm.runInNewContext(source, {
            document: { addEventListener: (_, init) => init() },
            Alpine: { data: (_, factory) => { page = factory(); } },
            fetch: () => new Promise(resolve => requests.push(resolve))
        });
        page.schoolId = 1;
        function open(id) {
            page.expandedStudentId = page.expandedInvoiceId = id;
            if (panel === 'studentInvoices') return page.loadStudentInvoices(id);
            const method = 'load' + panel[0].toUpperCase() + panel.slice(1);
            return page[method]({ id });
        }
        let release;
        let reading;
        const started = new Promise(resolve => { reading = resolve; });
        const first = open(1);
        requests.shift()({ ok: true, json: () => new Promise(resolve => { release = resolve; reading(); }) });
        await started;
        const second = open(2);
        requests.shift()({ ok: true, json: async () => [2] });
        await second;
        release([1]);
        await first;
        assert.deepEqual(page[panel], [2]);
    });
}
