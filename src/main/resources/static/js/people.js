document.addEventListener('alpine:init', () => {
    const emptyForm = (roleCode = 'STUDENT') => ({ email: '', fullName: '', roleCode });

    Alpine.data('peoplePage', () => ({
        schoolId: null,
        schoolGeneration: 0,
        listRequest: 0,
        members: [],
        loading: false,
        submitting: false,
        // یک تغییرِ فعال/غیرفعال در حال انجام (دوبار کلیک نباید دو درخواست بفرستد)
        toggling: false,
        // تأیید «غیرفعال کردن»: null یا { member, error }
        confirm: null,
        error: '',
        notice: '',
        invite: null,
        // جست‌وجوی آزاد روی نام، ایمیل و نقش (فهرست ردیفی؛ DESIGN.md §6)
        filterText: '',
        roleFilter: '',
        adding: false,
        addError: '',
        // صفحه‌بندی «نمایش بیشتر» (DESIGN.md §6): ۲۵ ردیف در هر نوبت
        pageSize: 25,
        shown: 25,
        form: emptyForm(),
        roleLabels: {
            STUDENT: 'دانش‌آموز',
            TEACHER: 'معلم',
            PARENT: 'والد',
            SCHOOL_ADMIN: 'مدیر مدرسه',
            FINANCE_ADMIN: 'مدیر مالی'
        },
        customRoles: [],
        get memberCount() {
            return new Set(this.members.map(member => member.userId)).size;
        },
        // Filtering must work even when ROLE_MANAGE is unavailable.
        get filterRoleCodes() {
            return [...new Set(this.members.map(member => member.roleCode))];
        },
        get roleCodes() {
            return [...Object.keys(this.roleLabels), ...this.customRoles.map(r => r.code)];
        },
        labelFor(code) {
            if (this.roleLabels[code]) {
                return this.roleLabels[code];
            }
            const custom = this.customRoles.find(r => r.code === code);
            return custom ? custom.displayName : code;
        },

        init() {
            this.schoolId = this.$store.nav.selectedSchoolId;
            this.$watch('roleFilter', () => { this.shown = this.pageSize; });
            this.$watch('filterText', () => { this.shown = this.pageSize; });
            window.addEventListener('school-changed', (e) => this.changeSchool(e.detail.id));
            if (this.schoolId) {
                this.load();
            }
        },

        changeSchool(id) {
            if (id === this.schoolId) return;
            // A → B → A must still invalidate requests from the first visit to A.
            this.schoolGeneration++;
            this.schoolId = id;
            this.form = emptyForm();
            this.members = [];
            this.customRoles = [];
            this.invite = null;
            this.confirm = null;
            this.filterText = '';
            this.roleFilter = '';
            this.adding = false;
            this.addError = '';
            this.submitting = false;
            this.toggling = false;
            this.loading = false;
            this.shown = this.pageSize;
            this.error = '';
            this.notice = '';
            if (id) return this.load();
        },

        filteredMembers() {
            const query = this.filterText.trim();
            const members = this.roleFilter ? this.members.filter(m => m.roleCode === this.roleFilter) : this.members;
            if (!query) return members;
            return members.filter(member => ListSearch.matches(query, [
                member.fullName,
                member.email,
                this.labelFor(member.roleCode)
            ]));
        },

        visibleMembers() {
            return this.filteredMembers().slice(0, this.shown);
        },

        remainingCount() {
            return this.filteredMembers().length - this.shown;
        },

        remainingLabel() {
            return this.remainingCount().toLocaleString('fa-IR-u-nu-arabext');
        },

        showMore() {
            this.shown += this.pageSize;
        },

        csrfToken() {
            const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
            return match ? decodeURIComponent(match[1]) : '';
        },

        base() {
            return `/api/admin/schools/${this.schoolId}/memberships`;
        },

        rolesBase() {
            return `/api/admin/schools/${this.schoolId}/roles`;
        },

        // confirmTarget: modal تأیید که درخواست از آن آمده (یا null). پیام بعد از خواندنِ بدنه
        // نوشته می‌شود؛ اگر modal در این فاصله بسته شده باشد، به خطای صفحه می‌رود.
        async errorMessage(response) {
            let message;
            try {
                const body = await response.json();
                message = body.detail || body.title || 'خطایی رخ داد.';
            } catch (e) {
                message = 'خطایی رخ داد. (' + response.status + ')';
            }
            return message;
        },

        async showError(response, confirmTarget = null, listRequest = null) {
            const generation = this.schoolGeneration;
            const message = await this.errorMessage(response);
            if (generation !== this.schoolGeneration || (listRequest !== null && listRequest !== this.listRequest)) return;
            if (confirmTarget && this.confirm === confirmTarget) {
                confirmTarget.error = message;
            } else {
                this.error = message;
            }
        },

        async load() {
            const generation = this.schoolGeneration;
            const request = ++this.listRequest;
            const current = () => generation === this.schoolGeneration && request === this.listRequest;
            this.loading = true;
            this.error = '';
            try {
                const response = await fetch(this.base(), {
                    headers: { 'X-School-ID': this.schoolId }
                });
                if (!current()) return;
                if (!response.ok) {
                    this.members = [];
                    await this.showError(response, null, request);
                    return;
                }
                const members = await response.json();
                if (!current()) return;
                this.members = members;

                // best-effort: اگر به هر دلیلی 403/خطا شد، فقط نقش‌های
                // سفارشی در دراپ‌داون/برچسب‌ها دیده نمی‌شوند - صفحه نمی‌شکند
                const rolesResponse = await fetch(this.rolesBase(), { headers: { 'X-School-ID': this.schoolId } });
                const customRoles = rolesResponse.ok
                    ? (await rolesResponse.json()).filter(r => r.custom)
                    : [];
                if (current()) this.customRoles = customRoles;
            } catch (e) {
                if (!current()) return;
                this.error = 'ارتباط با سرور برقرار نشد.';
            } finally {
                if (current()) this.loading = false;
            }
        },

        openAdd() {
            this.addError = '';
            this.adding = true;
            this.$nextTick(() => this.$refs.inviteEmail.focus());
        },

        closeAdd() {
            if (this.submitting) return;
            this.adding = false;
            this.$refs.addTrigger.focus();
        },

        async addMember() {
            if (this.submitting || !this.schoolId) return;
            const generation = this.schoolGeneration;
            this.submitting = true;
            this.addError = '';
            this.notice = '';
            try {
                const response = await fetch(this.base() + '/with-invite', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-School-ID': this.schoolId,
                        'X-XSRF-TOKEN': this.csrfToken()
                    },
                    body: JSON.stringify(this.form)
                });
                if (generation !== this.schoolGeneration) return;
                if (!response.ok) {
                    const message = await this.errorMessage(response);
                    if (generation === this.schoolGeneration) this.addError = message;
                    return;
                }
                const { member: created, invitation } = await response.json();
                if (generation !== this.schoolGeneration) return;
                this.adding = false;
                this.$refs?.addTrigger?.focus();
                // نقشِ انتخاب‌شده می‌ماند، تا افزودنِ چند معلمِ پشت‌سرهم هر بار نقش را دوباره انتخاب نخواهد.
                this.form = emptyForm(this.form.roleCode);
                if (created.hasPassword) {
                    // کاربرِ از قبل فعال دعوت‌نامه ندارد؛ فقط ایمیلِ «اضافه شدید» می‌گیرد. اگر آن هم نرفت،
                    // مدیر باید خودش خبر بدهد، وگرنه کاربر منتظرِ چیزی می‌ماند که نمی‌آید.
                    this.notice = created.notified
                        ? created.fullName + ' به مدرسه اضافه شد و ایمیل اطلاع‌رسانی برای او ارسال شد.'
                        : created.fullName + ' به مدرسه اضافه شد. حساب او از قبل فعال است. ایمیل اطلاع‌رسانی ارسال نشد. لطفاً به او خبر بدهید.';
                } else {
                    this.showInvitation(created, invitation, true);
                }
                await this.load();
            } catch (e) {
                if (generation !== this.schoolGeneration) return;
                this.addError = 'ارتباط با سرور برقرار نشد.';
            } finally {
                if (generation === this.schoolGeneration) this.submitting = false;
            }
        },

        // غیرفعال کردن دسترسیِ یک عضو اول تأیید (modal) می‌گیرد؛ فعال کردن دوباره بی‌خطر است و مستقیم انجام می‌شود
        askDeactivate(member, opener) {
            if (this.toggling) {
                return;
            }
            this.error = '';
            this.notice = '';
            this.confirm = { member, opener, error: '' };
            this.$nextTick(() => window.ModalFocus.focusFirst(this.$refs.confirmModal));
        },

        closeConfirm() {
            if (this.toggling || !this.confirm) return;
            const opener = this.confirm.opener;
            this.confirm = null;
            window.ModalFocus.restore(opener, this.$refs.addTrigger);
        },

        deactivate() {
            const target = this.confirm;
            if (!target || this.toggling) {
                return;
            }
            return this.toggleActive(target.member, target);
        },

        // confirmTarget: وقتی از modal تأیید می‌آید، خطا داخل همان modal نشان داده می‌شود
        async toggleActive(member, confirmTarget = null) {
            const generation = this.schoolGeneration;
            if (this.toggling) {
                return;
            }
            this.toggling = true;
            if (confirmTarget) confirmTarget.error = '';
            this.error = '';
            this.notice = '';
            try {
                const response = await fetch(`${this.base()}/${member.membershipId}/active`, {
                    method: 'PATCH',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-School-ID': this.schoolId,
                        'X-XSRF-TOKEN': this.csrfToken()
                    },
                    body: JSON.stringify({ active: !member.active })
                });
                if (generation !== this.schoolGeneration) return;
                if (!response.ok) {
                    await this.showError(response, confirmTarget);
                    return;
                }
                // member.active هنوز مقدار قبل از تغییر است
                this.notice = member.active ? 'عضویت غیرفعال شد.' : 'عضویت فعال شد.';
                await this.load();
            } catch (e) {
                if (generation !== this.schoolGeneration) return;
                // اگر modal بسته شده باشد، خطا بالای صفحه نشان داده می‌شود
                if (confirmTarget && this.confirm === confirmTarget) {
                    confirmTarget.error = 'ارتباط با سرور برقرار نشد.';
                } else {
                    this.error = 'ارتباط با سرور برقرار نشد.';
                }
            } finally {
                if (generation === this.schoolGeneration) {
                    this.toggling = false;
                    if (confirmTarget && !confirmTarget.error) this.closeConfirm();
                }
            }
        },

        async sendInvite(member) {
            const generation = this.schoolGeneration;
            this.error = '';
            this.notice = '';
            this.invite = null;
            try {
                const response = await fetch(`${this.base()}/${member.membershipId}/invite-token`, {
                    method: 'POST',
                    headers: {
                        'X-School-ID': this.schoolId,
                        'X-XSRF-TOKEN': this.csrfToken()
                    }
                });
                if (generation !== this.schoolGeneration) return;
                if (!response.ok) return await this.showError(response);
                const body = await response.json();
                if (generation === this.schoolGeneration) this.showInvitation(member, body, false);
            } catch (e) {
                if (generation !== this.schoolGeneration) return;
                this.error = 'ارتباط با سرور برقرار نشد.';
            }
        },

        showInvitation(member, body, added) {
            const prefix = added ? member.fullName + ' به مدرسه اضافه شد. ' : '';
            if (!body.issued) {
                this.notice = prefix + 'حساب این عضو از قبل فعال است.';
            } else if (body.emailSent) {
                this.notice = prefix + 'ایمیل دعوت ارسال شد.';
            } else {
                this.notice = prefix;
                this.invite = {
                    fullName: member.fullName,
                    emailSent: false,
                    link: `${location.origin}/activate?token=${body.inviteToken}`
                };
            }
        },

        copyInviteLink() {
            const input = this.$refs.inviteLink;
            input.select();
            navigator.clipboard.writeText(input.value).catch(() => document.execCommand('copy'));
        }
    }));
});
