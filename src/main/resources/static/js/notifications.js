document.addEventListener('alpine:init', () => {
    const pageSize = 20;
    const messages = { entitled: 'دسترسی به اعلان‌ها ممکن نیست.', denied: 'دسترسی به اعلان‌ها ممکن نیست.' };
    const typeLabels = {
        EXAM: 'آزمون',
        INVOICE: 'شهریه',
        INSTALLMENT: 'قسط شهریه',
        EVENT: 'رویداد مدرسه',
        TRANSPORT: 'سرویس مدرسه'
    };

    Alpine.data('notificationsPage', () => ({
        schoolId: null,
        eventKey: null,
        event: null,
        eventUnavailable: false,
        items: [],
        page: 0,
        total: 0,
        loading: false,
        busyKey: null,
        retryPage: null,
        error: '',
        notice: '',
        generation: 0,

        init() {
            const query = new URLSearchParams(window.location.search);
            const eventKey = query.get('event');
            const schoolId = this.$store.nav.selectedSchoolId;
            if (eventKey && query.has('school') && Number(query.get('school')) !== schoolId) {
                this.schoolId = schoolId;
                this.eventKey = eventKey;
                this.eventUnavailable = true;
                if (schoolId) {
                    this.refreshEventBadge(schoolId, this.generation);
                }
                return;
            }
            return this.selectSchool(schoolId, eventKey);
        },

        changeSchool(schoolId) {
            if (schoolId !== this.schoolId) {
                window.history.replaceState(window.history.state, '', this.schoolHref('/notifications', schoolId));
                return this.selectSchool(schoolId);
            }
        },

        selectSchool(schoolId, eventKey = null) {
            this.schoolId = schoolId;
            this.eventKey = eventKey;
            this.event = null;
            this.eventUnavailable = false;
            this.items = [];
            this.page = 0;
            this.total = 0;
            this.loading = false;
            this.busyKey = null;
            this.retryPage = null;
            this.error = '';
            this.notice = '';
            this.generation++;
            if (schoolId) {
                return eventKey ? this.loadEvent() : this.load(0);
            }
        },

        schoolHref(href, schoolId = this.schoolId) {
            const url = new URL(href, window.location.origin);
            if (schoolId) {
                url.searchParams.set('school', schoolId);
            }
            return url.pathname + url.search + url.hash;
        },

        endpoint() {
            return `/api/me/schools/${this.schoolId}/notifications`;
        },

        async loadEvent() {
            const generation = ++this.generation;
            const schoolId = this.schoolId;
            this.loading = true;
            this.error = '';
            this.eventUnavailable = false;
            this.refreshEventBadge(schoolId, generation);
            try {
                const url = `${this.endpoint()}/${encodeURIComponent(this.eventKey)}`;
                const item = await SchoolApi.request(schoolId, 'GET', url, undefined, messages);
                if (generation === this.generation) {
                    this.event = item;
                }
            } catch (error) {
                if (generation === this.generation) {
                    if (error.status === 404 || error.status === 403) {
                        this.eventUnavailable = true;
                    } else {
                        this.error = SchoolApi.messageOf(error);
                    }
                }
            } finally {
                if (generation === this.generation) {
                    this.loading = false;
                }
            }
        },

        async refreshEventBadge(schoolId, generation) {
            try {
                const result = await SchoolApi.request(schoolId, 'GET', this.endpoint() + '?size=1', undefined, messages);
                if (generation === this.generation) {
                    this.updateBadge(result.unreadCount);
                }
            } catch (error) {
                // The event details remain available if this optional count cannot load.
            }
        },

        async load(page) {
            const generation = ++this.generation;
            const schoolId = this.schoolId;
            this.loading = true;
            this.retryPage = null;
            this.error = '';
            try {
                const url = `${this.endpoint()}?page=${page}&size=${pageSize}`;
                const data = await SchoolApi.request(schoolId, 'GET', url, undefined, messages);
                if (generation !== this.generation) {
                    return;
                }
                if (page > 0 && data.items.length === 0) {
                    const lastPage = Math.max(0, Math.ceil(data.total / pageSize) - 1);
                    return this.load(Math.min(page - 1, lastPage));
                }
                this.items = data.items;
                this.page = page;
                this.total = data.total;
                this.updateBadge(data.unreadCount);
            } catch (error) {
                if (generation === this.generation) {
                    this.error = SchoolApi.messageOf(error);
                    this.retryPage = page;
                }
            } finally {
                if (generation === this.generation) {
                    this.loading = false;
                }
            }
        },

        async markRead(item, button) {
            if (this.busyKey !== null || this.loading || item.read) {
                return;
            }
            const generation = this.generation;
            this.busyKey = item.key;
            this.notice = '';
            this.error = '';
            this.retryPage = null;
            const viewLink = button.closest('li').querySelector('a');
            try {
                const url = `${this.endpoint()}/${encodeURIComponent(item.key)}/read`;
                await SchoolApi.request(this.schoolId, 'PUT', url, undefined, messages);
                if (generation === this.generation) {
                    item.read = true;
                    this.busyKey = null;
                    this.notice = 'اعلان به‌عنوان خوانده‌شده علامت‌گذاری شد.';
                    if (document.activeElement === button) {
                        this.$nextTick(() => viewLink.focus());
                    }
                    await this.load(this.page);
                }
            } catch (error) {
                if (generation === this.generation) {
                    if (error.status === 404) {
                        this.busyKey = null;
                        await this.load(this.page);
                    } else {
                        this.error = SchoolApi.messageOf(error);
                    }
                }
            } finally {
                if (generation === this.generation) {
                    this.busyKey = null;
                }
            }
        },

        updateBadge(count) {
            window.dispatchEvent(new CustomEvent('notifications-count', {
                detail: { schoolId: this.schoolId, count }
            }));
        },

        hasNext() {
            return (this.page + 1) * pageSize < this.total;
        },

        typeLabel(type) {
            return typeLabels[type] || '';
        },

        formatDate(value) {
            return Calendar.formatDate(value);
        }
    }));
});
