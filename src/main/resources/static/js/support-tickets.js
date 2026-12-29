document.addEventListener('alpine:init', () => {
    const messages = {
        entitled: 'بخش ارتباطات این مدرسه فعال نیست. با مدیر مدرسه تماس بگیرید.',
        denied: 'برای مدیریت درخواست‌های پشتیبانی از مدیر مدرسه دسترسی بگیرید.'
    };

    const empty = () => ({
        blocked: false, error: '', notice: '', loaded: false, loading: false, listFailed: false,
        tickets: [], statusFilter: '', query: '', page: 0, hasNext: false,
        composing: false, subject: '', body: '', replyBody: '', fields: {}, busy: false,
        selected: null, detailLoading: false, detailFailed: false, messages: [], messagePage: 0, hasOlder: false
    });

    Alpine.data('supportTickets', staff => ({
        schoolId: null,
        generation: 0,
        listRequest: 0,
        threadRequest: 0,
        requestedPage: 0,
        ...empty(),

        init() {
            this.changeSchool(localStorage.getItem('selectedSchoolId'));
        },

        destroy() {
            this.generation++;
        },

        restoreSchool(event) {
            if (event.persisted) this.changeSchool(localStorage.getItem('selectedSchoolId'));
        },

        changeSchool(id) {
            const schoolId = Number(id) || null;
            if (schoolId === this.schoolId) return;
            this.generation++;
            this.cancelClose();
            Object.assign(this, empty(), { schoolId });
            if (schoolId) return this.loadList();
        },

        request(method, suffix = '', body) {
            const schoolId = this.schoolId;
            const scope = staff ? 'admin' : 'me';
            return SchoolApi.request(schoolId, method,
                `/api/${scope}/schools/${schoolId}/support-tickets${suffix}`, body, messages);
        },

        failure(error) {
            const detail = SchoolApi.messageOf(error);
            const denied = error.blocking || error.status === 401
                || (error.status === 403 && !error.csrfRejected)
                || error.type?.endsWith('/school-not-found');
            if (denied) {
                this.generation++;
                this.cancelClose();
                Object.assign(this, empty(), { blocked: true });
            }
            this.error = denied
                ? detail + (error.blocking ? '' : ' مدرسه و عضویت خود را بررسی کنید یا با مدیر مدرسه تماس بگیرید.')
                : detail;
            return denied;
        },

        async loadList(page = 0) {
            if (!this.schoolId || this.blocked) return;
            const generation = this.generation;
            const request = ++this.listRequest;
            this.requestedPage = page;
            this.loading = true;
            this.listFailed = false;
            this.error = '';
            this.tickets = [];
            this.hasNext = false;
            const params = new URLSearchParams({ page });
            if (this.statusFilter) params.set('status', this.statusFilter);
            try {
                const data = await this.request('GET', '?' + params);
                if (generation !== this.generation || request !== this.listRequest) return;
                this.tickets = data.items;
                this.page = data.page;
                this.hasNext = data.hasNext;
                this.loaded = true;
            } catch (error) {
                if (generation === this.generation && request === this.listRequest) {
                    this.listFailed = !this.failure(error);
                }
            } finally {
                if (generation === this.generation && request === this.listRequest) this.loading = false;
            }
        },

        get visibleTickets() {
            const term = this.query.trim().toLocaleLowerCase();
            return this.tickets.filter(ticket =>
                [ticket.subject, ticket.requesterName || ''].some(value => value.toLocaleLowerCase().includes(term)));
        },

        timestamp(instant) {
            const time = new Date(instant);
            const clock = String(time.getHours()).padStart(2, '0') + ':' + String(time.getMinutes()).padStart(2, '0');
            return Calendar.formatDate(instant) + '، ' + Calendar.digits(clock);
        },

        openComposer() {
            this.composing = true;
            this.error = '';
            this.notice = '';
            this.$nextTick(() => this.$refs.subject?.focus());
        },

        cancelComposer() {
            this.composing = false;
            this.subject = '';
            this.body = '';
            this.fields = {};
            this.error = '';
            this.$nextTick(() => this.$refs.newTicket?.focus());
        },

        async createTicket() {
            if (this.busy) return;
            const subject = this.subject.trim();
            const body = this.body.trim();
            this.fields = {};
            if (!subject || subject.length > 160) this.fields.subject = 'موضوعی با حداکثر ۱۶۰ نویسه وارد کنید.';
            if (!body || body.length > 4000) this.fields.body = 'متن درخواست را با حداکثر ۴۰۰۰ نویسه وارد کنید.';
            if (Object.keys(this.fields).length) {
                this.error = Object.values(this.fields).join(' ');
                this.$nextTick(() => this.$refs[this.fields.subject ? 'subject' : 'body']?.focus());
                return;
            }
            await this.write('POST', '', { subject, body }, 'درخواست ایجاد شد.', async ticket => {
                this.cancelComposer();
                await this.openTicket(ticket.id, true);
            }, error => {
                if (['subject', 'body'].includes(error.field)) this.fields[error.field] = this.error;
            });
        },

        async openTicket(id, keepNotice = false) {
            this.selected = { id };
            this.messages = [];
            this.messagePage = 0;
            this.hasOlder = false;
            this.replyBody = '';
            this.fields = {};
            if (!keepNotice) this.notice = '';
            await this.loadThread();
            this.$nextTick(() => this.$refs.threadHeading?.focus());
        },

        async backToList() {
            const id = this.selected?.id;
            const generation = this.generation;
            this.threadRequest++;
            this.selected = null;
            this.messages = [];
            this.replyBody = '';
            this.fields = {};
            this.notice = '';
            await this.loadList(this.page);
            if (generation === this.generation) {
                this.$nextTick(() => (document.getElementById('support-ticket-' + id) || this.$refs.newTicket)?.focus());
            }
        },

        async loadThread(page = 0, preserveError = false) {
            if (!this.selected || this.blocked) return;
            const generation = this.generation;
            const request = ++this.threadRequest;
            const id = this.selected.id;
            if (!preserveError) this.error = '';
            this.detailLoading = true;
            this.detailFailed = false;
            try {
                const [ticket, data] = await Promise.all([
                    this.request('GET', '/' + id),
                    this.request('GET', `/${id}/replies?page=${page}`)
                ]);
                if (generation !== this.generation || request !== this.threadRequest) return;
                this.selected = ticket;
                this.messages = [...data.items].reverse();
                this.messagePage = data.page;
                this.hasOlder = data.hasNext;
            } catch (error) {
                if (generation !== this.generation || request !== this.threadRequest || this.failure(error)) return;
                this.detailFailed = true;
                this.messagePage = page;
                if (error.status === 404) {
                    this.selected = { id };
                    this.messages = [];
                    this.replyBody = '';
                    this.fields = {};
                }
            } finally {
                if (generation === this.generation && request === this.threadRequest) this.detailLoading = false;
            }
        },

        async sendReply() {
            if (this.busy || this.selected?.status !== 'OPEN') return;
            const body = this.replyBody.trim();
            this.fields = {};
            if (!body || body.length > 4000) {
                this.fields.reply = 'متن پاسخ را با حداکثر ۴۰۰۰ نویسه وارد کنید.';
                this.error = this.fields.reply;
                this.$nextTick(() => this.$refs.reply?.focus());
                return;
            }
            await this.write('POST', `/${this.selected.id}/replies`, { body }, 'پاسخ ارسال شد.', async () => {
                this.replyBody = '';
                await this.loadThread();
            }, async error => {
                if (error.field === 'body') this.fields.reply = this.error;
                if (error.status === 409 || error.status === 404) await this.loadThread(0, true);
            });
        },

        askClose() {
            this.$refs.closeDialog.showModal();
        },

        cancelClose() {
            this.$refs?.closeDialog?.close();
        },

        async closeTicket() {
            this.cancelClose();
            if (this.selected?.status !== 'OPEN') return;
            await this.write('PUT', `/${this.selected.id}/closure`, undefined, 'درخواست بسته شد.', ticket => {
                this.selected = ticket;
                this.$nextTick(() => this.$refs.threadHeading?.focus());
            }, async error => {
                if (error.status === 404) await this.loadThread(0, true);
            });
        },

        async write(method, suffix, body, notice, success, failed) {
            if (this.busy || this.blocked || !this.schoolId) return;
            const generation = this.generation;
            this.busy = true;
            this.error = '';
            this.notice = '';
            try {
                const result = await this.request(method, suffix, body);
                if (generation !== this.generation) return;
                this.notice = notice;
                await success(result);
            } catch (error) {
                if (generation === this.generation && !this.failure(error)) await failed?.(error);
            } finally {
                if (generation === this.generation) this.busy = false;
            }
        }
    }));
});
