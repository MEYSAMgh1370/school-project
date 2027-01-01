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

    Alpine.data('notificationsPage', (panel = false) => ({
        category: '',
        types: ['', ...Object.keys(typeLabels)],
        opener: null,
        get filtered() {
            return this.items.filter(item => !this.category || item.type === this.category);
        },
        openPanel(trigger) {
            this.opener = trigger;
            this.category = '';
            this.$refs.inbox.showModal();
            this.$refs.inbox.scrollTop = 0;
            this.positionPanel();
            return this.selectSchool(this.$store.nav.selectedSchoolId);
        },
        positionPanel() {
            if (!this.opener) return;
            const rect = this.opener.getBoundingClientRect();
            const dialog = this.$refs.inbox;
            dialog.style.top = Math.max(8, Math.min(rect.bottom + 10, innerHeight - 80)) + 'px';
            dialog.style.left = Math.max(10, Math.min(innerWidth - dialog.offsetWidth - 10, rect.left)) + 'px';
        },
        closePanel() {
            this.generation++;
            this.opener?.focus({ preventScroll: true });
            this.opener = null;
        },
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
        readFailure: null,
        error: '',
        notice: '',
        generation: 0,
        refreshQueued: false,
        badgeRequest: 0,

        init() {
            if (panel) return;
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
            this.readFailure = null;
            this.page = 0;
            this.total = 0;
            this.loading = false;
            this.busyKey = null;
            this.refreshQueued = false;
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
            const request = ++this.badgeRequest;
            try {
                const result = await SchoolApi.request(schoolId, 'GET', this.endpoint() + '?size=1', undefined, messages);
                if (request === this.badgeRequest && generation === this.generation) {
                    this.updateBadge(result.unreadCount);
                }
            } catch (error) {
                // The event details remain available if this optional count cannot load.
            }
        },

        refreshInbox({ schoolId, fromPanel, generation }) {
            if (schoolId !== this.schoolId || (panel && !this.$refs.inbox.open)) return;
            if (panel === fromPanel && generation === this.generation) return;
            if (this.eventKey) return this.refreshEventBadge(schoolId, this.generation);
            // Never invalidate a pending PUT or interrupt a page change.
            if (this.busyKey !== null || this.loading) {
                this.refreshQueued = true;
                return;
            }
            return this.load(this.page);
        },

        async load(page, priorError = '') {
            this.refreshQueued = false;
            const generation = ++this.generation;
            const schoolId = this.schoolId;
            if (page !== this.page) this.notice = '';
            const retrying = this.retryPage !== null;
            this.loading = true;
            this.retryPage = null;
            this.error = '';
            try {
                if (panel && !window.SchoolApi) {
                    await import('./school-api.js');
                    if (generation !== this.generation) return;
                }
                const url = `${this.endpoint()}?page=${page}&size=${pageSize}`;
                const data = await SchoolApi.request(schoolId, 'GET', url, undefined, messages);
                if (generation !== this.generation) {
                    return;
                }
                if (page > 0 && data.items.length === 0) {
                    const lastPage = Math.max(0, Math.ceil(data.total / pageSize) - 1);
                    return this.load(Math.min(page - 1, lastPage), priorError);
                }
                if (this.refreshQueued) return this.load(page, priorError);
                const pageChanged = this.page !== page;
                this.items = data.items;
                if (this.readFailure && !this.items.some(item => item.key === this.readFailure.key && !item.read)) {
                    this.readFailure = null;
                }
                this.error = priorError;
                this.page = page;
                this.total = data.total;
                this.updateBadge(data.unreadCount);
                if (panel && (pageChanged || retrying)) {
                    this.$nextTick(() => {
                        if (generation !== this.generation || !this.$refs.inbox.open) return;
                        this.$refs.inbox.scrollTop = 0;
                        this.$refs.inboxList.focus({ preventScroll: true });
                    });
                }
            } catch (error) {
                if (generation === this.generation) {
                    this.error = globalThis.SchoolApi?.messageOf(error) || 'دریافت اعلان‌ها ممکن نشد.';
                    this.retryPage = page;
                    if (panel) {
                        this.$nextTick(() => {
                            if (generation !== this.generation || !this.$refs.inbox.open || !this.error) return;
                            this.$refs.inbox.scrollTop = 0;
                            this.$refs.retryInbox.focus({ preventScroll: true });
                        });
                    }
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
            const schoolId = this.schoolId;
            this.busyKey = item.key;
            this.readFailure = null;
            this.notice = '';
            this.error = '';
            this.retryPage = null;
            const viewLink = button.closest('li').querySelector('a');
            let changed = false;
            try {
                const url = `${this.endpoint()}/${encodeURIComponent(item.key)}/read`;
                await SchoolApi.request(schoolId, 'PUT', url, undefined, messages);
                changed = true;
                if (generation === this.generation) {
                    if (document.activeElement === button) viewLink.focus({ preventScroll: true });
                    item.read = true;
                    this.notice = 'اعلان به‌عنوان خوانده‌شده علامت‌گذاری شد.';
                }
            } catch (error) {
                changed = error.status === 404;
                if (!changed && generation === this.generation) {
                    const message = SchoolApi.messageOf(error);
                    if (panel) {
                        this.readFailure = { key: item.key, message };
                        this.$nextTick(() => {
                            if (!this.$refs.inbox.open || !button.isConnected || this.readFailure?.key !== item.key) return;
                            if (document.activeElement === button || document.activeElement === document.body) {
                                button.scrollIntoView({ block: 'center' });
                            }
                        });
                    } else {
                        this.error = message;
                    }
                }
            } finally {
                if (generation === this.generation) this.busyKey = null;
            }
            // Closing a view invalidates its GETs, but a completed write still affects other views.
            if (changed) this.$dispatch('inbox-updated', { schoolId, fromPanel: panel, generation });
            if (generation === this.generation && (changed || this.refreshQueued)) {
                await this.load(this.page, this.error);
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
            if (!value) return '';
            if (globalThis.Calendar) return Calendar.formatDate(value);
            return new Intl.DateTimeFormat(document.documentElement.lang, { dateStyle: 'medium', timeZone: 'UTC' })
                .format(new Date(value));
        }
    }));
});
