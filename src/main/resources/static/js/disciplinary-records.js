document.addEventListener('alpine:init', () => {
    const pageSize = 20;
    const messages = {
        entitled: 'بخش آموزش برای این مدرسه فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای دسترسی به سوابق انضباطی با مدیر مدرسه تماس بگیرید.'
    };
    const emptyForm = () => ({ studentId: '', date: '', title: '', details: '', reason: '' });

    Alpine.data('disciplinaryRecords', (staff) => ({
        schoolId: null,
        schoolVersion: 0,
        listVersion: 0,
        historyVersion: 0,
        students: [],
        studentNames: {},
        nameCounts: {},
        items: [],
        studentFilter: '',
        query: '',
        hasMore: false,
        loaded: false,
        loading: false,
        retry: false,
        retryMore: false,
        blocked: false,
        busy: false,
        error: '',
        notice: '',
        editor: '',
        form: emptyForm(),
        errors: {},
        selected: null,
        stale: false,
        currentRevision: false,
        confirming: false,
        history: [],
        historyOpen: false,
        historyMore: false,
        historyLoading: false,
        historyRetry: false,

        init() {
            this.changeSchool(localStorage.getItem('selectedSchoolId'));
        },

        restoreSchool(event) {
            if (event.persisted) this.changeSchool(localStorage.getItem('selectedSchoolId'));
        },

        changeSchool(id) {
            const schoolId = Number(id) || null;
            if (schoolId === this.schoolId) return;
            this.schoolVersion++;
            Object.assign(this, {
                schoolId, students: [], studentNames: {}, nameCounts: {}, items: [], studentFilter: '', query: '', hasMore: false,
                loaded: false, loading: false, retry: false, retryMore: false, busy: false, error: '', notice: '', blocked: false
            });
            this.closeRecord();
            if (schoolId) return this.load(true);
        },

        request(method, suffix = '', body) {
            const scope = staff ? 'admin' : 'me';
            return SchoolApi.request(this.schoolId, method,
                `/api/${scope}/schools/${this.schoolId}/disciplinary-records${suffix}`, body, messages);
        },

        async load(initial = false, more = false) {
            const schoolVersion = this.schoolVersion;
            const listVersion = ++this.listVersion;
            const params = new URLSearchParams();
            if (this.studentFilter) params.set('studentId', this.studentFilter);
            if (more) params.set('beforeId', this.items.at(-1).id);
            this.loading = true;
            this.retry = false;
            try {
                const [records, students] = await Promise.all([
                    this.request('GET', '?' + params.toString()),
                    initial ? this.request('GET', '/students') : this.students
                ]);
                if (schoolVersion !== this.schoolVersion || listVersion !== this.listVersion) return;
                if (initial) {
                    this.students = students;
                    this.studentNames = Object.fromEntries(students.map(student => [student.id, student.name]));
                    const counts = Object.create(null);
                    for (const student of students) counts[student.name] = (counts[student.name] || 0) + 1;
                    this.nameCounts = counts;
                }
                this.items = more ? [...this.items, ...records] : records;
                this.hasMore = records.length === pageSize;
                this.loaded = true;
            } catch (error) {
                if (schoolVersion !== this.schoolVersion || listVersion !== this.listVersion) return;
                this.showError(error);
                this.retry = !this.blocked;
                this.retryMore = more;
            } finally {
                if (schoolVersion === this.schoolVersion && listVersion === this.listVersion) this.loading = false;
            }
        },

        filterStudent() {
            this.items = [];
            this.hasMore = false;
            this.error = '';
            this.load();
        },

        get visibleItems() {
            const term = this.query.trim().toLocaleLowerCase();
            if (!term) return this.items;
            return this.items.filter(item => [item.title, item.details, this.studentName(item.studentId)]
                .some(text => text.toLocaleLowerCase().includes(term)));
        },

        studentName(id) {
            return this.studentNames[id] || 'دانش‌آموز';
        },

        choiceLabel(student) {
            if (this.nameCounts[student.name] > 1) {
                return student.name + ' · ' + Calendar.digits(student.id);
            }
            return student.name;
        },

        dateLabel(iso) {
            return DateInput.formatLong(iso);
        },

        timestamp(instant) {
            const date = new Date(instant);
            const time = String(date.getHours()).padStart(2, '0') + ':' + String(date.getMinutes()).padStart(2, '0');
            return DateInput.formatLong(DateInput.isoOf(date)) + '، ' + Calendar.digits(time);
        },

        actionLabel(action) {
            return { CREATED: 'ایجاد پیش‌نویس', FINALIZED: 'ثبت نهایی', CORRECTED: 'اصلاح سابقه' }[action] || 'تغییر سابقه';
        },

        showError(error) {
            this.error = SchoolApi.messageOf(error);
            if (error.blocking || (error.status === 403 && !error.csrfRejected) || error.status === 401
                    || (error.status === 404 && (error.type || '').endsWith('disciplinary-record-not-found') && !staff)) {
                this.listVersion++;
                this.historyVersion++;
                this.blocked = true;
                this.loading = false;
                this.historyLoading = false;
                this.students = [];
                this.studentNames = {};
                this.nameCounts = {};
                this.items = [];
                this.hasMore = false;
                this.history = [];
                this.selected = null;
                this.confirming = false;
                this.editor = '';
                this.form = emptyForm();
                if (!error.blocking) this.error += ' مدرسه و دسترسی خود را بررسی کنید یا با مدیر مدرسه تماس بگیرید.';
            }
        },

        closeRecord() {
            this.historyVersion++;
            Object.assign(this, {
                editor: '', selected: null, form: emptyForm(), errors: {}, stale: false, currentRevision: false,
                confirming: false, history: [], historyOpen: false, historyMore: false, historyLoading: false, historyRetry: false
            });
        },

        startDraft() {
            this.closeRecord();
            this.editor = 'draft';
            this.form.studentId = this.studentFilter;
            this.error = '';
            this.notice = '';
            this.$nextTick(() => this.$refs.studentChoice?.focus());
        },

        openRecord(record) {
            this.closeRecord();
            this.selected = record;
            this.error = '';
            this.notice = '';
            this.$nextTick(() => this.$refs.recordHeading?.focus());
        },

        startCorrection() {
            const record = this.selected;
            this.editor = 'correction';
            this.form = { ...emptyForm(), date: DateInput.format(record.incidentDate), title: record.title, details: record.details };
            this.error = '';
            this.notice = '';
            this.$nextTick(() => this.$refs.incidentDate?.focus());
        },

        cancelEditor() {
            if (!this.selected) {
                this.closeRecord();
                this.$nextTick(() => this.$refs.newDraft?.focus());
            } else {
                this.editor = '';
                this.form = emptyForm();
                this.errors = {};
                this.$nextTick(() => this.$refs.recordHeading?.focus());
            }
            this.error = '';
        },

        openConfirmation() {
            this.confirming = true;
            this.$nextTick(() => this.$refs.cancelFinalization?.focus());
        },

        cancelConfirmation() {
            if (this.busy) return;
            this.confirming = false;
            this.$nextTick(() => this.$refs.finalizationTrigger?.focus());
        },

        hideHistory() {
            this.historyVersion++;
            this.historyOpen = false;
            this.historyLoading = false;
        },

        validate() {
            const incidentDate = DateInput.parse(this.form.date);
            const title = this.form.title.trim();
            const details = this.form.details.trim();
            const reason = this.form.reason.trim();
            const errors = {};
            if (this.editor === 'draft' && !this.form.studentId) errors.studentId = 'دانش‌آموز را انتخاب کنید.';
            if (!incidentDate) errors.date = 'تاریخ رویداد را به شکل نمونه وارد کنید.';
            if (!title || title.length > 160) errors.title = 'عنوانی با حداکثر ۱۶۰ نویسه وارد کنید.';
            if (!details || details.length > 4000) errors.details = 'شرحی با حداکثر ۴۰۰۰ نویسه وارد کنید.';
            if (this.editor === 'correction' && (!reason || reason.length > 1000)) errors.reason = 'دلیل اصلاح را با حداکثر ۱۰۰۰ نویسه وارد کنید.';
            this.errors = errors;
            if (Object.keys(errors).length) {
                this.error = Object.values(errors).join(' ');
                this.$nextTick(() => this.$refs.editorForm?.querySelector('[aria-invalid="true"]')?.focus());
                return null;
            }
            return { incidentDate, title, details, reason };
        },

        async save() {
            if (this.busy || this.stale) return;
            const changes = this.validate();
            if (!changes) return;
            const { incidentDate, title, details, reason } = changes;
            if (this.editor === 'draft') {
                await this.write('POST', '', { studentId: Number(this.form.studentId), incidentDate, title, details }, 'پیش‌نویس ایجاد شد.');
            } else {
                await this.write('PUT', `/${this.selected.id}/correction`, {
                    expectedRevision: this.selected.revision, incidentDate, title, details, reason
                }, 'اصلاح سابقه ثبت شد.');
            }
        },

        async finalize() {
            if (this.busy || this.stale) return;
            await this.write('PUT', `/${this.selected.id}/finalization`,
                { expectedRevision: this.selected.revision }, 'سابقه نهایی شد.');
        },

        async write(method, suffix, content, success) {
            const version = this.schoolVersion;
            this.busy = true;
            this.error = '';
            this.notice = '';
            try {
                const record = await this.request(method, suffix, content);
                if (version !== this.schoolVersion) return;
                this.openRecord(record);
                this.notice = success;
                this.items = this.items.map(item => item.id === record.id ? record : item);
                if (method === 'POST') {
                    this.studentFilter = String(record.studentId);
                    this.query = '';
                    await this.load();
                }
            } catch (error) {
                if (version !== this.schoolVersion) return;
                this.showError(error);
                if (error.status === 409) {
                    this.stale = true;
                    this.confirming = false;
                    this.error = 'سابقه تغییر کرده است. نسخهٔ کنونی را باز کنید و پیش از ثبت دوباره آن را بررسی کنید.';
                }
            } finally {
                if (version === this.schoolVersion) this.busy = false;
            }
        },

        async reviewCurrent() {
            if (this.busy || !this.selected) return;
            const version = this.schoolVersion;
            const { id, studentId } = this.selected;
            this.busy = true;
            this.error = '';
            try {
                const records = await this.request('GET', `?studentId=${studentId}&beforeId=${id + 1}`);
                if (version !== this.schoolVersion) return;
                const record = records.find(item => item.id === id);
                if (record) {
                    this.selected = record;
                    this.items = this.items.map(item => item.id === record.id ? record : item);
                    this.currentRevision = true;
                    this.hideHistory();
                    this.history = [];
                } else {
                    this.error = 'سابقه پیدا نشد. به فهرست برگردید و دوباره تلاش کنید.';
                }
            } catch (error) {
                if (version === this.schoolVersion) this.showError(error);
            } finally {
                if (version === this.schoolVersion) this.busy = false;
            }
        },

        async loadHistory(more = false) {
            if (this.historyLoading || !this.selected) return;
            const version = this.schoolVersion;
            const historyVersion = ++this.historyVersion;
            const id = this.selected.id;
            const cursor = more ? '?beforeRevision=' + this.history.at(-1).revision : '';
            this.historyOpen = true;
            this.historyLoading = true;
            this.historyRetry = false;
            this.error = '';
            try {
                const rows = await this.request('GET', `/${id}/revisions${cursor}`);
                if (version !== this.schoolVersion || historyVersion !== this.historyVersion || !this.historyOpen) return;
                this.history = more ? [...this.history, ...rows] : rows;
                this.historyMore = rows.length === pageSize;
            } catch (error) {
                if (version !== this.schoolVersion || historyVersion !== this.historyVersion || !this.historyOpen) return;
                this.showError(error);
                this.historyRetry = !this.blocked;
            } finally {
                if (version === this.schoolVersion && historyVersion === this.historyVersion) this.historyLoading = false;
            }
        }
    }));
});
