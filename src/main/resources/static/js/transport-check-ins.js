document.addEventListener('alpine:init', () => {
    const listPath = '/manage-transport';
    const labels = { BOARDING: 'سوار شدن', DROP_OFF: 'پیاده شدن' };
    const messages = {
        entitled: 'سرویس مدرسه فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای دسترسی به ثبت‌های سرویس با مدیر مدرسه تماس بگیرید.'
    };
    const invalidFields = 'فیلدهای مشخص‌شده را بررسی کنید.';
    const emptyForm = () => ({ studentId: '', kind: 'BOARDING', time: '', offset: '', reason: '', action: 'replace' });
    const initial = () => ({
        timeZone: '', tripDate: '', dateInput: '', students: [], studentLabels: {},
        items: [], page: 0, requestedPage: 0, hasNext: false, query: '',
        record: null, audit: [], studentQuery: '', editing: false, form: emptyForm(),
        errors: {}, error: '', notice: '', loading: false, loaded: false, failed: false, busy: false,
        blocked: false, missing: false, duplicateHref: '', stale: false
    });
    const formatters = new Map();

    function wall(instant, zone) {
        const fixedOffset = /^(?:(?:UTC|GMT|UT))?([+-])(\d{2}):(\d{2})(?::(\d{2}))?$/.exec(zone);
        if (fixedOffset) {
            const [, sign, hours, minutes, seconds = '0'] = fixedOffset;
            const offsetMillis = (sign === '-' ? -1 : 1) * (Number(hours) * 3600 + Number(minutes) * 60 + Number(seconds)) * 1000;
            return wall(instant + offsetMillis, 'UTC');
        }
        if (zone === 'Z' || zone === 'UT') zone = 'UTC';
        if (!formatters.has(zone)) {
            formatters.set(zone, new Intl.DateTimeFormat('en-GB', {
                timeZone: zone, calendar: 'iso8601', numberingSystem: 'latn', hourCycle: 'h23',
                year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit'
            }));
        }
        const parts = Object.fromEntries(formatters.get(zone).formatToParts(instant).map(part => [part.type, part.value]));
        return {
            date: parts.year.padStart(4, '0') + '-' + parts.month + '-' + parts.day,
            time: parts.hour + ':' + parts.minute,
            second: parts.second
        };
    }

    function offsetAt(instant, zone) {
        const local = wall(instant, zone);
        // Intl reports wall time only to the second. Compare to the same precision.
        return Date.parse(local.date + 'T' + local.time + ':' + local.second + 'Z') - Math.floor(instant / 1000) * 1000;
    }

    function timeOptions(day, time, zone) {
        if (!day || !time || !zone) return [];
        const asUtc = Date.parse(day + 'T' + time + ':00Z');
        const hour = 3_600_000;
        // Sample both sides of any offset change near this wall time and round-trip each candidate.
        const offsets = new Set([-36, 0, 36].map(hours => offsetAt(asUtc + hours * hour, zone)));
        return [...offsets].map(offset => ({ offset, instant: asUtc - offset }))
            .filter(({ instant }) => offsetAt(instant, zone) + instant === asUtc)
            .sort((first, second) => first.instant - second.instant)
            .map(({ offset, instant }) => {
                const sign = offset < 0 ? '−' : '+';
                const minutes = Math.floor(Math.abs(offset) / 60_000);
                const text = String(Math.floor(minutes / 60)).padStart(2, '0') + ':' + String(minutes % 60).padStart(2, '0');
                return { value: new Date(instant).toISOString(), label: 'UTC' + sign + text, offset };
            });
    }

    function clockText(value) {
        const text = DateInput.toAscii(value).trim();
        return /^(?:[01]?\d|2[0-3]):[0-5]\d$/.test(text) ? text.padStart(5, '0') : '';
    }

    function validDay(day) {
        if (!/^\d{4}-\d{2}-\d{2}$/.test(day || '')) return false;
        const date = new Date(day + 'T00:00:00Z');
        return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === day;
    }

    function identifier(value) {
        return /^[1-9]\d*$/.test(String(value)) && Number.isSafeInteger(Number(value)) ? Number(value) : null;
    }

    function keyPath(studentId, tripDate, kind) {
        return '/students/' + studentId + '/trips/' + tripDate + '/' + kind;
    }

    function searchText(value) {
        return DateInput.toAscii(value).trim().toLocaleLowerCase();
    }

    Alpine.data('transportCheckIns', mode => ({
        ...initial(),
        schoolId: null,
        generation: 0,
        route: null,

        init() {
            const params = new URLSearchParams(location.search);
            this.route = {
                schoolId: identifier(params.get('schoolId')),
                studentId: identifier(params.get('studentId')),
                tripDate: params.get('tripDate'),
                kind: params.get('kind')
            };
            return this.changeSchool(localStorage.getItem('selectedSchoolId'), true);
        },

        destroy() {
            this.generation++;
        },

        restoreSchool(event) {
            if (!event.persisted) return;
            const current = identifier(localStorage.getItem('selectedSchoolId'));
            if (current !== this.schoolId) return this.changeSchool(current);
            if (!this.editing && current) return this.retry();
        },

        changeSchool(value, first = false) {
            const schoolId = identifier(value);
            if (!first && schoolId === this.schoolId) return;
            this.generation++;
            this.closeVoid();
            Object.assign(this, initial(), { schoolId });
            if (!schoolId) return;
            if (mode === 'detail' && this.route.schoolId !== schoolId) {
                location.replace(listPath);
                return;
            }
            const routeDate = first && validDay(this.route.tripDate) ? this.route.tripDate : '';
            this.tripDate = routeDate;
            if (mode === 'detail' && (!routeDate || !this.route.studentId || !Object.hasOwn(labels, this.route.kind))) {
                this.missing = true;
                return;
            }
            return this.load();
        },

        request(method, suffix, data) {
            return SchoolApi.request(this.schoolId, method,
                '/api/admin/schools/' + this.schoolId + '/transport-check-ins' + suffix, data, messages);
        },

        acceptChoices(choices) {
            this.timeZone = choices.timeZone;
            this.students = choices.students;
            const counts = new Map();
            for (const student of this.students) counts.set(student.name, (counts.get(student.name) ?? 0) + 1);
            this.studentLabels = Object.fromEntries(this.students.map(({ id, name }) =>
                [id, counts.get(name) > 1 ? name + ' — شناسهٔ ' + Calendar.digits(id) : name]));
            if (!this.tripDate) this.tripDate = wall(Date.now(), this.timeZone).date;
            this.dateInput = DateInput.format(this.tripDate);
        },

        async load(page = 0, preserveNotice = false) {
            if (!this.schoolId || this.blocked || this.loading || (mode === 'detail' && this.missing)) return;
            const generation = this.generation;
            this.requestedPage = page;
            this.loading = true;
            this.failed = false;
            this.error = '';
            if (!preserveNotice) this.notice = '';
            try {
                if (!this.timeZone) {
                    const choices = await this.request('GET', '/choices');
                    if (generation !== this.generation) return;
                    this.acceptChoices(choices);
                }
                if (mode === 'detail') {
                    const { studentId, kind } = this.route;
                    const history = await this.request('GET', keyPath(studentId, this.tripDate, kind) + '/history');
                    if (generation !== this.generation) return;
                    this.audit = [...history].reverse();
                    this.record = this.audit[0] ?? null;
                    this.missing = !this.record;
                } else {
                    const result = await this.request('GET', '?' + new URLSearchParams({ tripDate: this.tripDate, page }));
                    if (generation !== this.generation) return;
                    this.items = result.items;
                    this.page = result.page;
                    this.hasNext = result.hasNext;
                }
                this.loaded = true;
                return true;
            } catch (error) {
                if (generation !== this.generation) return;
                if (mode === 'detail' && error.status === 404) {
                    this.missing = true;
                    this.record = null;
                    this.audit = [];
                    this.editing = false;
                } else {
                    this.failed = !this.showError(error);
                }
            } finally {
                if (generation === this.generation) this.loading = false;
            }
        },

        showError(error) {
            const blocked = error.blocking || error.status === 401 || (error.status === 403 && !error.csrfRejected);
            if (blocked) {
                this.generation++;
                this.closeVoid();
                Object.assign(this, initial(), { blocked: true });
            }
            this.error = SchoolApi.messageOf(error);
            return blocked;
        },

        retry() {
            return this.load(this.requestedPage);
        },

        loadList(page) {
            if (!this.busy) return this.load(page);
        },

        setDate() {
            if (this.busy || this.loading) return;
            let day;
            try {
                day = DateInput.parse(this.dateInput);
            } catch (error) {
                if (!(error instanceof RangeError)) throw error;
            }
            if (!day) {
                this.errors.date = 'تاریخ سفر معتبر وارد کنید.';
                this.reportValidation();
                return;
            }
            this.tripDate = day;
            this.dateInput = DateInput.format(day);
            this.items = [];
            this.hasNext = false;
            this.loaded = false;
            this.closeForm(false);
            return this.load();
        },

        get visibleItems() {
            const term = searchText(this.query);
            return this.items.filter(item => searchText(this.studentLabel(item.studentId)).includes(term)
                || searchText(item.studentId).includes(term) || searchText(this.typeLabel(item.kind)).includes(term));
        },

        get studentOptions() {
            const term = searchText(this.studentQuery);
            return this.students.filter(student => !term || String(student.id) === String(this.form.studentId)
                || searchText(this.studentLabel(student.id)).includes(term) || searchText(student.id).includes(term));
        },

        studentLabel(id) {
            return this.studentLabels[id] ?? 'دانش‌آموز — شناسهٔ ' + Calendar.digits(id);
        },

        typeLabel(kind) {
            return labels[kind] ?? '';
        },

        formatDate(iso) {
            return iso ? DateInput.formatLong(iso) : '';
        },

        formatInstant(value) {
            if (!value || !this.timeZone) return '';
            const instant = Date.parse(value);
            const local = wall(instant, this.timeZone);
            const time = local.second === '00' ? local.time : local.time + ':' + local.second;
            const options = timeOptions(local.date, local.time, this.timeZone);
            const offset = options.length > 1
                ? options.find(option => option.offset === offsetAt(instant, this.timeZone))?.label : '';
            const offsetText = offset ? ' (\u2066' + offset + '\u2069)' : '';
            return this.formatDate(local.date) + '، ' + Calendar.digits(time) + offsetText;
        },

        detailHref(item) {
            return listPath + '/check-in?' + new URLSearchParams({
                schoolId: this.schoolId, studentId: item.studentId, tripDate: item.tripDate, kind: item.kind
            });
        },

        get backHref() {
            return this.tripDate ? listPath + '?' + new URLSearchParams({ tripDate: this.tripDate }) : listPath;
        },

        openRecord() {
            if (this.busy || this.loading) return;
            this.openForm();
            const now = wall(Date.now(), this.timeZone);
            if (now.date === this.tripDate) this.form.time = Calendar.digits(now.time);
        },

        openCorrection() {
            if (!this.record || this.busy || this.loading) return;
            this.openForm();
            if (this.record.occurredAt) {
                const timestamp = Date.parse(this.record.occurredAt);
                this.form.time = Calendar.digits(wall(timestamp, this.timeZone).time);
                this.setOffsetFor(timestamp);
            }
        },

        openForm() {
            this.form = emptyForm();
            this.errors = {};
            this.error = '';
            this.notice = '';
            this.stale = false;
            this.duplicateHref = '';
            this.studentQuery = '';
            this.editing = true;
            this.$nextTick(() => this.$refs.formStart?.focus());
        },

        closeForm(restoreFocus = true) {
            this.closeVoid();
            this.form = emptyForm();
            this.errors = {};
            this.error = '';
            this.editing = false;
            this.stale = false;
            this.duplicateHref = '';
            if (restoreFocus) this.$nextTick(() => this.$refs.openForm?.focus());
        },

        get offsetOptions() {
            const options = timeOptions(this.tripDate, clockText(this.form.time), this.timeZone);
            return options.length > 1 ? options : [];
        },

        setOffsetFor(instant) {
            this.form.offset = this.offsetOptions.find(option => option.offset === offsetAt(instant, this.timeZone))?.value ?? '';
        },

        timeChanged() {
            if (!this.offsetOptions.some(option => option.value === this.form.offset)) this.form.offset = '';
            delete this.errors.time;
            delete this.errors.offset;
        },

        readInstant(original = null) {
            const clock = clockText(this.form.time);
            if (!clock) {
                this.errors.time = 'زمان را به شکل ساعت و دقیقه وارد کنید.';
                return null;
            }
            const options = timeOptions(this.tripDate, clock, this.timeZone);
            if (!options.length) {
                this.errors.time = 'این ساعت در تاریخ سفر معتبر نیست.';
                return null;
            }
            const option = options.length === 1 ? options[0] : options.find(candidate => candidate.value === this.form.offset);
            if (!option) {
                this.errors.offset = 'اختلاف ساعت با UTC را انتخاب کنید.';
                return null;
            }
            if (Date.parse(option.value) > Date.now()) {
                this.errors.time = 'زمان رویداد نمی‌تواند در آینده باشد.';
                return null;
            }
            if (original) {
                const instant = Date.parse(original);
                const local = wall(instant, this.timeZone);
                if (local.date === this.tripDate && local.time === clock && offsetAt(instant, this.timeZone) === option.offset) {
                    return original;
                }
            }
            return option.value;
        },

        reportValidation() {
            this.error = invalidFields;
            this.$nextTick(() => this.$root.querySelector('[aria-invalid="true"]')?.focus());
        },

        async saveRecord() {
            if (!this.editing || this.busy || this.loading) return;
            this.errors = {};
            this.duplicateHref = '';
            const studentId = identifier(this.form.studentId);
            const kind = this.form.kind;
            if (!studentId || !this.students.some(student => student.id === studentId)) {
                this.errors.studentId = 'دانش‌آموز را انتخاب کنید.';
            }
            if (!Object.hasOwn(labels, kind)) this.errors.kind = 'نوع رویداد را انتخاب کنید.';
            const occurredAt = this.readInstant();
            if (Object.keys(this.errors).length) return this.reportValidation();
            const tripDate = this.tripDate;
            await this.write(keyPath(studentId, tripDate, kind), { occurredAt }, async () => {
                this.closeForm();
                this.notice = 'رویداد ثبت شد.';
                await this.load(0, true);
            }, error => {
                if (error.type?.endsWith('/transport-check-in-already-recorded')) {
                    this.duplicateHref = this.detailHref({ studentId, tripDate, kind });
                }
            });
        },

        saveCorrection() {
            return this.prepareCorrection(false);
        },

        submitVoid() {
            if (!this.$refs.voidDialog.open) return;
            return this.prepareCorrection(true);
        },

        async prepareCorrection(confirmed) {
            if (!this.record || !this.editing || this.stale || this.busy || this.loading) return;
            this.errors = {};
            const reason = this.form.reason.trim();
            if (!reason || [...reason].length > 500) this.errors.reason = 'دلیل اصلاح را با حداکثر ۵۰۰ نویسه وارد کنید.';
            const voiding = this.form.action === 'void';
            const occurredAt = voiding ? null : this.readInstant(this.record.occurredAt);
            if (Object.keys(this.errors).length) {
                this.closeVoid();
                return this.reportValidation();
            }
            if (voiding && !confirmed) {
                this.$refs.voidDialog.showModal();
                return;
            }
            this.closeVoid();
            const { studentId, tripDate, kind, revision } = this.record;
            await this.write(keyPath(studentId, tripDate, kind) + '/correction',
                { expectedRevision: revision, occurredAt, reason }, async result => {
                    this.closeForm();
                    if (result.revision === revision) this.notice = 'ثبت رویداد تغییری نکرد.';
                    else this.notice = voiding ? 'ثبت رویداد باطل شد.' : 'اصلاح ثبت شد.';
                    await this.load(0, true);
                }, error => {
                    if (error.type?.endsWith('/transport-check-in-stale')) this.stale = true;
                });
        },

        closeVoid() {
            this.$refs?.voidDialog?.close();
        },

        voidClosed() {
            this.$nextTick(() => this.$refs.correctionSubmit?.focus());
        },

        async reloadCorrection() {
            if (!this.stale || this.loading || this.busy) return;
            const renewed = await this.load(0, true);
            if (!renewed || !this.record) return;
            this.stale = false;
            this.notice = 'آخرین نسخه بارگذاری شد. اطلاعات و پیش‌نویس اصلاح را بررسی کنید.';
        },

        async write(path, data, afterSuccess, afterFailure) {
            const generation = this.generation;
            this.busy = true;
            this.error = '';
            this.notice = '';
            try {
                const result = await this.request('PUT', path, data);
                if (generation === this.generation) await afterSuccess(result);
            } catch (error) {
                if (generation === this.generation && !this.showError(error)) afterFailure(error);
            } finally {
                if (generation === this.generation) this.busy = false;
            }
        }
    }));
});
