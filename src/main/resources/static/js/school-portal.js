document.addEventListener('alpine:init', () => {
    const fields = ['introduction', 'address', 'phone', 'officeHours'];
    const accessMessages = {
        entitled: 'بخش صفحهٔ عمومی برای این مدرسه فعال نیست. با پشتیبانی تماس بگیرید.',
        denied: 'دسترسی به مدیریت این صفحه در اختیار مدیر مدرسه است.'
    };
    const actions = {
        publish: {
            title: 'انتشار اطلاعات',
            message: 'همهٔ بازدیدکنندگان صفحهٔ عمومی، پیش‌نویس ذخیره‌شدهٔ این مدرسه را خواهند دید.',
            success: 'اطلاعات در صفحهٔ عمومی منتشر شد.'
        },
        withdraw: {
            title: 'لغو انتشار اطلاعات',
            message: 'معرفی و اطلاعات تماس از صفحهٔ عمومی برداشته می‌شود و پیش‌نویس در اینجا می‌ماند.',
            success: 'انتشار اطلاعات لغو شد.'
        },
        reload: {
            title: 'بارگیری نسخهٔ ذخیره‌شده',
            message: 'تغییرهایی که هنوز ذخیره نکرده‌اید از فرم پاک می‌شود.'
        }
    };

    const formFor = profile => Object.fromEntries(fields.map(field => [field, profile?.[field] || '']));

    Alpine.data('schoolPortal', () => ({
        schoolId: null,
        generation: 0,
        settings: null,
        form: formFor(null),
        loading: false,
        stale: false,
        busy: '',
        error: '',
        notice: '',
        fieldErrors: {},
        dialog: '',
        opener: null,

        init() {
            this.load(this.$store.nav.selectedSchoolId);
        },

        get dirty() {
            const saved = formFor(this.settings?.draft);
            return fields.some(field => this.form[field].trim() !== saved[field]);
        },

        get publicationStatus() {
            if (!this.settings.published) {
                return this.settings.draft ? 'پیش‌نویس ذخیره شده است.' : 'هنوز اطلاعاتی ذخیره نشده است.';
            }
            const hasNewDraft = fields.some(field => this.settings.draft[field] !== this.settings.published[field]);
            return hasNewDraft ? 'نسخهٔ قبلی منتشر شده و پیش‌نویس تازه آمادهٔ بررسی است.' : 'نسخهٔ فعلی منتشر شده است.';
        },

        get dialogTitle() {
            return actions[this.dialog]?.title || '';
        },

        get dialogMessage() {
            return actions[this.dialog]?.message || '';
        },

        request(schoolId, method, path = '', body) {
            return SchoolApi.request(schoolId, method, `/api/admin/schools/${schoolId}/public-portal${path}`,
                body, accessMessages);
        },

        async load(schoolId) {
            const generation = ++this.generation;
            Object.assign(this, {
                schoolId, settings: null, form: formFor(null), error: '', notice: '', busy: '', stale: false,
                loading: Boolean(schoolId), fieldErrors: {}, dialog: '', opener: null
            });
            if (!schoolId) return;
            try {
                const settings = await this.request(schoolId, 'GET');
                if (generation === this.generation) {
                    this.settings = settings;
                    this.form = formFor(settings.draft);
                }
            } catch (error) {
                if (generation === this.generation) this.showError(error);
            } finally {
                if (generation === this.generation) this.loading = false;
            }
        },

        saveDraft() {
            if (this.busy || !this.settings) return;
            if (!this.form.introduction.trim()) {
                this.showError(Object.assign(new Error('معرفی مدرسه را وارد کنید.'), {
                    blocking: false, field: 'introduction'
                }));
                return;
            }
            this.update('save', 'PUT', '', this.form);
        },

        openDialog(action, opener) {
            if (this.busy) return;
            if (action === 'reload' && !this.dirty) {
                this.load(this.schoolId);
                return;
            }
            if (action === 'publish' && (this.dirty || !this.settings?.draft)) {
                this.error = 'پیش از انتشار، معرفی مدرسه و تغییرات را به‌صورت پیش‌نویس ذخیره کنید.';
                this.notice = '';
                return;
            }
            this.dialog = action;
            this.opener = opener;
            this.$nextTick(() => window.ModalFocus.focusFirst(this.$refs.modal, this.$refs.cancel));
        },

        closeDialog(restoreFocus = true) {
            const opener = this.opener;
            this.dialog = '';
            this.opener = null;
            if (restoreFocus) this.restoreFocus(opener);
        },

        async confirmDialog() {
            const action = this.dialog;
            const opener = this.opener;
            const generation = this.generation;
            this.closeDialog(false);
            if (action === 'reload') {
                this.$refs.heading.focus();
                await this.load(this.schoolId);
            } else if (action === 'publish' || action === 'withdraw') {
                this.$refs.heading.focus();
                await this.update(action, action === 'publish' ? 'POST' : 'DELETE', '/publication');
                if (generation === this.generation) this.restoreFocus(opener);
            }
        },

        restoreFocus(opener) {
            this.$nextTick(() => window.ModalFocus.restore(
                opener?.getClientRects().length ? opener : this.$refs.heading, this.$refs.heading));
        },

        async update(action, method, path, form = {}) {
            if (this.busy || !this.settings) return;
            const generation = this.generation;
            const payload = { ...form, expectedRevision: this.settings.revision };
            Object.assign(this, { busy: action, error: '', notice: '', fieldErrors: {} });
            try {
                const settings = await this.request(this.schoolId, method, path, payload);
                if (generation !== this.generation) return;
                this.settings = settings;
                this.stale = false;
                if (action === 'save') this.form = formFor(settings.draft);
                this.notice = action === 'save' ? 'پیش‌نویس ذخیره شد.' : actions[action].success;
            } catch (error) {
                if (generation === this.generation) this.showError(error);
            } finally {
                if (generation === this.generation) this.busy = '';
            }
        },

        showError(error) {
            this.notice = '';
            if (error.csrfRejected) {
                this.error = SchoolApi.messageOf(error);
                return;
            }
            this.error = error.status === 403 && !error.blocking ? accessMessages.denied : SchoolApi.messageOf(error);
            if (error.blocking === true || [401, 403, 404].includes(error.status)) {
                this.generation++;
                Object.assign(this, {
                    settings: null, form: formFor(null), loading: false, stale: false,
                    busy: '', fieldErrors: {}, dialog: '', opener: null
                });
                return;
            }
            this.stale = this.stale || Boolean(error.type?.endsWith('/portal-revision-changed'));
            if (fields.includes(error.field)) {
                this.fieldErrors = { [error.field]: this.error };
                this.$nextTick(() => this.$refs[error.field]?.focus());
            }
        }
    }));
});
