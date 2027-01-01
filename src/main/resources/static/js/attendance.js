// «حضور و غیاب» (/attendance، openspec/changes/attendance.md): معلم/مدیر کلاس و روز را انتخاب می‌کند، برای هر
// دانش‌آموز حاضر/غایب/تأخیر (و «موجه» برای غایب) و یادداشتِ اختیاری می‌گذارد و با یک دکمه ثبت می‌کند. روزِ
// پیش‌فرض امروز است (ورودی جلالی، روی سیم ISO - date-input.js). دانش‌آموزِ بدونِ علامت حاضر است؛ فقط
// غایب‌ها و دیرآمدگان به سرور می‌روند (PUT .../classes/{classId}/days/{day}، «جایگزینیِ idempotent»).
// API: GET .../classes?day=، GET|PUT .../classes/{classId}/days/{day} زیر /api/admin/schools/{id}/attendance.
document.addEventListener('alpine:init', () => {
    const MESSAGES = {
        entitled: 'بخش حضور و غیاب برای این مدرسه فعال نیست. برای فعال‌سازی با پشتیبانی تماس بگیرید.',
        denied: 'با نقش فعلی نمی‌توانید حضور و غیاب ثبت کنید.'
    };
    const BASE = (schoolId) => `/api/admin/schools/${schoolId}/attendance`;
    const NOTE_MAX = 255;

    Alpine.data('attendancePage', () => ({
        schoolId: null,
        loading: false,
        // false = هنوز فهرستِ کلاس‌ها نرسیده؛ شکستِ شبکه «کلاسی نیست» نشان نمی‌دهد
        loaded: false,
        blocked: false,
        error: '',
        notice: '',
        saving: false,

        // روز: ISO (state و سیم) و متنِ جلالیِ ورودی
        day: '',
        dayText: '',
        dayError: '',

        classes: [],
        classId: '',

        // فهرستِ دانش‌آموزانِ کلاسِ انتخاب‌شده در آن روز
        roll: null,
        loadedFor: null,
        rollLoading: false,
        rows: [],
        query: '',
        noteErrors: {},
        statuses: [
            { code: 'PRESENT', label: 'حاضر' },
            { code: 'ABSENT', label: 'غایب' },
            { code: 'LATE', label: 'تأخیر' }
        ],

        // فقط پاسخِ آخرین درخواستِ هر نوع اثر می‌گذارد؛ عوض‌کردنِ مدرسه همه را بالا می‌برد
        classesSeq: 0,
        rollSeq: 0,
        mutateSeq: 0,

        initialClass: null,
        init() {
            const query = new URLSearchParams(window.location.search);
            this.schoolId = this.$store.nav.selectedSchoolId;
            this.initialClass = query.get('class');
            if (this.initialClass !== null && query.has('school') && Number(query.get('school')) !== this.schoolId) {
                this.initialClass = '';
            }
            this.setDay(this.schoolToday());
            window.addEventListener('beforeunload', (event) => {
                if (this.saving || this.hasRollChanges()) {
                    event.preventDefault();
                    event.returnValue = '';
                }
            });
            window.addEventListener('school-changed', (e) => {
                this.initialClass = null;
                this.schoolId = e.detail.id;
                this.reset();
                this.loadClasses(false);
            });
            if (this.schoolId) {
                this.loadClasses(false);
            }
        },

        reset() {
            this.classesSeq++;
            this.rollSeq++;
            this.mutateSeq++;
            this.saving = false;
            this.loading = false;
            this.loaded = false;
            this.blocked = false;
            this.error = '';
            this.notice = '';
            this.classes = [];
            this.classId = '';
            this.clearRoll();
            this.setDay(this.schoolToday());
        },

        clearRoll() {
            this.roll = null;
            this.loadedFor = null;
            this.rows = [];
            this.query = '';
            this.noteErrors = {};
            this.rollLoading = false;
        },

        // ---------------------------------------------------------------- روز

        schoolToday(now) {
            return DateInput.schoolToday(this.$root, this.schoolId, now);
        },

        setDay(iso) {
            this.day = iso;
            this.dayText = DateInput.format(iso);
            this.dayError = '';
        },

        exampleDate() {
            return DateInput.format(this.schoolToday());
        },

        dayTitle() {
            return DateInput.weekdayName(this.day) + ' ' + DateInput.formatLong(this.day);
        },

        changeSelection(change) {
            if (this.saving) return;
            if (this.hasRollChanges()) {
                this.$dispatch('discard-request', { proceed: change, opener: document.activeElement });
                return;
            }
            change();
        },

        onDayInput() {
            const iso = DateInput.parse(this.dayText);
            if (iso === null) {
                this.dayError = 'تاریخ را به شکل سال/ماه/روز بنویسید، مثل ' + this.exampleDate() + '.';
                return false;
            }
            // Keep the displayed day tied to the roster until a discard is confirmed.
            this.setDay(this.day);
            if (iso === this.day) return true;
            this.changeDay(iso);
            return false;
        },

        changeDay(iso) {
            this.changeSelection(() => {
                this.setDay(iso);
                this.notice = '';
                this.loadClasses(true);
            });
        },

        goToday() {
            const today = this.schoolToday();
            if (today === this.day) this.setDay(today);
            else this.changeDay(today);
        },

        futureDay() {
            return this.day > this.schoolToday();
        },

        // ---------------------------------------------------------------- خواندن

        async loadClasses(keepSelection) {
            if (!this.schoolId) {
                return;
            }
            // Invalidate both the displayed roll and any late GET for the previous day.
            ++this.rollSeq;
            this.clearRoll();
            this.loaded = false;
            const seq = ++this.classesSeq;
            const day = this.day;
            this.loading = true;
            this.error = '';
            try {
                const classes = await SchoolApi.request(this.schoolId, 'GET',
                    `${BASE(this.schoolId)}/classes?day=${day}`, undefined, MESSAGES);
                if (seq !== this.classesSeq) {
                    return;
                }
                this.classes = classes;
                this.loaded = true;
                // An explicit or retained class must never silently resolve to another roster.
                const preferred = this.initialClass ?? (keepSelection ? this.classId : null);
                this.initialClass = null;
                if (preferred === null) {
                    this.classId = classes.length ? String(classes[0].classId) : '';
                } else {
                    this.classId = classes.some(c => String(c.classId) === preferred) ? preferred : '';
                }
                if (this.classId) this.loadRoll();
            } catch (e) {
                if (seq === this.classesSeq) {
                    this.loaded = false;
                    this.blocked = !!e.blocking;
                    this.error = SchoolApi.messageOf(e);
                }
            } finally {
                if (seq === this.classesSeq) {
                    this.loading = false;
                }
            }
        },

        async loadRoll() {
            const seq = ++this.rollSeq;
            this.clearRoll();
            if (!this.classId) {
                return;
            }
            this.rollLoading = true;
            try {
                const roll = await SchoolApi.request(this.schoolId, 'GET',
                    `${BASE(this.schoolId)}/classes/${this.classId}/days/${this.day}`, undefined, MESSAGES);
                if (seq === this.rollSeq) {
                    this.applyRoll(roll);
                }
            } catch (e) {
                if (seq === this.rollSeq) {
                    this.blocked = !!e.blocking;
                    this.error = SchoolApi.messageOf(e);
                }
            } finally {
                if (seq === this.rollSeq) {
                    this.rollLoading = false;
                }
            }
        },

        // پاسخِ سرور (خواندن یا ذخیره) → ردیف‌های قابل‌ویرایش؛ status تهی یعنی حاضر
        applyRoll(roll, edits = new Map()) {
            this.roll = roll;
            this.loadedFor = { schoolId: this.schoolId, classId: this.classId, day: this.day };
            // جست‌وجو فقط برای فهرستِ همین کلاس-روز است؛ با فهرستِ تازه پاک می‌شود
            if (!edits.size) this.query = '';
            this.noteErrors = {};
            this.rows = roll.students.map((s) => ({
                studentId: s.studentId,
                studentName: s.studentName,
                status: s.status || 'PRESENT',
                excused: s.status === 'ABSENT' && s.excused === true,
                note: s.note || '',
                ...edits.get(s.studentId)
            }));
        },

        editsSince(submitted) {
            const edits = new Map();
            for (const { studentId, status, excused, note } of this.rows) {
                const before = submitted.get(studentId);
                if (before && (status !== before.status || excused !== before.excused || note !== before.note)) {
                    edits.set(studentId, { status, excused, note });
                }
            }
            return edits;
        },

        onClassChange(select) {
            const next = select.value;
            select.value = this.classId;
            if (next === this.classId || this.loading || !this.loaded) return;
            this.changeSelection(() => {
                this.classId = next;
                const url = new URL(window.location.href);
                if (url.searchParams.has('class')) {
                    url.searchParams.set('class', next);
                    window.history.replaceState(window.history.state, '', url);
                }
                this.notice = '';
                this.error = '';
                this.loadRoll();
            });
        },

        classLabel(item) {
            return item.name + (item.section ? ' ' + item.section : '') + (item.taken ? ' (ثبت‌شده)' : '');
        },

        // ---------------------------------------------------------------- ردیف‌ها

        hasRollChanges() {
            // applyRoll preserves server order. Search only filters the displayed rows.
            if (!this.roll) return false;
            return this.rows.some((row, index) => {
                const original = this.roll.students[index];
                return row.status !== (original.status || 'PRESENT') ||
                    row.excused !== (original.status === 'ABSENT' && original.excused === true) ||
                    row.note !== (original.note || '');
            });
        },

        setStatus(row, code) {
            row.status = code;
            if (code !== 'ABSENT') {
                row.excused = false;
            }
            if (code === 'PRESENT') {
                row.note = '';
                delete this.noteErrors[row.studentId];
            }
        },

        // ردیف‌ها با شماره‌ی اصلی‌شان (شماره با فیلتر عوض نمی‌شود)؛ جست‌وجو فقط روی نمایش اثر دارد، نه روی چیزی که ذخیره می‌شود
        visibleRows() {
            return this.rows
                .map((row, index) => ({ row, index }))
                .filter((item) => ListSearch.matches(this.query, [item.row.studentName]));
        },

        // بدونِ هیچ غایب/تأخیری یک ضربه کافی است: «همه حاضرند»
        saveLabel() {
            return this.rows.some((r) => r.status !== 'PRESENT') ? 'ثبت حضور و غیاب' : 'ثبت حضور همه';
        },

        countOf(code) {
            return this.rows.filter((r) => r.status === code).length;
        },

        excusedCount() {
            return this.rows.filter((r) => r.status === 'ABSENT' && r.excused).length;
        },

        rollRecordable() {
            return this.roll !== null && this.roll.recordable;
        },

        canSave() {
            const key = this.loadedFor;
            return !this.saving && !this.loading && !this.rollLoading && !this.dayError &&
                this.rollRecordable() && this.rows.length > 0 && key?.schoolId === this.schoolId &&
                key.classId === this.classId && key.day === this.day;
        },

        // ---------------------------------------------------------------- ذخیره

        validate() {
            const errors = {};
            this.rows.forEach((row) => {
                if (row.status !== 'PRESENT' && row.note.trim().length > NOTE_MAX) {
                    errors[row.studentId] = 'یادداشت نباید بیشتر از ' + Calendar.digits(NOTE_MAX) + ' نویسه باشد.';
                }
            });
            this.noteErrors = errors;
            return Object.keys(errors).length === 0;
        },

        async save() {
            if (this.saving) {
                return;
            }
            this.notice = '';
            // روزِ تایپ‌شده‌ی هنوز اعمال‌نشده، مبنای ذخیره نیست: اول باید معتبر شود
            if (!this.onDayInput()) return;
            if (!this.canSave()) {
                this.error = this.classId
                    ? 'برای این روز نمی‌توان حضور و غیاب ثبت کرد.'
                    : 'اول یک کلاس را انتخاب کنید.';
                return;
            }
            if (!this.validate()) {
                this.error = 'یادداشت‌های مشخص‌شده را اصلاح کنید و دوباره «ثبت حضور و غیاب» را بزنید.';
                return;
            }
            const classId = this.classId;
            const day = this.day;
            // Snapshot all rows, including PRESENT (omitted from the request).
            const rollSeq = this.rollSeq;
            const submitted = new Map(this.rows.map(row => [row.studentId, { ...row }]));
            const marks = this.rows
                .filter((row) => row.status !== 'PRESENT')
                .map((row) => ({
                    studentId: row.studentId,
                    status: row.status,
                    excused: row.status === 'ABSENT' && row.excused,
                    note: row.note.trim() === '' ? null : row.note.trim()
                }));

            const schoolId = this.schoolId;
            const seq = ++this.mutateSeq;
            this.saving = true;
            this.error = '';
            try {
                const roll = await SchoolApi.request(schoolId, 'PUT',
                    `${BASE(schoolId)}/classes/${classId}/days/${day}`, { marks }, MESSAGES);
                if (schoolId !== this.schoolId || seq !== this.mutateSeq) {
                    return;
                }
                if (rollSeq !== this.rollSeq || classId !== this.classId || day !== this.day) return;
                // Keep the response as the saved baseline, then reapply only newer local edits.
                this.applyRoll(roll, this.editsSince(submitted));
                const item = this.classes.find((c) => String(c.classId) === String(classId));
                if (item) {
                    item.taken = true;
                }
                if (this.hasRollChanges()) {
                    this.notice = 'ثبت قبلی انجام شد. برای ذخیرهٔ تغییرات جدید دوباره ثبت کنید.';
                    return;
                }
                this.notice = 'حضور و غیاب ثبت شد: '
                    + Calendar.digits(marks.filter((m) => m.status === 'ABSENT').length) + ' غایب، '
                    + Calendar.digits(marks.filter((m) => m.status === 'LATE').length) + ' تأخیر.';
            } catch (e) {
                if (seq === this.mutateSeq && schoolId === this.schoolId && rollSeq === this.rollSeq && day === this.day) {
                    // blocking (ماژول/مجوز) بدنه را می‌بندد؛ بقیه (مثلاً ویرایشِ روزِ گذشته) پیامِ خودِ سرور را
                    // در همین ناحیه می‌گذارند و صفحه باز می‌ماند
                    this.blocked = !!e.blocking;
                    this.error = SchoolApi.messageOf(e);
                }
            } finally {
                if (seq === this.mutateSeq) {
                    this.saving = false;
                }
            }
        }
    }));
});
