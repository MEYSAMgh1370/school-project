document.addEventListener('alpine:init', () => {
    const messages = {
        entitled: 'بخش آموزش فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای دسترسی به این بخش با مدیر مدرسه تماس بگیرید.'
    };
    const blankForm = () => ({
        studentId: '', counselorUserId: '', startDate: '', startTime: '', startOffset: '', endDate: '', endTime: '', endOffset: ''
    });
    const initial = () => ({
        error: '', notice: '', blocked: false, loading: false, loaded: false, failed: false,
        items: [], page: 0, requestedPage: 0, period: 'UPCOMING', hasNext: false, query: '', students: [], counselors: [],
        editing: '', editingAppointment: null, staleEdit: false, form: blankForm(), errors: {}, busy: false, pendingCancel: null,
        selected: null, notes: [], notePage: 0, requestedNotePage: 0, hasMoreNotes: false,
        notesLoading: false, notesFailed: false, noteBody: ''
    });

    function clock(instant) {
        const date = new Date(instant);
        return String(date.getHours()).padStart(2, '0') + ':' + String(date.getMinutes()).padStart(2, '0');
    }

    function wallTime(value, clockValue) {
        let iso;
        try {
            iso = DateInput.parse(value);
        } catch (error) {
            if (!(error instanceof RangeError)) throw error;
        }
        const time = DateInput.toAscii(clockValue).trim();
        return { iso, time: /^(?:[01]?[0-9]|2[0-3]):[0-5][0-9]$/.test(time) ? time.padStart(5, '0') : null };
    }

    function localTimes(iso, time) {
        if (!iso || !time) return [];
        const wall = iso + 'T' + time;
        const utcMillis = Date.parse(wall + ':00Z');
        if (!Number.isFinite(utcMillis)) return [];
        const hour = 60 * 60 * 1000;
        const offsets = new Set([-36, 0, 36].map(hours => new Date(utcMillis + hours * hour).getTimezoneOffset()));
        return [...offsets].map(offset => new Date(utcMillis + offset * 60 * 1000))
            .filter(candidate => DateInput.isoOf(candidate) === iso && clock(candidate) === time)
            .sort((first, second) => first - second);
    }

    function offsetChoice(date) {
        const offset = -date.getTimezoneOffset();
        const prefix = offset < 0 ? '−' : '+';
        const hours = String(Math.floor(Math.abs(offset) / 60)).padStart(2, '0');
        const minutes = String(Math.abs(offset) % 60).padStart(2, '0');
        return { value: date.toISOString(), label: 'UTC' + prefix + hours + ':' + minutes };
    }

    function compareInstants(first, second) {
        const milliseconds = Date.parse(first) - Date.parse(second);
        if (milliseconds) return milliseconds;
        // API timestamps can carry more precision than Date retains.
        const fraction = instant => (instant.match(/\.(\d+)Z$/)?.[1] || '').padEnd(9, '0');
        return Number(fraction(first)) - Number(fraction(second));
    }

    Alpine.data('counselingPage', mode => ({
        ...initial(),
        schoolId: null,
        deviceTimeZone: Intl.DateTimeFormat().resolvedOptions().timeZone,
        generation: 0,
        noteRequest: 0,

        init() {
            for (const field of Object.keys(blankForm())) {
                this.$watch('form.' + field, () => {
                    delete this.errors[field];
                    if (!Object.keys(this.errors).length && this.error === 'فیلدهای مشخص‌شده را بررسی کنید.') this.error = '';
                });
            }
            this.changeSchool(localStorage.getItem('selectedSchoolId'));
        },

        destroy() {
            this.generation++;
        },

        restoreSchool(event) {
            if (!event.persisted) return;
            const schoolId = Number(localStorage.getItem('selectedSchoolId')) || null;
            if (schoolId !== this.schoolId) this.changeSchool(schoolId);
            else if (mode === 'notes') {
                this.closeNotes();
                this.load();
            }
        },

        changeSchool(id) {
            const schoolId = Number(id) || null;
            if (schoolId === this.schoolId) return;
            this.generation++;
            this.dismissCancel();
            Object.assign(this, initial(), { schoolId });
            if (schoolId) return this.load();
        },

        request(method, suffix = '', data) {
            const scope = mode === 'family' ? 'me' : 'admin';
            const resource = mode === 'notes' ? 'counseling-notes' : 'counseling-appointments';
            return SchoolApi.request(this.schoolId, method,
                `/api/${scope}/schools/${this.schoolId}/${resource}${suffix}`, data, messages);
        },

        fail(error) {
            const text = SchoolApi.messageOf(error);
            const blocked = error.blocking || error.status === 401
                || (error.status === 403 && !error.csrfRejected);
            if (blocked) {
                this.generation++;
                this.dismissCancel();
                Object.assign(this, initial(), { blocked: true });
            }
            this.error = blocked && !error.blocking ? text + ' با مدیر مدرسه تماس بگیرید.' : text;
            return blocked;
        },

        async load(page = 0, preserveNotice = false) {
            if (this.loading || this.blocked || !this.schoolId) return;
            const generation = this.generation;
            this.requestedPage = page;
            this.loading = true;
            this.failed = false;
            this.error = '';
            if (!preserveNotice) this.notice = '';
            try {
                const [schedule, choices] = await Promise.all([
                    this.request('GET', '?page=' + page + '&period=' + this.period),
                    mode === 'staff' && !this.loaded ? this.request('GET', '/choices') : null
                ]);
                if (generation !== this.generation) return;
                this.items = schedule.items;
                this.page = schedule.page;
                this.hasNext = schedule.hasNext;
                this.loaded = true;
                if (choices) {
                    this.students = choices.students;
                    this.counselors = choices.counselors;
                }
            } catch (error) {
                if (generation === this.generation) {
                    this.items = [];
                    this.failed = !this.fail(error);
                }
            } finally {
                if (generation === this.generation) this.loading = false;
            }
        },

        retryList() {
            return this.load(this.requestedPage);
        },

        setPeriod(period) {
            if (this.loading || this.busy || this.period === period) return;
            this.period = period;
            this.items = [];
            return this.load();
        },

        choiceLabel(choice, collection) {
            return collection.some(other => other.id !== choice.id && other.name === choice.name)
                ? choice.name + ' — شناسهٔ ' + Calendar.digits(choice.id) : choice.name;
        },

        get visibleItems() {
            const term = this.query.trim().toLocaleLowerCase();
            return this.items.filter(item => [item.studentName, item.counselorName]
                .some(name => (name || '').toLocaleLowerCase().includes(term)));
        },

        timestamp(instant) {
            return DateInput.formatLong(DateInput.isoOf(new Date(instant))) + '، ' + Calendar.digits(clock(instant));
        },

        startBooking() {
            this.form = blankForm();
            this.editing = 'new';
            this.error = '';
            this.notice = '';
            this.errors = {};
            this.$nextTick(() => this.$refs.bookingStudent?.focus());
        },

        startReschedule(item) {
            this.form = {
                ...blankForm(), studentId: String(item.studentId), counselorUserId: String(item.counselorUserId),
                startDate: DateInput.format(DateInput.isoOf(new Date(item.startsAt))),
                startTime: Calendar.digits(clock(item.startsAt)),
                endDate: DateInput.format(DateInput.isoOf(new Date(item.endsAt))),
                endTime: Calendar.digits(clock(item.endsAt))
            };
            this.editingAppointment = item;
            this.staleEdit = false;
            this.form.startOffset = this.originalChoice('start', item.startsAt);
            this.form.endOffset = this.originalChoice('end', item.endsAt);
            this.editing = 'reschedule';
            this.error = '';
            this.notice = '';
            this.errors = {};
            this.$nextTick(() => this.$refs.bookingStart?.focus());
        },

        discardForm() {
            const id = this.editingAppointment?.id;
            this.editing = '';
            this.editingAppointment = null;
            this.staleEdit = false;
            this.form = blankForm();
            this.errors = {};
            this.error = '';
            this.$nextTick(() => (document.getElementById('counseling-item-' + id) || this.$refs.newBooking)?.focus());
        },

        timeOffsets(prefix) {
            const { iso, time } = wallTime(this.form[prefix + 'Date'], this.form[prefix + 'Time']);
            const times = localTimes(iso, time);
            return times.length > 1 ? times.map(offsetChoice) : [];
        },

        originalChoice(prefix, instant) {
            const minute = new Date(instant);
            minute.setUTCSeconds(0, 0);
            const value = minute.toISOString();
            return this.timeOffsets(prefix).some(option => option.value === value) ? value : '';
        },

        formInstant(dateField, timeField) {
            const { iso, time } = wallTime(this.form[dateField], this.form[timeField]);
            if (!iso) this.errors[dateField] = 'تاریخ معتبر وارد کنید.';
            if (!time) this.errors[timeField] = 'زمان را به شکل ساعت و دقیقه وارد کنید.';
            if (!iso || !time) return null;
            const prefix = dateField === 'startDate' ? 'start' : 'end';
            const offsetField = prefix + 'Offset';
            const originalInstant = this.editingAppointment?.[prefix === 'start' ? 'startsAt' : 'endsAt'];
            if (originalInstant) {
                const original = new Date(originalInstant);
                if (DateInput.isoOf(original) === iso && clock(original) === time
                        && (!this.form[offsetField] || this.form[offsetField] === this.originalChoice(prefix, originalInstant))) {
                    return originalInstant;
                }
            }
            const times = localTimes(iso, time);
            if (!times.length) {
                this.errors[timeField] = 'این ساعت در تاریخ انتخاب‌شده معتبر نیست.';
                return null;
            }
            if (times.length === 1) return times[0].toISOString();
            const selected = times.find(candidate => candidate.toISOString() === this.form[offsetField]);
            if (!selected) this.errors[offsetField] = 'اختلاف ساعت با UTC را انتخاب کنید.';
            return selected?.toISOString() || null;
        },

        async saveAppointment() {
            if (this.busy || !this.editing || this.staleEdit) return;
            this.errors = {};
            const creating = this.editing === 'new';
            if (creating && !this.form.studentId) this.errors.studentId = 'دانش‌آموز را انتخاب کنید.';
            if (creating && !this.form.counselorUserId) this.errors.counselorUserId = 'مشاور را انتخاب کنید.';
            const start = this.formInstant('startDate', 'startTime');
            const end = this.formInstant('endDate', 'endTime');
            if (start && end && compareInstants(end, start) <= 0) this.errors.endTime = 'زمان پایان باید بعد از شروع باشد.';
            if (Object.keys(this.errors).length) {
                this.error = 'فیلدهای مشخص‌شده را بررسی کنید.';
                this.$nextTick(() => document.querySelector('main [aria-invalid="true"]')?.focus());
                return;
            }
            const payload = { startsAt: start, endsAt: end };
            if (creating) Object.assign(payload, {
                studentId: Number(this.form.studentId), counselorUserId: Number(this.form.counselorUserId)
            });
            else payload.expectedRevision = this.editingAppointment.revision;
            await this.write(creating ? 'POST' : 'PUT', creating ? '' : '/' + this.editingAppointment.id + '/schedule',
                payload, creating ? 'جلسه رزرو شد.' : 'زمان جلسه تغییر کرد.', async () => {
                    this.discardForm();
                    await this.load(0, true);
                }, error => {
                    if (error.type?.endsWith('/counseling-appointment-stale')) this.staleEdit = true;
                });
        },

        async reviewLatest() {
            if (this.busy || !this.staleEdit || !this.editingAppointment) return;
            const generation = this.generation;
            this.busy = true;
            try {
                const item = await this.request('GET', '/' + this.editingAppointment.id);
                if (generation !== this.generation) return;
                if (item.canceledAt) {
                    this.discardForm();
                    await this.setHistoryAfterCancellation();
                } else {
                    this.startReschedule(item);
                }
            } catch (error) {
                if (generation === this.generation) this.fail(error);
            } finally {
                if (generation === this.generation) this.busy = false;
            }
        },

        async setHistoryAfterCancellation() {
            const generation = this.generation;
            this.period = 'HISTORY';
            await this.load();
            if (generation === this.generation && !this.failed) this.notice = 'این جلسه لغو شده است.';
        },

        askCancel(item) {
            this.pendingCancel = item;
            this.$refs.cancelDialog.showModal();
        },

        dismissCancel() {
            this.$refs?.cancelDialog?.close();
            this.pendingCancel = null;
        },

        async cancelAppointment() {
            const appointment = this.pendingCancel;
            this.dismissCancel();
            if (!appointment) return;
            const { id, revision } = appointment;
            await this.write('PUT', '/' + id + '/cancellation', { expectedRevision: revision }, 'جلسه لغو شد.', async () => {
                await this.load(this.page, true);
                this.$nextTick(() => (document.getElementById('counseling-item-' + id) || this.$refs.newBooking)?.focus());
            }, async error => {
                if (!error.type?.endsWith('/counseling-appointment-stale')) return;
                const generation = this.generation;
                await this.load();
                if (generation === this.generation && !this.failed) this.error = SchoolApi.messageOf(error);
            });
        },

        async openNotes(item) {
            this.closeNotes();
            this.selected = item;
            this.notice = '';
            this.$nextTick(() => this.$refs.noteHeading?.focus());
            await this.loadNotes();
        },

        closeNotes(restoreFocus = false) {
            const id = this.selected?.id;
            this.noteRequest++;
            Object.assign(this, {
                selected: null, notes: [], noteBody: '', errors: {}, notePage: 0, hasMoreNotes: false,
                notesLoading: false, notesFailed: false, error: '', notice: ''
            });
            if (restoreFocus) this.$nextTick(() => document.getElementById('counseling-item-' + id)?.focus());
        },

        async loadNotes(page = 0, preserveError = false) {
            if (!this.selected || this.blocked) return;
            const generation = this.generation;
            const request = ++this.noteRequest;
            this.requestedNotePage = page;
            this.notesLoading = true;
            this.notesFailed = false;
            if (!preserveError) this.error = '';
            try {
                const data = await this.request('GET', '/' + this.selected.id + '?page=' + page);
                if (generation !== this.generation || request !== this.noteRequest) return;
                this.notes = data.items;
                this.notePage = data.page;
                this.hasMoreNotes = data.hasNext;
            } catch (error) {
                if (generation !== this.generation || request !== this.noteRequest) return;
                if (error.status === 404) this.closeNotes();
                else this.notes = [];
                this.notesFailed = !this.fail(error) && Boolean(this.selected);
            } finally {
                if (generation === this.generation && request === this.noteRequest) this.notesLoading = false;
            }
        },

        retryNotes() {
            return this.loadNotes(this.requestedNotePage);
        },

        async saveNote() {
            if (!this.selected || this.selected.canceledAt) return;
            const body = this.noteBody.trim();
            this.errors = {};
            if (!body || body.length > 4000) {
                this.error = this.errors.note = 'متن یادداشت را با حداکثر ۴۰۰۰ نویسه وارد کنید.';
                this.$nextTick(() => this.$refs.noteBody?.focus());
                return;
            }
            await this.write('POST', '/' + this.selected.id, { body }, 'یادداشت ثبت شد.', async () => {
                this.noteBody = '';
                await this.loadNotes();
            }, error => {
                if (error.status === 404) {
                    this.closeNotes();
                    this.fail(error);
                }
                if (error.status === 409 && this.selected) this.selected = { ...this.selected, canceledAt: true };
            });
        },

        async write(method, suffix, data, notice, success, recover) {
            if (this.busy || this.blocked || !this.schoolId) return;
            const generation = this.generation;
            this.busy = true;
            this.error = '';
            this.notice = '';
            try {
                const response = await this.request(method, suffix, data);
                if (generation !== this.generation) return;
                this.notice = notice;
                await success(response);
            } catch (error) {
                if (generation === this.generation && !this.fail(error)) await recover?.(error);
            } finally {
                if (generation === this.generation) this.busy = false;
            }
        }
    }));
});
