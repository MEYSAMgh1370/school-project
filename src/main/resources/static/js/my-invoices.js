document.addEventListener('alpine:init', () => {
    Alpine.data('myInvoicesPage', () => ({
        schoolId: null,
        invoices: [],
        requestId: 0,
        // فیلتر یک فرزند از لینک پیشخوان (?student=<id>)؛ null یعنی همه. فقط
        // نمایش است: API همه‌ی فرزندانِ لینک‌شده را می‌دهد و دسترسی سمت سرور
        // می‌ماند. شناسه‌ی نامعتبر یا ناآشنا فقط فهرستِ خالی می‌دهد.
        studentFilter: null,
        loading: false,
        error: '',

        init() {
            // کل مقدار باید عدد باشد؛ پیشوندِ عددی («100junk») نادیده می‌ماند.
            this.schoolId = this.$store.nav.selectedSchoolId;
            const query = new URLSearchParams(window.location.search);
            const raw = query.get('student') || '';
            const requested = /^\d+$/.test(raw) ? parseInt(raw, 10) : NaN;
            const sameSchool = !query.has('school') || Number(query.get('school')) === this.schoolId;
            this.studentFilter = sameSchool && Number.isInteger(requested) ? requested : null;
            window.addEventListener('school-changed', (e) => {
                this.schoolId = e.detail.id;
                this.studentFilter = null;
                this.load();
            });
            if (this.schoolId) {
                this.load();
            }
        },

        // بدون X-School-ID: خودِ endpoint هم مثل بقیه‌ی /api/me/** از
        // TenantResolverFilter مستثناست - schoolId از path می‌آید
        // (finance.MyInvoicesController)
        async load() {
            const requestId = ++this.requestId;
            const schoolId = this.schoolId;
            const current = () => requestId === this.requestId && schoolId === this.schoolId;
            this.invoices = [];
            this.expanded = {};
            this.loading = Boolean(schoolId);
            this.error = '';
            if (!schoolId) return;
            try {
                const response = await fetch(`/api/me/schools/${schoolId}/invoices`);
                if (!current()) return;
                if (!response.ok) {
                    const body = await response.json().catch(() => null);
                    if (current()) this.error = body?.detail || body?.title || 'خطایی رخ داد. (' + response.status + ')';
                    return;
                }
                const invoices = await response.json();
                if (current()) this.invoices = invoices;
            } catch (e) {
                if (current()) this.error = 'ارتباط با سرور برقرار نشد.';
            } finally {
                if (current()) this.loading = false;
            }
        },

        visibleInvoices() {
            return this.studentFilter === null
                ? this.invoices
                : this.invoices.filter((invoice) => invoice.studentId === this.studentFilter);
        },

        // نامِ دانش‌آموز؛ اگر سرور نام ندهد همان «دانش‌آموز #شماره» (شماره با رقم فارسی)
        studentLabel(invoice) {
            const name = invoice && typeof invoice.studentName === 'string' ? invoice.studentName.trim() : '';
            return name || 'دانش‌آموز #' + Calendar.digits(invoice.studentId);
        },

        // برچسبِ فیلترِ ?student=<id>: نامِ همان دانش‌آموز اگر در فاکتورهای بارشده باشد
        studentFilterLabel() {
            const match = this.invoices.find((invoice) => invoice.studentId === this.studentFilter);
            return match ? this.studentLabel(match) : 'دانش‌آموز #' + Calendar.digits(this.studentFilter);
        },

        // قابل‌پرداخت = مبلغ - تخفیف؛ مانده = قابل‌پرداخت - پرداخت‌شده (هرگز منفی نمی‌شود)
        discount(invoice) {
            return Number(invoice.discountTotal) || 0;
        },

        payable(invoice) {
            return (Number(invoice.amount) || 0) - this.discount(invoice);
        },

        remaining(invoice) {
            return Math.max(0, this.payable(invoice) - (Number(invoice.amountPaid) || 0));
        },

        // تخفیف مشروط: بخشی از discountTotal که فقط با تسویه‌ی کامل تا پایانِ
        // روزِ مهلت می‌ماند؛ بدون مهلت چیزی برای نمایش نیست.
        hasPendingDiscount(invoice) {
            return (Number(invoice.pendingDiscount) || 0) > 0 && !!invoice.pendingDiscountDeadline;
        },

        installmentsOf(invoice) {
            return Array.isArray(invoice.installments) ? invoice.installments : [];
        },

        // ردیف‌های اقساط به‌صورت پیش‌فرض بسته‌اند (روی موبایل جا نمی‌گیرند)
        expanded: {},

        toggleInstallments(invoice) {
            this.expanded = { ...this.expanded, [invoice.id]: !this.expanded[invoice.id] };
        },

        isExpanded(invoice) {
            return this.expanded[invoice.id] === true;
        },

        // قسطِ بدون سررسید: dueDate آن null است و هرگز دیرکرد نمی‌شود
        isUndated(item) {
            return item.dueDate == null || item.dueDate === '';
        },

        // «قسط بعدی»: اولین قسطِ پرداخت‌نشده‌ی کامل (به ترتیب شماره‌ی قسط)؛ قسطِ تاریخ‌دار بر بدون‌سررسید مقدم
        // است و فقط وقتی تاریخ‌داری نمانده، اولین قسطِ بدون سررسیدِ پرداخت‌نشده برگزیده می‌شود
        nextInstallmentId(invoice) {
            const open = this.installmentsOf(invoice)
                .filter((item) => item.status !== 'PAID')
                .sort((a, b) => a.seq - b.seq);
            const next = open.find((item) => !this.isUndated(item)) || open[0];
            return next ? next.id : null;
        },

        statusLabel(status) {
            return {
                PAID: 'تسویه‌شده',
                PARTIAL: 'بخشی پرداخت‌شده',
                UNPAID: 'پرداخت‌نشده',
                OVERDUE: 'سررسید گذشته'
            }[status] || status;
        },

        statusClass(status) {
            return {
                PAID: 'is-success',
                PARTIAL: 'is-info',
                UNPAID: 'is-warning',
                OVERDUE: 'is-danger'
            }[status] || '';
        }
    }));
});
