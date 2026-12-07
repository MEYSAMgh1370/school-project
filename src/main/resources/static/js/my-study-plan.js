// «برنامه‌ی مطالعه‌ی من» (دانش‌آموز) - گرید هفتگی از StudyInterval های
// خودِ کاربر + یک تب آمار، هر دو کاملاً از یک fetch هفتگی محاسبه می‌شوند
// (هیچ endpoint جداگانه‌ای برای آمار لازم نیست). داده از
// studyplan.MyStudyIntervalController می‌آید (الگوی my-exams.js: بدون
// X-School-ID، schoolId در path).
document.addEventListener('alpine:init', () => {
    Alpine.data('myStudyPlanPage', () => ({
        schoolId: null,
        tab: 'grid',
        loading: false,
        error: '',
        notice: '',

        // هفته‌ی مدرسه‌ی انتخاب‌شده ('SAT' | 'MON'، W9): از navbar، با تغییر مدرسه به‌روز می‌شود
        week: 'SAT',
        weekStart: null, // Date محلی، نیمه‌شبِ روز شروع هفته‌ی انتخاب‌شده
        intervals: [],

        pickerOpen: false,
        pickerMonth: { y: 0, m: 1 },

        dialog: null,
        dialogOpener: null,
        dialogDone: false,
        dialogTestCount: 0,
        saving: false,

        hourStart: 6,
        hourEnd: 24,
        hourPx: 60,

        init() {
            const saved = parseInt(localStorage.getItem('selectedSchoolId') || '', 10);
            this.schoolId = Number.isInteger(saved) ? saved : null;
            this.week = Calendar.weekStart();
            this.weekStart = this.weekStartOf(new Date());
            this.syncPickerMonth();
            window.addEventListener('school-changed', (e) => {
                this.schoolId = e.detail.id;
                // هفته‌ی مدرسه‌ی تازه؛ همان روزِ نمایش‌داده‌شده به آغازِ هفته‌ی آن مدرسه می‌چسبد
                this.week = Calendar.weekStart();
                this.weekStart = this.weekStartOf(this.weekStart);
                this.syncPickerMonth();
                this.error = '';
                this.notice = '';
                this.load();
            });
            if (this.schoolId) {
                this.load();
            }
        },

        // ----------------------------------------------------------- تاریخ

        // toISOString() به UTC تبدیل می‌کند و نزدیک نیمه‌شب در timezoneهای
        // غیر UTC یک روز جابه‌جا می‌شود - همیشه از مقادیر محلی رشته می‌سازیم
        // (همان قرارداد study-plans.js).
        formatLocalDate(date) {
            const year = date.getFullYear();
            const month = String(date.getMonth() + 1).padStart(2, '0');
            const day = String(date.getDate()).padStart(2, '0');
            return `${year}-${month}-${day}`;
        },

        // Calendar.toDate یک Date در نیمه‌شبِ UTC برمی‌گرداند (calendar.js؛
        // همان قرارداد jalali.js)؛ برای اینکه بتوان با
        // متدهای محلی (getDate/setDate/...) رویش حساب کرد، باید اول به
        // نیمه‌شبِ محلیِ همان روز تبدیل شود - وگرنه در timezoneهای منفی
        // (غرب UTC) یک روز عقب می‌افتد.
        toLocalMidnight(utcDate) {
            return new Date(utcDate.getUTCFullYear(), utcDate.getUTCMonth(), utcDate.getUTCDate());
        },

        // آغازِ هفته‌ی مدرسه (شنبه یا دوشنبه) که date در آن است
        weekStartOf(date) {
            return Calendar.weekStartOf(date, this.week);
        },

        // سرستون‌های انتخابگر، به ترتیب هفته‌ی مدرسه
        get weekdayShort() {
            return Calendar.weekdayShortFor(this.week);
        },

        faDigits(value) {
            return Calendar.digits(value);
        },

        timeLabel(date) {
            return this.faDigits(date.getHours()) + ':' + this.faDigits(String(date.getMinutes()).padStart(2, '0'));
        },

        timeRangeLabel(start, end) {
            return this.timeLabel(start) + ' – ' + this.timeLabel(end);
        },

        formatDuration(hours) {
            const h = Math.floor(hours);
            const m = Math.round((hours - h) * 60);
            if (h === 0) return this.faDigits(m) + ' دقیقه';
            if (m === 0) return this.faDigits(h) + ' ساعت';
            return this.faDigits(h) + ' ساعت و ' + this.faDigits(m) + ' دقیقه';
        },

        // ------------------------------------------------------------ fetch

        intervalsBase() {
            return `/api/me/schools/${this.schoolId}/study-intervals`;
        },

        csrfToken() {
            const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
            return match ? decodeURIComponent(match[1]) : '';
        },

        async parseError(response) {
            try {
                const body = await response.json();
                return body.detail || body.title || 'خطایی رخ داد.';
            } catch (e) {
                return 'خطایی رخ داد. (' + response.status + ')';
            }
        },

        async load() {
            if (!this.schoolId) {
                return;
            }
            this.loading = true;
            this.error = '';
            try {
                const response = await fetch(`${this.intervalsBase()}?date=${this.formatLocalDate(this.weekStart)}`);
                if (!response.ok) {
                    this.error = await this.parseError(response);
                    this.intervals = [];
                    return;
                }
                this.intervals = await response.json();
            } catch (e) {
                this.error = 'ارتباط با سرور برقرار نشد.';
            } finally {
                this.loading = false;
            }
        },

        // --------------------------------------------------------- هفته‌ها

        get isCurrentWeek() {
            return this.formatLocalDate(this.weekStart) === this.formatLocalDate(this.weekStartOf(new Date()));
        },

        goPrevWeek() {
            const d = new Date(this.weekStart);
            d.setDate(d.getDate() - 7);
            this.weekStart = d;
            this.syncPickerMonth();
            this.load();
        },

        goNextWeek() {
            const d = new Date(this.weekStart);
            d.setDate(d.getDate() + 7);
            this.weekStart = d;
            this.syncPickerMonth();
            this.load();
        },

        goThisWeek() {
            this.weekStart = this.weekStartOf(new Date());
            this.syncPickerMonth();
            this.load();
        },

        syncPickerMonth() {
            const { y, m } = Calendar.fromDate(this.weekStart);
            this.pickerMonth = { y, m };
        },

        get weekRangeLabel() {
            const endDate = new Date(this.weekStart);
            endDate.setDate(endDate.getDate() + 6);
            return Calendar.formatRange(this.weekStart, endDate);
        },

        get weekDays() {
            const todayIso = this.formatLocalDate(new Date());
            const days = [];
            for (let i = 0; i < 7; i++) {
                const d = new Date(this.weekStart);
                d.setDate(d.getDate() + i);
                const iso = this.formatLocalDate(d);
                const civil = Calendar.fromDate(d);
                days.push({
                    iso,
                    name: Calendar.weekdayNamesFor(this.week)[i],
                    dateNum: this.faDigits(civil.d),
                    isToday: iso === todayIso,
                    blocks: this.blocksForDay(iso)
                });
            }
            return days;
        },

        get totalIntervals() {
            return this.intervals.length;
        },

        blocksForDay(iso) {
            return this.intervals
                .filter(iv => iv.start.slice(0, 10) === iso)
                .map(iv => this.toBlock(iv))
                .sort((a, b) => a.top - b.top);
        },

        toBlock(iv) {
            const start = new Date(iv.start);
            const end = new Date(iv.end);
            const startHour = start.getHours() + start.getMinutes() / 60;
            const durationHours = (end - start) / 3600000;
            const top = Math.max(0, Math.round((startHour - this.hourStart) * this.hourPx));
            const height = Math.max(16, Math.round(durationHours * this.hourPx - 2));
            return {
                id: iv.id,
                topicId: iv.topicId,
                topicName: iv.topicName,
                done: iv.done,
                testCount: iv.testCount,
                durationHours,
                top,
                height,
                showTime: durationHours > 1,
                timeLabel: this.timeRangeLabel(start, end)
            };
        },

        get hourMarks() {
            const marks = [];
            for (let h = this.hourStart; h <= this.hourEnd; h += 1) {
                marks.push(h);
            }
            return marks;
        },

        hourMarkTop(h) {
            return (h - this.hourStart) * this.hourPx;
        },

        hourMarkLabel(h) {
            return this.faDigits(h) + ':' + this.faDigits('00');
        },

        // ------------------------------------------------------- ماه‌نما

        togglePicker() {
            this.pickerOpen = !this.pickerOpen;
        },

        pickerPrevMonth() {
            let { y, m } = this.pickerMonth;
            m -= 1;
            if (m < 1) {
                m = 12;
                y -= 1;
            }
            this.pickerMonth = { y, m };
        },

        pickerNextMonth() {
            let { y, m } = this.pickerMonth;
            m += 1;
            if (m > 12) {
                m = 1;
                y += 1;
            }
            this.pickerMonth = { y, m };
        },

        get pickerMonthLabel() {
            return Calendar.monthNames[this.pickerMonth.m - 1] + ' ' + this.faDigits(this.pickerMonth.y);
        },

        get pickerCells() {
            const { y, m } = this.pickerMonth;
            const firstLocal = this.toLocalMidnight(Calendar.toDate(y, m, 1));
            const firstCol = Calendar.weekdayIndex(firstLocal, this.week);
            const daysCount = Calendar.daysInMonth(y, m);
            const weekStartIso = this.formatLocalDate(this.weekStart);
            const weekEndDate = new Date(this.weekStart);
            weekEndDate.setDate(weekEndDate.getDate() + 6);
            const weekEndIso = this.formatLocalDate(weekEndDate);
            const todayIso = this.formatLocalDate(new Date());

            const cells = [];
            for (let i = 0; i < firstCol; i += 1) {
                cells.push({ key: 'b' + i, blank: true });
            }
            for (let day = 1; day <= daysCount; day += 1) {
                const localDate = this.toLocalMidnight(Calendar.toDate(y, m, day));
                const iso = this.formatLocalDate(localDate);
                cells.push({
                    key: 'd' + day,
                    blank: false,
                    label: this.faDigits(day),
                    inWeek: iso >= weekStartIso && iso <= weekEndIso,
                    isToday: iso === todayIso,
                    date: localDate
                });
            }
            return cells;
        },

        pickDay(cell) {
            this.weekStart = this.weekStartOf(cell.date);
            this.pickerOpen = false;
            this.load();
        },

        // -------------------------------------------------------- گفتگو

        openLog(block) {
            this.dialogOpener = document.activeElement;
            this.dialog = block;
            this.dialogDone = block.done;
            this.dialogTestCount = block.testCount;
            this.notice = '';
            this.error = '';
            this.$nextTick(() => window.ModalFocus.focusFirst(
                this.$refs.studyDialog,
                this.$refs.dialogFirstControl
            ));
        },

        closeDialog() {
            if (!this.dialog) {
                return;
            }
            const opener = this.dialogOpener;
            this.dialog = null;
            this.dialogOpener = null;
            this.$nextTick(() => window.ModalFocus.restore(
                opener,
                document.getElementById('main-content')
            ));
        },

        async saveDialog() {
            if (!this.dialog) {
                return;
            }
            this.saving = true;
            this.error = '';
            try {
                const response = await fetch(`${this.intervalsBase()}/${this.dialog.id}`, {
                    method: 'PATCH',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-XSRF-TOKEN': this.csrfToken()
                    },
                    body: JSON.stringify({ done: this.dialogDone, testCount: this.dialogTestCount })
                });
                if (!response.ok) {
                    this.error = await this.parseError(response);
                    return;
                }
                this.notice = 'مطالعه ثبت شد.';
                this.closeDialog();
                await this.load();
            } catch (e) {
                this.error = 'ارتباط با سرور برقرار نشد.';
            } finally {
                this.saving = false;
            }
        },

        // ------------------------------------------------------------ آمار

        get doneIntervals() {
            return this.intervals.filter(iv => iv.done);
        },

        get totalHours() {
            return this.intervals.reduce((sum, iv) => sum + (new Date(iv.end) - new Date(iv.start)) / 3600000, 0);
        },

        get completionPct() {
            return this.intervals.length ? Math.round(this.doneIntervals.length / this.intervals.length * 100) : 0;
        },

        get totalTestCount() {
            return this.intervals.reduce((sum, iv) => sum + (iv.testCount || 0), 0);
        },

        get kpis() {
            return [
                { label: 'مجموع زمان برنامه‌ریزی‌شده', value: this.formatDuration(this.totalHours) },
                { label: 'درصد جلسه‌های انجام‌شده', value: this.faDigits(this.completionPct) + '٪' },
                { label: 'جلسه‌های تکمیل‌شده', value: this.faDigits(this.doneIntervals.length) + ' از ' + this.faDigits(this.intervals.length) },
                { label: 'تعداد تست‌های ثبت‌شده', value: this.faDigits(this.totalTestCount) }
            ];
        },

        get dayBars() {
            const days = this.weekDays;
            const totals = days.map(day => day.blocks.reduce((sum, b) => sum + b.durationHours, 0));
            const doneTotals = days.map(day => day.blocks.filter(b => b.done).reduce((sum, b) => sum + b.durationHours, 0));
            const maxHours = Math.max(1, ...totals);
            return days.map((day, i) => ({
                name: day.name,
                valueLabel: this.faDigits(Math.round(totals[i] * 10) / 10),
                trackHeight: Math.max(2, Math.round(totals[i] / maxHours * 130)),
                fillPct: totals[i] > 0 ? Math.round(doneTotals[i] / totals[i] * 100) : 0
            }));
        },

        get topicBars() {
            const map = new Map();
            for (const iv of this.intervals) {
                const hours = (new Date(iv.end) - new Date(iv.start)) / 3600000;
                const entry = map.get(iv.topicId) || { topicName: iv.topicName, hours: 0, doneCount: 0, totalCount: 0 };
                entry.hours += hours;
                entry.totalCount += 1;
                if (iv.done) {
                    entry.doneCount += 1;
                }
                map.set(iv.topicId, entry);
            }
            const list = Array.from(map.values()).sort((a, b) => b.hours - a.hours);
            const maxHours = Math.max(0.1, ...list.map(e => e.hours));
            return list.map(e => ({
                topicName: e.topicName,
                valueLabel: this.faDigits(e.doneCount) + ' از ' + this.faDigits(e.totalCount) + ' جلسه',
                fillPct: Math.round(e.hours / maxHours * 100)
            }));
        }
    }));
});
