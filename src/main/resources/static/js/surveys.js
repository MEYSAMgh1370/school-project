document.addEventListener('alpine:init', () => {
    const PAGE_SIZE = 20;
    const OPTION_LIMIT = 12;
    const messages = {
        entitled: 'بخش ارتباطات برای این مدرسه فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای مدیریت نظرسنجی‌های این مدرسه، از مدیر مدرسه دسترسی بگیرید.'
    };
    const blankDraft = () => ({ question: '', options: ['', ''], roleCodes: [] });

    Alpine.data('surveysPage', (manager) => ({
        schoolId: null,
        generation: 0,
        detailRequest: 0,
        page: 0,
        hasNext: false,
        items: [],
        roles: [],
        loaded: false,
        loading: false,
        blocked: false,
        retryPage: null,
        busy: null,
        error: '',
        notice: '',
        query: '',
        composing: false,
        draft: blankDraft(),
        fields: {},
        selectedId: null,
        detail: null,
        results: null,
        reports: [],
        reportPage: 0,
        hasMoreReports: false,
        loadingDetail: false,
        loadingReports: false,
        detailRetry: false,
        pendingClosure: null,
        optionId: null,
        optionError: '',
        reporting: false,
        reportReason: '',
        reportError: '',
        reportedIds: [],

        init() {
            return this.changeSchool(localStorage.getItem('selectedSchoolId'));
        },

        restoreSchool(event) {
            const selected = Number(localStorage.getItem('selectedSchoolId')) || null;
            if (event.persisted && selected !== this.schoolId) this.changeSchool(selected);
        },

        destroy() {
            this.generation++;
        },

        async changeSchool(id) {
            this.generation++;
            this.dismissClosure();
            this.schoolId = Number(id) || null;
            this.page = 0;
            this.hasNext = false;
            this.items = [];
            this.roles = [];
            this.loaded = false;
            this.loading = false;
            this.blocked = false;
            this.retryPage = null;
            this.busy = null;
            this.error = '';
            this.notice = '';
            this.query = '';
            this.composing = false;
            this.draft = blankDraft();
            this.fields = {};
            this.reportedIds = [];
            this.clearDetail();
            if (this.schoolId) await this.loadPage(0);
        },

        request(method, suffix = '', body) {
            const scope = manager ? 'admin' : 'me';
            return SchoolApi.request(this.schoolId, method,
                `/api/${scope}/schools/${this.schoolId}/surveys${suffix}`, body, messages);
        },

        showFailure(error) {
            this.error = SchoolApi.messageOf(error);
            const inaccessible = error.blocking || error.status === 401
                || (error.status === 403 && !error.csrfRejected)
                || error.type?.endsWith('/school-not-found');
            if (!inaccessible) return false;
            if (!error.blocking) {
                this.error += ' مدرسه و عضویت خود را بررسی کنید یا با مدیر مدرسه تماس بگیرید.';
            }
            this.generation++;
            this.blocked = true;
            this.loaded = false;
            this.loading = false;
            this.retryPage = null;
            this.busy = null;
            this.items = [];
            this.roles = [];
            this.composing = false;
            this.draft = blankDraft();
            this.fields = {};
            this.reportedIds = [];
            this.dismissClosure();
            this.clearDetail();
            return true;
        },

        async loadPage(page, preserveMessage = false) {
            if (this.loading || this.blocked || !this.schoolId) return;
            const generation = this.generation;
            if (!preserveMessage) {
                this.error = '';
                this.notice = '';
            }
            this.retryPage = null;
            this.loading = true;
            try {
                const [data, audience] = await Promise.all([
                    this.request('GET', `?page=${page}`),
                    manager && !this.loaded ? this.request('GET', '/audiences') : null
                ]);
                if (generation !== this.generation) return;
                this.items = data.items;
                this.page = data.page;
                this.hasNext = data.hasNext;
                if (audience) this.roles = audience;
                this.clearDetail();
                this.loaded = true;
            } catch (error) {
                if (generation !== this.generation) return;
                if (!this.showFailure(error)) this.retryPage = page;
            } finally {
                if (generation === this.generation) this.loading = false;
            }
        },

        get filteredItems() {
            const query = this.query.trim().toLocaleLowerCase();
            return this.items.filter(item => item.question.toLocaleLowerCase().includes(query));
        },

        dateLabel(instant) {
            return instant ? Calendar.formatDate(instant) : '';
        },

        number(value) {
            return Calendar.digits(value);
        },

        audienceLabel(roleCodes) {
            const names = roleCodes.map(code => this.roles.find(role => role.code === code)?.displayName);
            return names.filter(Boolean).join('، ') || 'مخاطبان این نظرسنجی تغییر کرده‌اند.';
        },

        clearDetail() {
            this.detailRequest++;
            this.selectedId = null;
            this.detail = null;
            this.results = null;
            this.reports = [];
            this.reportPage = 0;
            this.hasMoreReports = false;
            this.loadingDetail = false;
            this.loadingReports = false;
            this.detailRetry = false;
            this.optionId = null;
            this.optionError = '';
            this.reporting = false;
            this.reportReason = '';
            this.reportError = '';
        },

        async selectSurvey(item) {
            if (this.selectedId === item.id) {
                this.clearDetail();
                return;
            }
            this.clearDetail();
            this.error = '';
            this.notice = '';
            this.selectedId = item.id;
            if (manager) await this.loadDetail();
        },

        async loadDetail() {
            const id = this.selectedId;
            if (!id || this.loadingDetail) return;
            const generation = this.generation;
            const detailRequest = ++this.detailRequest;
            this.error = '';
            this.loadingDetail = true;
            this.detailRetry = false;
            try {
                const [detail, results, reports] = await Promise.all([
                    this.request('GET', `/${id}`),
                    this.request('GET', `/${id}/results`),
                    this.request('GET', `/${id}/reports?page=0`)
                ]);
                if (generation !== this.generation || detailRequest !== this.detailRequest) return;
                this.detail = detail;
                this.results = results;
                this.items = this.items.map(item => item.id === id ? { ...item, closedAt: detail.closedAt } : item);
                this.applyReports(reports);
            } catch (error) {
                if (generation !== this.generation || detailRequest !== this.detailRequest) return;
                if (this.showFailure(error)) return;
                if (error.status === 404) {
                    this.items = this.items.filter(item => item.id !== id);
                    this.clearDetail();
                } else {
                    this.detailRetry = true;
                }
            } finally {
                if (generation === this.generation && detailRequest === this.detailRequest) this.loadingDetail = false;
            }
        },

        applyReports(data) {
            this.reports = data.items;
            this.reportPage = data.page;
            this.hasMoreReports = data.hasNext;
        },

        async loadReports(page) {
            if (this.loadingReports || this.loadingDetail) return;
            const generation = this.generation;
            const detailRequest = this.detailRequest;
            this.loadingReports = true;
            this.error = '';
            try {
                const data = await this.request('GET', `/${this.selectedId}/reports?page=${page}`);
                if (generation === this.generation && detailRequest === this.detailRequest) this.applyReports(data);
            } catch (error) {
                if (generation === this.generation && detailRequest === this.detailRequest) this.showFailure(error);
            } finally {
                if (generation === this.generation && detailRequest === this.detailRequest) this.loadingReports = false;
            }
        },

        focus(id) {
            this.$nextTick(() => document.getElementById(id)?.focus());
        },

        openDraft() {
            this.composing = true;
            this.focus('survey-question');
        },

        cancelDraft() {
            this.composing = false;
            this.draft = blankDraft();
            this.fields = {};
            this.error = '';
            this.focus('survey-create');
        },

        addOption() {
            if (this.draft.options.length >= OPTION_LIMIT) return;
            this.draft.options.push('');
            this.focus('survey-option-' + (this.draft.options.length - 1));
        },

        removeOption(index) {
            if (this.draft.options.length <= 2) return;
            this.draft.options.splice(index, 1);
            this.focus('survey-option-' + Math.min(index, this.draft.options.length - 1));
        },

        async publish() {
            const payload = {
                question: this.draft.question.trim(),
                options: this.draft.options.map(option => option.trim()),
                roleCodes: this.draft.roleCodes.slice()
            };
            const fields = {};
            if (!payload.question) fields.question = 'پرسش نظرسنجی را بنویسید.';
            if (payload.options.some(option => !option)) {
                fields.options = 'متن همهٔ گزینه‌ها را بنویسید.';
            } else if (new Set(payload.options).size !== payload.options.length) {
                fields.options = 'متن گزینه‌ها باید با هم فرق داشته باشد.';
            }
            if (!payload.roleCodes.length) fields.roleCodes = 'دست‌کم یک نقش را انتخاب کنید.';
            this.fields = fields;
            if (Object.keys(fields).length) {
                this.notice = '';
                this.error = 'فیلدهای مشخص‌شده را بررسی کنید.';
                if (fields.question) this.focus('survey-question');
                else if (fields.options) this.focus('survey-option-0');
                else if (this.roles.length) this.focus('survey-role-0');
                return;
            }
            await this.write('publish', 'POST', '', payload, data => {
                const newest = [data, ...this.items.filter(item => item.id !== data.id)];
                if (this.page === 0) {
                    this.items = newest.slice(0, PAGE_SIZE);
                    this.hasNext = this.hasNext || newest.length > PAGE_SIZE;
                }
                this.composing = false;
                this.draft = blankDraft();
                this.fields = {};
                this.query = '';
                this.notice = 'نظرسنجی منتشر شد.';
                if (this.page > 0) this.loadPage(0, true);
                this.focus('survey-create');
            }, error => {
                if (['question', 'options', 'roleCodes'].includes(error.field)) {
                    this.fields[error.field] = this.error;
                }
            });
        },

        askClosure() {
            this.pendingClosure = this.detail;
            this.$refs.closeSurvey.showModal();
        },

        dismissClosure() {
            this.$refs?.closeSurvey?.close();
            this.pendingClosure = null;
        },

        async closeSurvey() {
            const id = this.pendingClosure?.id;
            this.dismissClosure();
            if (!id) return;
            await this.write('close', 'PUT', `/${id}/closure`, undefined, data => {
                this.detail = { ...this.detail, closedAt: data.closedAt };
                this.items = this.items.map(item => item.id === id ? data : item);
                this.notice = 'نظرسنجی بسته شد.';
                this.focus('survey-toggle-' + id);
            });
        },

        chosenLabel(item) {
            return item.options.find(option => option.id === this.optionId)?.label || '';
        },

        clearOptionError() {
            if (this.error === this.optionError) this.error = '';
            this.optionError = '';
        },

        async vote(item) {
            if (!this.chosenLabel(item)) {
                this.optionError = 'یکی از گزینه‌ها را انتخاب کنید.';
                this.error = this.optionError;
                this.notice = '';
                this.focus('ballot-' + item.id + '-' + item.options[0].id);
                return;
            }
            this.optionError = '';
            await this.write('vote', 'POST', `/${item.id}/vote`, { optionId: this.optionId }, () => {
                this.markVoted(item.id);
                this.notice = 'پاسخ شما ثبت شد.';
                this.focus('survey-toggle-' + item.id);
            }, error => {
                if (error.type?.endsWith('/survey-already-voted')) this.markVoted(item.id);
                if (error.type?.endsWith('/survey-closed')) {
                    this.loadPage(this.page, true);
                }
                if (error.field === 'optionId') this.optionError = this.error;
                this.removeInaccessibleItem(item.id, error);
            });
        },

        markVoted(id) {
            this.items = this.items.map(item => item.id === id ? { ...item, voted: true } : item);
            this.optionId = null;
        },

        openReport(item) {
            this.reporting = true;
            this.focus('survey-report-' + item.id);
        },

        cancelReport(item) {
            this.reporting = false;
            this.reportReason = '';
            this.reportError = '';
            this.error = '';
            this.focus('report-toggle-' + item.id);
        },

        async report(item) {
            const reason = this.reportReason.trim();
            this.reportError = reason ? '' : 'دلیل گزارش را بنویسید.';
            if (!reason) {
                this.error = this.reportError;
                this.notice = '';
                this.focus('survey-report-' + item.id);
                return;
            }
            await this.write('report', 'POST', `/${item.id}/reports`, { reason }, () => {
                this.markReported(item.id);
                this.notice = 'گزارش شما ثبت شد.';
                this.focus('survey-toggle-' + item.id);
            }, error => {
                if (error.type?.endsWith('/survey-already-reported')) this.markReported(item.id);
                if (error.field === 'reason') this.reportError = this.error;
                this.removeInaccessibleItem(item.id, error);
            });
        },

        markReported(id) {
            this.reportedIds.push(id);
            this.reporting = false;
            this.reportReason = '';
            this.reportError = '';
        },

        removeInaccessibleItem(id, error) {
            if (error.status !== 404) return;
            this.items = this.items.filter(item => item.id !== id);
            this.clearDetail();
        },

        async write(action, method, suffix, body, success, failure = null) {
            if (this.busy || this.blocked || !this.schoolId) return;
            const generation = this.generation;
            this.busy = action;
            this.error = '';
            this.notice = '';
            try {
                const result = await this.request(method, suffix, body);
                if (generation === this.generation) success(result);
            } catch (error) {
                if (generation === this.generation && !this.showFailure(error)) failure?.(error);
            } finally {
                if (generation === this.generation) this.busy = null;
            }
        }
    }));
});
