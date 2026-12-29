document.addEventListener('alpine:init', () => {
    const messages = {
        entitled: 'بخش آموزش فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای دسترسی به کلاس‌های تکمیلی با مدیر مدرسه تماس بگیرید.'
    };
    const invalidFields = 'فیلدهای مشخص‌شده را بررسی کنید.';
    const emptyForm = () => ({
        title: '', classId: '', teacherUserId: '',
        startDate: '', startTime: '', startOffset: '', endDate: '', endTime: '', endOffset: ''
    });
    const initial = () => ({
        period: 'UPCOMING', items: [], page: 0, requestedPage: 0, hasNext: false, query: '',
        loading: false, loaded: false, failed: false, blocked: false, busy: false, error: '', notice: '',
        choicesLoaded: false, classes: [], teachers: [], timeZone: '',
        editing: false, form: emptyForm(), errors: {},
        pendingCancellation: null, cancellationTrigger: null, cancelSubmitting: false
    });
    const formatters = new Map();

    function wall(instant, zone) {
        const fixed = /^(?:UTC|GMT|UT)?([+-])(\d{2}):(\d{2})(?::(\d{2}))?$/.exec(zone);
        if (fixed) {
            const [, sign, hours, minutes, seconds = '0'] = fixed;
            const offset = (Number(hours) * 3600 + Number(minutes) * 60 + Number(seconds)) * 1000;
            return wall(instant + (sign === '-' ? -offset : offset), 'UTC');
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
        // Compare the local and UTC values at the same precision reported by Intl.
        return Date.parse(local.date + 'T' + local.time + ':' + local.second + 'Z') - Math.floor(instant / 1000) * 1000;
    }

    function offsetLabel(offset) {
        const sign = offset < 0 ? '−' : '+';
        const minutes = Math.floor(Math.abs(offset) / 60_000);
        const hoursText = String(Math.floor(minutes / 60)).padStart(2, '0');
        const minutesText = String(minutes % 60).padStart(2, '0');
        return 'UTC' + sign + hoursText + ':' + minutesText;
    }

    function timeOptions(day, time, zone) {
        if (!day || !time || !zone) return [];
        const asUtc = Date.parse(day + 'T' + time + ':00Z');
        if (!Number.isFinite(asUtc)) return [];
        const hour = 3_600_000;
        // Include offsets before and after a clock change, then test the wall-time round trip.
        const offsets = new Set([-36, 0, 36].map(hours => offsetAt(asUtc + hours * hour, zone)));
        return [...offsets].map(offset => ({ offset, instant: asUtc - offset }))
            .filter(({ instant }) => offsetAt(instant, zone) + instant === asUtc)
            .sort((first, second) => first.instant - second.instant)
            .map(({ offset, instant }) => ({ value: new Date(instant).toISOString(), label: offsetLabel(offset) }));
    }

    function inputs(form, endpoint) {
        let date;
        try {
            date = DateInput.parse(form[endpoint + 'Date']);
        } catch (error) {
            if (!(error instanceof RangeError)) throw error;
        }
        const rawTime = DateInput.toAscii(form[endpoint + 'Time']).trim();
        const time = /^(?:[01]?\d|2[0-3]):[0-5]\d$/.test(rawTime) ? rawTime.padStart(5, '0') : null;
        return { date, time };
    }

    function identifier(value) {
        return /^[1-9]\d*$/.test(String(value)) && Number.isSafeInteger(Number(value)) ? Number(value) : null;
    }

    function normalizedText(value) {
        return DateInput.toAscii(value ?? '').replaceAll('ي', 'ی').replaceAll('ك', 'ک').trim().toLocaleLowerCase();
    }

    function choiceLabel(choice, choices) {
        return choices.some(item => item.id !== choice.id && item.name === choice.name)
            ? choice.name + ' — شناسهٔ ' + Calendar.digits(choice.id)
            : choice.name;
    }

    Alpine.data('extraClasses', mode => ({
        ...initial(),
        schoolId: null,
        generation: 0,

        init() {
            return this.changeSchool(localStorage.getItem('selectedSchoolId'));
        },

        destroy() {
            this.generation++;
        },

        restoreSchool(event) {
            if (!event.persisted) return;
            const selected = identifier(localStorage.getItem('selectedSchoolId'));
            if (selected !== this.schoolId || this.blocked) return this.changeSchool(selected, true);
            if (selected && !this.busy) return this.load(this.page);
        },

        changeSchool(value, force = false) {
            const schoolId = identifier(value);
            if (!force && schoolId === this.schoolId) return;
            this.generation++;
            this.resetDialog();
            Object.assign(this, initial(), { schoolId });
            if (schoolId) return this.load();
        },

        request(method, suffix = '', body) {
            const scope = mode === 'staff' ? 'admin' : 'me';
            const url = '/api/' + scope + '/schools/' + this.schoolId + '/extra-classes' + suffix;
            return SchoolApi.request(this.schoolId, method, url, body, messages);
        },

        async load(page = 0, preserveNotice = false) {
            if (!this.schoolId || this.blocked || this.loading) return;
            const generation = this.generation;
            this.loading = true;
            this.failed = false;
            this.requestedPage = page;
            this.error = '';
            if (!preserveNotice) this.notice = '';
            try {
                const [result, choices] = await Promise.all([
                    this.request('GET', '?' + new URLSearchParams({ period: this.period, page })),
                    mode === 'staff' && !this.choicesLoaded ? this.request('GET', '/choices') : null
                ]);
                if (generation !== this.generation) return;
                if (choices) {
                    this.classes = choices.classes;
                    this.teachers = choices.teachers;
                    this.choicesLoaded = true;
                }
                this.items = result.items;
                this.page = result.page;
                this.hasNext = result.hasNext;
                this.timeZone = result.timeZone;
                this.loaded = true;
                return true;
            } catch (error) {
                if (generation === this.generation && !this.showError(error)) {
                    this.failed = true;
                    this.items = [];
                }
            } finally {
                if (generation === this.generation) this.loading = false;
            }
        },

        showError(error) {
            const blocked = error.blocking || error.status === 401
                || (error.status === 403 && !error.csrfRejected);
            if (blocked) {
                this.generation++;
                this.resetDialog();
                Object.assign(this, initial(), { blocked: true });
            }
            this.error = SchoolApi.messageOf(error);
            return blocked;
        },

        retry() {
            return this.load(this.requestedPage, true);
        },

        setPeriod(period) {
            if (this.busy || this.loading || this.period === period) return;
            this.period = period;
            this.query = '';
            return this.load();
        },

        loadPage(page) {
            if (!this.busy && page >= 0) return this.load(page);
        },

        get visibleItems() {
            const query = normalizedText(this.query);
            if (!query) return this.items;
            return this.items.filter(item => [item.title, item.className, item.teacherName]
                .some(value => normalizedText(value).includes(query)));
        },

        get dateExample() {
            return this.timeZone ? DateInput.format(wall(Date.now(), this.timeZone).date) : '';
        },

        classLabel(choice) {
            return choiceLabel(choice, this.classes);
        },

        teacherLabel(choice) {
            return choiceLabel(choice, this.teachers);
        },

        formatInstant(value) {
            if (!value || !this.timeZone) return '';
            const instant = Date.parse(value);
            const local = wall(instant, this.timeZone);
            const time = local.second === '00' ? local.time : local.time + ':' + local.second;
            const offset = timeOptions(local.date, local.time, this.timeZone).length > 1
                ? ' (' + offsetLabel(offsetAt(instant, this.timeZone)) + ')'
                : '';
            return DateInput.formatLong(local.date) + '، ' + Calendar.digits(time) + offset;
        },

        statusLabel(item) {
            if (item.canceledAt) return 'لغوشده';
            return Date.parse(item.endsAt) <= Date.now() ? 'پایان‌یافته' : 'برنامه‌ریزی‌شده';
        },

        newSession() {
            if (mode !== 'staff' || this.busy || this.loading || !this.loaded) return;
            this.form = { ...emptyForm(), startDate: this.dateExample, endDate: this.dateExample };
            this.errors = {};
            this.error = '';
            this.notice = '';
            this.editing = true;
            this.$nextTick(() => this.$refs.formTitle?.focus());
        },

        closeForm(restoreFocus = true) {
            this.editing = false;
            this.form = emptyForm();
            this.errors = {};
            this.error = '';
            if (restoreFocus) this.focusReturn(this.$refs.createButton);
        },

        offsetOptions(endpoint) {
            const { date, time } = inputs(this.form, endpoint);
            const options = timeOptions(date, time, this.timeZone);
            return options.length > 1 ? options : [];
        },

        timeChanged(endpoint) {
            const field = endpoint + 'Offset';
            if (!this.offsetOptions(endpoint).some(option => option.value === this.form[field])) {
                this.form[field] = '';
            }
            delete this.errors[endpoint + 'Date'];
            delete this.errors[endpoint + 'Time'];
            delete this.errors[field];
        },

        readInstant(endpoint) {
            const { date, time } = inputs(this.form, endpoint);
            if (!date) this.errors[endpoint + 'Date'] = 'تاریخ معتبر وارد کنید.';
            if (!time) this.errors[endpoint + 'Time'] = 'ساعت را به شکل ساعت و دقیقه وارد کنید.';
            if (!date || !time) return null;
            const options = timeOptions(date, time, this.timeZone);
            if (!options.length) {
                this.errors[endpoint + 'Time'] = 'این ساعت محلی در تاریخ انتخاب‌شده وجود ندارد.';
                return null;
            }
            const offset = endpoint + 'Offset';
            const selected = options.length === 1 ? options[0] : options.find(option => option.value === this.form[offset]);
            if (!selected) this.errors[offset] = 'اختلاف ساعت با UTC را انتخاب کنید.';
            return selected?.value ?? null;
        },

        async saveSession() {
            if (mode !== 'staff' || !this.editing || this.busy || this.loading) return;
            this.errors = {};
            const title = this.form.title.trim();
            const classId = identifier(this.form.classId);
            const teacherUserId = identifier(this.form.teacherUserId);
            if (!title || [...title].length > 200 || title.includes('\0')) {
                this.errors.title = 'عنوان جلسه را با حداکثر ۲۰۰ نویسه وارد کنید.';
            }
            if (!classId || !this.classes.some(choice => choice.id === classId)) {
                this.errors.classId = 'کلاس را انتخاب کنید.';
            }
            if (!teacherUserId || !this.teachers.some(choice => choice.id === teacherUserId)) {
                this.errors.teacherUserId = 'معلم را انتخاب کنید.';
            }
            const startsAt = this.readInstant('start');
            const endsAt = this.readInstant('end');
            if (startsAt && endsAt && Date.parse(endsAt) <= Date.parse(startsAt)) {
                this.errors.endTime = 'زمان پایان باید بعد از زمان شروع باشد.';
            }
            if (Object.keys(this.errors).length) {
                this.error = invalidFields;
                this.$nextTick(() => this.$root.querySelector('[aria-invalid="true"]')?.focus());
                return;
            }

            const generation = this.generation;
            this.busy = true;
            this.error = '';
            this.notice = '';
            try {
                await this.request('POST', '', { title, classId, teacherUserId, startsAt, endsAt });
                if (generation !== this.generation) return;
                // Capture the heading before x-if removes the submitting form's Alpine scope.
                const heading = this.$refs.listHeading;
                this.closeForm(false);
                this.period = Date.parse(endsAt) <= Date.now() ? 'HISTORY' : 'UPCOMING';
                this.query = '';
                this.notice = 'جلسه برنامه‌ریزی شد.';
                await this.load(0, true);
                if (generation === this.generation) this.focusReturn(heading);
            } catch (error) {
                if (generation !== this.generation || this.showError(error)) return;
                this.$nextTick(() => this.focusSchedulingError(generation));
            } finally {
                if (generation === this.generation) this.busy = false;
            }
        },

        focusSchedulingError(generation) {
            if (generation !== this.generation || !this.editing || !this.error) return;
            const alert = this.$root.querySelector('[role="alert"]');
            if (!alert) return;
            // Alpine can finish x-show after $nextTick. Hidden alerts cannot receive focus.
            if (!alert.getClientRects().length) {
                requestAnimationFrame(() => this.focusSchedulingError(generation));
                return;
            }
            alert.tabIndex = -1;
            alert.focus({ preventScroll: true });
            alert.scrollIntoView({ block: 'center' });
        },

        sessionClass(item) {
            return item ? this.classLabel({ id: item.classId, name: item.className }) : '';
        },

        sessionTeacher(item) {
            if (!item) return '';
            if (mode !== 'staff') return item.teacherName || 'نام معلم در دسترس نیست';
            return item.teacherName
                ? this.teacherLabel({ id: item.teacherUserId, name: item.teacherName })
                : 'شناسهٔ ' + Calendar.digits(item.teacherUserId);
        },

        askCancellation(item, trigger) {
            if (mode !== 'staff' || item.canceledAt || this.busy || this.loading || this.$refs.cancellationDialog?.open) return;
            this.pendingCancellation = item;
            this.cancellationTrigger = trigger;
            this.$nextTick(() => {
                if (this.pendingCancellation?.id === item.id) this.$refs.cancellationDialog?.showModal();
            });
        },

        closeCancellation() {
            if (!this.cancelSubmitting) this.$refs.cancellationDialog?.close();
        },

        guardCancellation(event) {
            if (this.cancelSubmitting) event.preventDefault();
        },

        cancellationClosed() {
            if (this.$refs.cancellationDialog?.open) return;
            const trigger = this.cancellationTrigger;
            this.pendingCancellation = null;
            this.cancellationTrigger = null;
            if (trigger) this.focusReturn(trigger);
        },

        resetDialog() {
            this.pendingCancellation = null;
            this.cancellationTrigger = null;
            this.$refs.cancellationDialog?.close();
        },

        focusReturn(trigger) {
            const generation = this.generation;
            const restore = () => {
                if (generation !== this.generation || this.editing || this.loading || this.blocked
                    || this.failed || this.pendingCancellation) return;
                const target = trigger?.isConnected && !trigger.disabled ? trigger : this.$refs.listHeading;
                if (!target?.isConnected) return;
                // x-show may still hide the list when Alpine runs the next tick.
                if (!target.getClientRects().length) {
                    requestAnimationFrame(restore);
                    return;
                }
                target.focus();
            };
            this.$nextTick(restore);
        },

        async confirmCancellation() {
            if (mode !== 'staff' || !this.pendingCancellation || !this.$refs.cancellationDialog?.open || this.busy) return;
            const generation = this.generation;
            const { id } = this.pendingCancellation;
            const trigger = this.cancellationTrigger;
            let canceled = false;
            this.cancelSubmitting = true;
            this.busy = true;
            this.error = '';
            this.notice = '';
            try {
                await this.request('PUT', '/' + id + '/cancellation');
                if (generation !== this.generation) return;
                canceled = true;
                this.resetDialog();
                this.notice = 'جلسه لغو شد.';
                const loaded = await this.load(this.page, true);
                if (generation !== this.generation) return;
                if (loaded && this.page > 0 && !this.items.length) await this.load(this.page - 1, true);
            } catch (error) {
                if (generation === this.generation && !this.showError(error)) this.resetDialog();
            } finally {
                if (generation === this.generation) {
                    this.busy = false;
                    this.cancelSubmitting = false;
                    this.focusReturn(canceled ? null : trigger);
                }
            }
        }
    }));
});
