document.addEventListener('alpine:init', () => {
    const PAGE_SIZE = 25;
    const messages = {
        entitled: 'بخش آموزش برای این مدرسه فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای دسترسی به صف تأیید این مدرسه، از مدیر مدرسه مجوز بگیرید.'
    };
    const statuses = {
        PENDING: 'در انتظار بررسی',
        APPROVED: 'تأیید و منتشر شد',
        CHANGES_REQUESTED: 'درخواست اصلاح ارسال شد',
        REJECTED: 'درخواست رد شد'
    };

    Alpine.data('approvalQueue', () => ({
        schoolId: null,
        generation: 0,
        onSchoolChanged: null,
        history: false,
        items: [],
        query: '',
        historyQuery: '',
        historyAsOf: null,
        historyPageCount: 0,
        page: 1,
        selected: null,
        detailRequest: 0,
        detailLoading: false,
        detailRetry: false,
        note: '',
        noteError: '',
        error: '',
        notice: '',
        loading: false,
        loaded: false,
        retry: false,
        busy: '',
        confirming: false,

        init() {
            this.onSchoolChanged = (event) => this.selectSchool(event.detail.id);
            window.addEventListener('school-changed', this.onSchoolChanged);
            this.selectSchool(this.$store.nav.selectedSchoolId);
        },

        destroy() {
            this.generation++;
            window.removeEventListener('school-changed', this.onSchoolChanged);
        },

        selectSchool(id) {
            this.schoolId = Number(id) || null;
            return this.switchList(false);
        },

        switchList(history) {
            this.history = history;
            this.query = '';
            this.historyQuery = '';
            this.historyAsOf = null;
            this.page = 1;
            return this.load();
        },

        searchHistory() {
            this.historyQuery = this.query.trim();
            this.historyAsOf = null;
            this.page = 1;
            return this.load();
        },

        async changePage(increment) {
            const requestedPage = this.page + increment;
            if (requestedPage < 1 || requestedPage > this.pageCount) return;
            this.page = requestedPage;
            if (!this.history) return;

            const loading = this.load();
            const generation = this.generation;
            await loading;
            if (this.generation === generation && this.loaded) this.focus('listHeading');
        },

        request(method, suffix = '', body) {
            const url = '/api/admin/schools/' + this.schoolId + '/homework-approvals';
            return SchoolApi.request(this.schoolId, method, url + suffix, body, messages);
        },

        historyPath() {
            const params = new URLSearchParams({ page: this.page - 1, size: PAGE_SIZE });
            if (this.historyQuery) params.set('q', this.historyQuery);
            if (this.historyAsOf) params.set('asOf', this.historyAsOf);
            return '/history?' + params;
        },

        publishPendingCount() {
            this.$dispatch('approval-count', { schoolId: this.schoolId, count: this.items.length });
        },

        async load() {
            const generation = ++this.generation;
            this.items = [];
            this.selected = null;
            this.historyPageCount = 0;
            this.detailLoading = false;
            this.detailRetry = false;
            this.note = '';
            this.noteError = '';
            this.error = '';
            this.notice = '';
            this.confirming = false;
            this.busy = '';
            this.loading = Boolean(this.schoolId);
            this.loaded = false;
            this.retry = false;
            if (!this.schoolId) return;

            try {
                const result = await this.request('GET', this.history ? this.historyPath() : '');
                if (generation !== this.generation) return;
                if (this.history) {
                    this.items = result.items;
                    this.page = result.page + 1;
                    this.historyPageCount = result.totalPages;
                    this.historyAsOf = result.asOf;
                } else {
                    this.items = result;
                    this.publishPendingCount();
                }
                this.loaded = true;
            } catch (error) {
                if (generation !== this.generation) return;
                this.error = SchoolApi.messageOf(error);
                this.retry = !error.blocking;
            } finally {
                if (generation === this.generation) this.loading = false;
            }
        },

        get filtered() {
            return this.items.filter((item) =>
                ListSearch.matches(this.query, [item.title, item.className, item.authorName, item.reviewerName]));
        },

        get pageCount() {
            return this.history ? this.historyPageCount : Math.ceil(this.filtered.length / PAGE_SIZE);
        },

        get visibleItems() {
            if (this.history) return this.items;
            const start = (this.page - 1) * PAGE_SIZE;
            return this.filtered.slice(start, start + PAGE_SIZE);
        },

        statusLabel(status) {
            return statuses[status] || '';
        },

        dateLabel(instant) {
            const date = new Date(instant);
            const hour = String(date.getHours()).padStart(2, '0');
            const minute = String(date.getMinutes()).padStart(2, '0');
            return DateInput.formatLong(DateInput.isoOf(date)) + '، ' + Calendar.digits(hour + ':' + minute);
        },

        focus(ref) {
            this.$nextTick(() => requestAnimationFrame(() => this.$refs[ref]?.focus()));
        },

        async openItem(item) {
            this.selected = item;
            this.note = '';
            this.noteError = '';
            this.error = '';
            this.notice = '';
            this.focus('detailHeading');
            if (!this.history) return;

            const generation = this.generation;
            const request = ++this.detailRequest;
            const current = () => generation === this.generation && request === this.detailRequest;
            this.detailLoading = true;
            this.detailRetry = false;
            try {
                const result = await this.request('GET', '/' + item.id);
                if (current()) this.selected = result;
            } catch (error) {
                if (current()) {
                    this.error = SchoolApi.messageOf(error);
                    this.detailRetry = !error.blocking;
                    if (error.blocking) this.loaded = false;
                }
            } finally {
                if (current()) this.detailLoading = false;
            }
        },

        closeItem() {
            const itemId = this.selected.id;
            const focusTarget = this.$refs?.reviewList?.querySelector('[data-review-id="' + itemId + '"]')
                || this.$refs?.listHeading;
            this.detailRequest++;
            this.selected = null;
            this.detailLoading = false;
            this.detailRetry = false;
            this.error = '';
            this.noteError = '';
            // Alpine defers x-show until the next frame when the tab is visible.
            this.$nextTick(() => requestAnimationFrame(() => setTimeout(() => focusTarget?.focus())));
        },

        choose(decision) {
            this.noteError = '';
            this.error = '';
            if (decision !== 'APPROVED' && !this.note.trim()) {
                this.noteError = 'دلیل این تصمیم را در یادداشت بنویسید.';
                this.error = 'دلیل تصمیم را در کادر «یادداشت برای معلم» بنویسید.';
                this.focus('decisionNote');
                return;
            }

            if (decision === 'REJECTED') {
                this.confirming = true;
                this.focus('cancelRejection');
                return;
            }
            this.decide(decision);
        },

        cancelRejection() {
            this.confirming = false;
            this.focus('reject');
        },

        confirmRejection() {
            this.confirming = false;
            this.focus('reject');
            this.decide('REJECTED');
        },

        async decide(decision) {
            if (this.busy) return;
            const generation = this.generation;
            this.busy = decision;
            try {
                const result = await this.request('PUT', '/' + this.selected.id + '/decision',
                    { decision, note: this.note.trim() || null });
                if (generation !== this.generation) return;
                this.items = this.items.filter((item) => item.id !== result.id);
                this.publishPendingCount();
                this.page = Math.min(this.page, Math.max(1, this.pageCount));
                this.selected = null;
                this.note = '';
                this.notice = statuses[result.status];
                this.focus('listHeading');
            } catch (error) {
                if (generation !== this.generation) return;
                if (error.type?.endsWith('homework-review-conflict')) {
                    this.page = 1;
                    const refresh = this.load();
                    const refreshGeneration = this.generation;
                    await refresh;
                    if (refreshGeneration !== this.generation || !this.loaded) return;
                    this.error = 'وضعیت این درخواست تغییر کرده است. فهرست به‌روز شد. برای تصمیم‌گیری، تکلیف را دوباره بررسی کنید.';
                    this.focus('listHeading');
                } else {
                    this.error = SchoolApi.messageOf(error);
                    if (error.blocking) this.loaded = false;
                }
            } finally {
                if (generation === this.generation) this.busy = '';
            }
        }
    }));
});
