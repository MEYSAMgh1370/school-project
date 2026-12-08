document.addEventListener('alpine:init', () => {
    const MAX_TEXT = 10000;
    const MAX_TITLE = 160;
    const PAGE_SIZE = 25;
    const messages = {
        entitled: 'بخش آموزش برای این مدرسه فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای دسترسی به تکالیف این مدرسه، با مدیر مدرسه تماس بگیرید.'
    };

    function emptyDraft() {
        return { classId: '', title: '', instructions: '', date: '', time: '' };
    }

    function pageState(scope) {
        return {
            schoolId: null,
            generation: 0,
            onSchoolChanged: null,
            items: [],
            query: '',
            page: 1,
            error: '',
            notice: '',
            loading: false,
            loaded: false,
            blocked: false,
            retry: false,
            busy: false,

            init() {
                this.schoolId = Number(localStorage.getItem('selectedSchoolId')) || null;
                this.onSchoolChanged = (event) => {
                    this.schoolId = Number(event.detail.id) || null;
                    this.load();
                };
                window.addEventListener('school-changed', this.onSchoolChanged);
                this.load();
            },

            destroy() {
                this.generation++;
                window.removeEventListener('school-changed', this.onSchoolChanged);
            },

            request(method, suffix = '', body) {
                return SchoolApi.request(this.schoolId, method,
                    `/api/${scope}/schools/${this.schoolId}/homework${suffix}`, body, messages);
            },

            async load() {
                const generation = ++this.generation;
                this.items = [];
                this.query = '';
                this.page = 1;
                this.error = '';
                this.notice = '';
                this.loaded = false;
                this.blocked = false;
                this.retry = false;
                this.busy = false;
                this.loading = Boolean(this.schoolId);
                this.resetDetail();
                if (!this.schoolId) return;

                try {
                    const data = await this.fetchList();
                    if (generation !== this.generation) return;
                    this.applyList(data);
                    this.loaded = true;
                } catch (error) {
                    if (generation !== this.generation) return;
                    this.showError(error);
                    this.retry = !this.blocked;
                } finally {
                    if (generation === this.generation) this.loading = false;
                }
            },

            showError(error) {
                this.error = SchoolApi.messageOf(error);
                this.blocked = Boolean(error.blocking);
                if (error.status === 403 && !this.blocked) {
                    this.error += ' مدرسه و نقش خود را بررسی کنید یا با مدیر مدرسه تماس بگیرید.';
                }
            },

            async mutate(method, suffix, body, onSuccess, onFailure) {
                if (this.busy) return;
                const generation = this.generation;
                this.error = '';
                this.notice = '';
                this.busy = true;
                try {
                    const data = await this.request(method, suffix, body);
                    if (generation === this.generation) onSuccess(data);
                } catch (error) {
                    if (generation === this.generation) {
                        this.showError(error);
                        await onFailure?.(error);
                    }
                } finally {
                    if (generation === this.generation) this.busy = false;
                }
            },

            dateLabel(instant) {
                const date = new Date(instant);
                const hour = String(date.getHours()).padStart(2, '0');
                const minute = String(date.getMinutes()).padStart(2, '0');
                return DateInput.formatLong(DateInput.isoOf(date)) + '، ' + Calendar.digits(hour + ':' + minute);
            },

            get filtered() {
                return this.items.filter((item) => {
                    const assignment = item.assignment || item;
                    return ListSearch.matches(this.query, [assignment.title, assignment.className]);
                });
            },

            get pageCount() {
                return Math.ceil(this.filtered.length / PAGE_SIZE);
            },

            get visibleItems() {
                const start = (this.page - 1) * PAGE_SIZE;
                return this.filtered.slice(start, start + PAGE_SIZE);
            },

            focus(ref) {
                this.$nextTick(() => {
                    requestAnimationFrame(() => requestAnimationFrame(() => this.$refs[ref]?.focus()));
                });
            },

            invalid(fields) {
                this.error = 'پیام‌های کنار فیلدها را بررسی کنید و دوباره تلاش کنید.';
                this.focus(fields);
            }
        };
    }

    Alpine.data('homeworkPage', () => Object.assign(pageState('admin'), {
        classes: [],
        draft: emptyDraft(),
        draftErrors: {},
        creating: false,
        revisionFrom: null,
        approvalRequired: false,
        approvalHistory: [],
        approvalRequest: 0,
        loadingApproval: false,
        approvalFailed: false,
        selected: null,
        submissions: [],
        loadingSubmissions: false,
        submissionsRequest: 0,
        submissionsFailed: false,
        review: null,
        feedback: '',
        feedbackDrafts: {},
        feedbackError: '',

        resetDetail() {
            this.feedbackDrafts = {};
            this.classes = [];
            this.draft = emptyDraft();
            this.draftErrors = {};
            this.creating = false;
            this.revisionFrom = null;
            this.approvalRequired = false;
            this.resetApprovalHistory();
            this.selected = null;
            this.submissionsRequest++;
            this.submissions = [];
            this.loadingSubmissions = false;
            this.submissionsFailed = false;
            this.review = null;
            this.feedback = '';
            this.feedbackError = '';
        },

        fetchList() {
            return Promise.all([
                this.request('GET'), this.request('GET', '/classes'), this.request('GET', '/publication-policy')
            ]);
        },

        applyList([items, classes, policy]) {
            this.items = items;
            this.classes = classes;
            this.approvalRequired = policy.required;
        },

        startDraft() {
            this.error = '';
            this.notice = '';
            this.creating = true;
            this.focus('draftClass');
        },

        leaveDraft() {
            this.error = '';
            this.creating = false;
            this.focus('newDraft');
        },

        startRevision() {
            const assignment = this.selected;
            this.revisionFrom = assignment.reviewId;
            const due = new Date(assignment.dueAt);
            const time = [due.getHours(), due.getMinutes()].map(value => String(value).padStart(2, '0')).join(':');
            this.draft = {
                classId: String(assignment.classId), title: assignment.title, instructions: assignment.instructions,
                date: DateInput.format(DateInput.isoOf(due)), time: Calendar.digits(time)
            };
            this.draftErrors = {};
            this.error = '';
            this.notice = '';
            this.focus('draftTitle');
        },

        leaveRevision() {
            this.revisionFrom = null;
            this.draft = emptyDraft();
            this.draftErrors = {};
            this.error = '';
            this.focus('teacherDetail');
        },

        dateExample() {
            return DateInput.format(DateInput.today());
        },

        zoneLabel() {
            return Intl.DateTimeFormat().resolvedOptions().timeZone;
        },

        draftDueAt(errors) {
            const day = DateInput.parse(this.draft.date);
            const time = /^(\d{1,2}):([0-5]\d)$/.exec(DateInput.toAscii(this.draft.time).trim());
            if (!day) errors.date = 'تاریخ را مانند ' + this.dateExample() + ' وارد کنید.';
            if (!time || Number(time[1]) > 23) errors.time = 'ساعت را به شکل ' + Calendar.digits('14:30') + ' وارد کنید.';
            if (errors.date || errors.time) return null;

            const hours = Number(time[1]);
            const minutes = Number(time[2]);
            const original = this.revisionFrom ? this.selected.dueAt : null;
            const originalDue = original ? new Date(original) : null;
            // Preserving the instant keeps the original offset in a repeated local hour and retains sub-minute precision.
            const sameDeadline = originalDue && DateInput.isoOf(originalDue) === day
                && originalDue.getHours() === hours && originalDue.getMinutes() === minutes;
            const due = sameDeadline ? originalDue : new Date(day + 'T' + String(hours).padStart(2, '0') + ':' + time[2]);
            if (due.getHours() !== hours || due.getMinutes() !== minutes) {
                errors.time = 'این ساعت در تاریخ انتخاب‌شده و در منطقهٔ زمانی دستگاه شما معتبر نیست. ساعت دیگری انتخاب کنید.';
            } else if (due.getTime() <= Date.now()) {
                errors.date = 'مهلت ارسال باید در آینده باشد.';
            }
            if (errors.date || errors.time) return null;
            return sameDeadline ? original : due.toISOString();
        },

        async create() {
            if (this.revisionFrom && this.revisionFrom !== this.selected.reviewId) return;
            const errors = {};
            const title = this.draft.title.trim();
            const instructions = this.draft.instructions.trim();
            if (!this.revisionFrom && !this.classes.some((item) => String(item.id) === this.draft.classId)) {
                errors.classId = 'یک کلاس انتخاب کنید.';
            }
            if (!title || title.length > MAX_TITLE) errors.title = 'عنوانی با حداکثر ' + Calendar.digits(MAX_TITLE) + ' نویسه وارد کنید.';
            if (!instructions || instructions.length > MAX_TEXT) errors.instructions = this.textError('شرح تکلیف');
            const dueAt = this.draftDueAt(errors);
            this.draftErrors = errors;
            if (Object.keys(errors).length) {
                this.invalid({
                    classId: 'draftClass', title: 'draftTitle', instructions: 'draftInstructions',
                    date: 'draftDate', time: 'draftTime'
                }[Object.keys(errors)[0]]);
                return;
            }

            if (this.revisionFrom) {
                await this.sendForApproval({ previousReviewId: this.revisionFrom, title, instructions, dueAt });
                return;
            }
            await this.mutate('POST', '', { classId: Number(this.draft.classId), title, instructions, dueAt }, (assignment) => {
                this.items = [assignment, ...this.items];
                this.draft = emptyDraft();
                this.leaveDraft();
                this.openAssignment(assignment);
                this.notice = 'پیش‌نویس تکلیف ایجاد شد.';
            });
        },

        openAssignment(assignment) {
            this.selected = assignment;
            this.creating = false;
            this.review = null;
            this.error = '';
            this.notice = '';
            this.focus('teacherDetail');
            if (assignment.publishedAt) this.loadSubmissions();
            if (assignment.reviewId) this.loadApprovalHistory(true);
        },

        closeAssignment() {
            if (this.revisionFrom) this.leaveRevision();
            this.selected = null;
            this.resetApprovalHistory();
            this.submissionsRequest++;
            this.review = null;
            this.submissions = [];
            this.loadingSubmissions = false;
            this.submissionsFailed = false;
            this.error = '';
            this.notice = '';
            this.focus('teacherList');
        },

        async publish() {
            await this.mutate('PUT', `/${this.selected.id}/publication`, undefined, (assignment) => {
                this.updateAssignment(assignment);
                this.notice = 'تکلیف برای دانش‌آموزان منتشر شد.';
                this.loadSubmissions();
            }, error => this.refreshAfterConflict(error));
        },

        async sendForApproval(body = {}) {
            await this.mutate('PUT', `/${this.selected.id}/review`, body, (assignment) => {
                this.updateAssignment(assignment);
                if (this.revisionFrom) this.leaveRevision();
                this.notice = 'تکلیف برای بررسی ارسال شد.';
                this.loadApprovalHistory();
            }, error => this.refreshAfterConflict(error));
        },

        async refreshAfterConflict(error) {
            if (error.status !== 409) return;
            const generation = this.generation;
            const assignmentId = this.selected.id;
            try {
                const [policy, assignments] = await Promise.all([
                    this.request('GET', '/publication-policy'), this.request('GET')
                ]);
                if (generation !== this.generation) return;
                this.approvalRequired = policy.required;
                const assignment = assignments.find(item => item.id === assignmentId);
                if (!assignment) return;
                this.updateAssignment(assignment);
                if (assignment.reviewId) this.loadApprovalHistory();
                if (assignment.publishedAt) this.loadSubmissions({ preserveError: true });
            } catch (refreshError) {
                if (generation === this.generation && refreshError.blocking) this.showError(refreshError);
            }
        },

        updateAssignment(assignment) {
            this.items = this.items.map(item => item.id === assignment.id ? assignment : item);
            this.selected = assignment;
        },

        approvalLabel(status) {
            return {
                PENDING: 'در انتظار بررسی', CHANGES_REQUESTED: 'نیاز به اصلاح',
                REJECTED: 'رد شد', APPROVED: 'تأیید و منتشر شد'
            }[status] || 'پیش‌نویس';
        },

        assignmentStatus(assignment) {
            return assignment.reviewStatus ? this.approvalLabel(assignment.reviewStatus)
                : assignment.publishedAt ? 'منتشرشده' : 'پیش‌نویس';
        },

        resetApprovalHistory() {
            this.approvalRequest++;
            this.approvalHistory = [];
            this.loadingApproval = false;
            this.approvalFailed = false;
        },

        async loadApprovalHistory(refreshAssignment = false) {
            const generation = this.generation;
            const request = ++this.approvalRequest;
            const assignmentId = this.selected.id;
            const current = () => generation === this.generation && request === this.approvalRequest;
            this.loadingApproval = true;
            this.approvalFailed = false;
            try {
                const [history, assignments] = await Promise.all([
                    this.request('GET', `/${assignmentId}/reviews`), refreshAssignment ? this.request('GET') : null
                ]);
                if (!current()) return;
                this.approvalHistory = history.filter(round => round.decidedAt);
                const assignment = assignments?.find(item => item.id === assignmentId);
                if (assignment) {
                    const newlyPublished = !this.selected.publishedAt && assignment.publishedAt;
                    this.updateAssignment(assignment);
                    if (newlyPublished) this.loadSubmissions();
                }
            } catch (error) {
                if (current()) {
                    this.showError(error);
                    this.approvalFailed = !this.blocked;
                }
            } finally {
                if (current()) this.loadingApproval = false;
            }
        },

        async loadSubmissions({ preserveError = false } = {}) {
            const generation = this.generation;
            const request = ++this.submissionsRequest;
            const assignmentId = this.selected.id;
            this.loadingSubmissions = true;
            this.submissionsFailed = false;
            this.submissions = [];
            if (!preserveError) this.error = '';
            const current = () => generation === this.generation && request === this.submissionsRequest;
            try {
                const data = await this.request('GET', `/${assignmentId}/submissions`);
                if (current()) this.submissions = data;
            } catch (error) {
                if (current()) {
                    this.showError(error);
                    this.submissionsFailed = !this.blocked;
                }
            } finally {
                if (current()) this.loadingSubmissions = false;
            }
        },

        textError(label) {
            return label + ' را وارد کنید. حداکثر ' + Calendar.digits(MAX_TEXT) + ' نویسه مجاز است.';
        },

        openReview(submission) {
            this.review = submission;
            this.feedback = submission.returnedAt ? submission.feedback : (this.feedbackDrafts[submission.id] || '');
            this.feedbackError = '';
            this.error = '';
            this.notice = '';
            this.focus('reviewHeading');
        },

        closeReview() {
            if (!this.review.returnedAt) this.feedbackDrafts[this.review.id] = this.feedback;
            this.review = null;
            this.feedback = '';
            this.feedbackError = '';
            this.error = '';
            this.focus('submissionsHeading');
            this.loadSubmissions();
        },

        async returnFeedback() {
            const feedback = this.feedback.trim();
            this.feedbackError = !feedback || feedback.length > MAX_TEXT ? this.textError('بازخورد') : '';
            if (this.feedbackError) {
                this.invalid('feedback');
                return;
            }

            const path = `/${this.selected.id}/submissions/${this.review.id}/feedback`;
            const expectedRevision = this.review.revision;
            await this.mutate('PUT', path, { expectedRevision, feedback }, (submission) => {
                this.submissions = this.submissions.map((item) => item.id === submission.id ? submission : item);
                delete this.feedbackDrafts[submission.id];
                this.review = submission;
                this.notice = 'بازخورد برای دانش‌آموز ارسال شد.';
                this.focus('reviewHeading');
            });
        }
    }));

    Alpine.data('myHomeworkPage', () => Object.assign(pageState('me'), {
        selected: null,
        answer: '',
        answerError: '',
        now: Date.now(),
        ticker: null,

        init() {
            pageState('me').init.call(this);
            this.ticker = window.setInterval(() => { this.now = Date.now(); }, 10000);
        },

        destroy() {
            pageState('me').destroy.call(this);
            window.clearInterval(this.ticker);
        },

        resetDetail() {
            this.selected = null;
            this.answer = '';
            this.answerError = '';
        },

        fetchList() {
            return this.request('GET');
        },

        applyList(items) {
            this.items = items;
        },

        openAssignment(item) {
            this.selected = item;
            this.answer = item.submission?.answer || '';
            this.answerError = '';
            this.now = Date.now();
            this.error = '';
            this.notice = '';
            this.focus('studentDetail');
        },

        closeAssignment() {
            this.resetDetail();
            this.error = '';
            this.notice = '';
            this.focus('studentList');
        },

        status(item) {
            if (item.submission?.returnedAt) return 'بازخورد دریافت شد';
            if (item.submission) return 'پاسخ ارسال شد';
            return this.deadlinePassed(item) ? 'مهلت پایان یافته' : 'در انتظار پاسخ';
        },

        deadlinePassed(item) {
            return new Date(item.assignment.dueAt).getTime() <= this.now;
        },

        canEdit(item) {
            return !item.submission?.returnedAt && !this.deadlinePassed(item);
        },

        async submitAnswer() {
            const answer = this.answer.trim();
            this.answerError = !answer || answer.length > MAX_TEXT
                ? 'پاسخ را وارد کنید. حداکثر ' + Calendar.digits(MAX_TEXT) + ' نویسه مجاز است.' : '';
            if (this.answerError) {
                this.invalid('answer');
                return;
            }

            const assignment = this.selected.assignment;
            await this.mutate('PUT', `/${assignment.id}/submission`, { answer }, (submission) => {
                const saved = { assignment, submission };
                this.items = this.items.map((item) => item.assignment.id === assignment.id ? saved : item);
                this.selected = saved;
                this.answer = submission.answer;
                this.notice = 'پاسخ شما ثبت شد.';
            });
        }
    }));
});
