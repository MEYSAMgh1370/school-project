document.addEventListener('alpine:init', () => {
    Alpine.data('familyPicker', () => ({
        count: 0,
        selectSchool(id) {
            const children = this.$root.querySelectorAll('[data-child][data-school="' + id + '"]');
            this.count = children.length;
            this.$store.nav.wardSchoolId = id;
            this.$store.nav.wardId = this.count ? Number(children[0].dataset.child) : null;
        }
    }));

    Alpine.data('dashboardMetric', (path, permission) => {
        let generation = 0;
        return {
            value: null,
            error: false,
            loading: false,
            async refresh(nav) {
                const request = ++generation;
                const id = nav.selectedSchoolId;
                this.value = null;
                this.error = false;
                const allowed = id && nav.permissions.includes(permission);
                this.loading = Boolean(allowed);
                if (!allowed) return;
                try {
                    const value = await SchoolApi.request(id, 'GET', '/api/admin/schools/' + id + '/' + path,
                        undefined, {});
                    if (generation === request) this.value = value;
                } catch (error) {
                    if (generation === request && !error.blocking) this.error = true;
                } finally {
                    if (generation === request) this.loading = false;
                }
            }
        };
    });

    // نشانی ورودِ اختصاصیِ مدرسه (/s/{slug}) برای مدیرِ مدرسه - تا امروز
    // slug فقط هنگام ثبت مدرسه نوشته می‌شد و هیچ‌جا دیده نمی‌شد
    // (UX_ROADMAP.md §6.4). داده از رندر سمت سرور می‌آید؛ اینجا فقط نشانیِ
    // مطلق ساخته و کپی می‌شود - هیچ fetch ای در کار نیست.
    Alpine.data('schoolEntryLinks', () => ({
        feedbackRequest: 0,
        resetFeedback() {
            this.errorMessage = '';
            this.successMessage = '';
            return ++this.feedbackRequest;
        },
        errorMessage: '',
        successMessage: '',

        // نشانیِ مطلق سمت کلاینت ساخته می‌شود تا سرور به یک تنظیمِ
        // «نشانیِ عمومیِ پلتفرم» نیاز پیدا نکند؛ همان چیزی که نمایش داده
        // می‌شود دقیقاً همان چیزی است که کپی می‌شود.
        entryUrl(slug) {
            return window.location.origin + '/s/' + slug;
        },

        // اقدامِ اصلیِ بلوکِ دعوت (DESIGN.md §5a): برگه‌ی اشتراکِ خودِ گوشی. مرورگری که
        // Web Share ندارد (یا context ناامن) به همان کپی برمی‌گردد؛ بستنِ برگه توسط
        // کاربر (AbortError) خطا نیست.
        async share(slug) {
            if (!navigator.share) {
                return this.copy(slug);
            }
            const request = this.resetFeedback();
            try {
                await navigator.share({ url: this.entryUrl(slug) });
            } catch (e) {
                if (request !== this.feedbackRequest || e?.name === 'AbortError') {
                    return;
                }
                return this.copy(slug);
            }
        },

        async copy(slug) {
            const request = this.resetFeedback();
            const url = this.entryUrl(slug);
            // clipboard فقط در context امن (https یا localhost) در دسترس است -
            // در غیر این صورت به‌جای شکستِ خاموش، به کاربر می‌گوییم چه کند.
            if (!navigator.clipboard) {
                this.errorMessage = 'کپی خودکار در این مرورگر ممکن نیست. نشانی را دستی انتخاب و کپی کنید.';
                return;
            }
            try {
                await navigator.clipboard.writeText(url);
                if (request === this.feedbackRequest) this.successMessage = 'نشانی کپی شد.';
            } catch (e) {
                if (request !== this.feedbackRequest) return;
                this.errorMessage = 'کپی خودکار انجام نشد. نشانی را دستی انتخاب و کپی کنید.';
            }
        }
    }));
});
