document.addEventListener('alpine:init', () => {
    const clockPauseTolerance = 1_000;
    const clockCheckInterval = 30_000;
    const emptyDraft = () => ({ kind: 'ANNOUNCEMENT', title: '', body: '', audience: '', roleCodes: [] });
    const accessMessages = {
        entitled: 'انتشار و مشاهدهٔ پیام‌های مدرسه در دسترس نیست. این موضوع را با مدیر مدرسه در میان بگذارید.',
        denied: 'به پیام‌های این مدرسه دسترسی ندارید. برای بررسی عضویت و مجوزها با مدیر مدرسه تماس بگیرید.'
    };
    const postNotFound = error => error.status === 404 && error.type?.endsWith('/school-post-not-found');
    const accessLost = error => !error.csrfRejected && (error.blocking === true || [401, 403, 404].includes(error.status));
    const clocksDiverged = (wallElapsed, monotonicElapsed) =>
        Math.abs(wallElapsed - monotonicElapsed) > clockPauseTolerance;
    const fieldTargets = {
        video: '#school-post-video',
        kind: '#school-post-kind',
        title: '#school-post-title',
        body: '#school-post-body',
        audience: '#school-post-audience',
        roleCodes: '#school-post-form fieldset input'
    };

    Alpine.data('schoolPosts', (publisher, dashboard = false, composer = false) => ({
        schoolId: null,
        schoolGeneration: 0,
        listGeneration: 0,
        kind: 'ANNOUNCEMENT',
        searchInput: '',
        query: '',
        page: 0,
        storyCards: false,
        items: [],
        hasNext: false,
        hasLoaded: false,
        loading: false,
        checkingExpiry: false,
        blocked: false,
        retryPage: null,
        availableRoles: null,
        draft: emptyDraft(),
        fieldErrors: {},
        busy: null,
        pendingPublication: null,
        confirmDiscard: false,
        pendingWithdrawal: null,
        expiryTimer: null,
        feedClock: null,
        error: '',
        notice: '',
        videoFile: null,
        previewUrl: '',
        activeStory: null,
        playbackUrl: '',
        mediaRequest: null,
        mediaError: '',
        progress: 0,
        touchStart: null,

        chooseVideo(file) {
            if (this.previewUrl) URL.revokeObjectURL(this.previewUrl);
            this.videoFile = file || null;
            this.previewUrl = file && !this.videoProblem() ? URL.createObjectURL(file) : '';
            if (!file && this.$refs.videoInput) this.$refs.videoInput.value = '';
            this.fieldErrors.video = this.videoProblem();
        },

        videoProblem() {
            const file = this.videoFile;
            return file && (!file.size || file.size > 6 * 1024 * 1024 || !/\.mp4$/i.test(file.name))
                ? 'یک ویدیوی MP4 تا ۶ مگابایت انتخاب کنید.' : '';
        },

        stopMedia() {
            this.mediaRequest?.abort();
            this.mediaRequest = null;
            if (this.playbackUrl) {
                this.$refs.player?.pause();
                URL.revokeObjectURL(this.playbackUrl);
            }
            this.playbackUrl = '';
            this.mediaError = '';
            this.progress = 0;
        },

        closeStory() {
            this.touchStart = null;
            this.stopMedia();
            this.activeStory = null;
            this.$refs.storyDialog?.close();
        },

        get storyIndex() {
            return this.items.findIndex(post => post.id === this.activeStory?.id);
        },

        moveStory(step) {
            const next = this.items[this.storyIndex + step];
            if (next) return this.openStory(next);
            if (step > 0) this.closeStory();
        },

        startStorySwipe(event) {
            const touch = event.touches[0];
            this.touchStart = event.touches.length === 1 && event.target.tagName !== 'VIDEO'
                ? { x: touch.clientX, y: touch.clientY, id: touch.identifier } : null;
        },

        swipeStory(event) {
            const start = this.touchStart;
            this.touchStart = null;
            const end = event.changedTouches[0];
            if (!start || end.identifier !== start.id) return;
            const dx = end.clientX - start.x;
            const dy = end.clientY - start.y;
            if (Math.abs(dx) > 60 && Math.abs(dx) > Math.abs(dy)) {
                this.moveStory(dx > 0 ? 1 : -1);
            }
        },

        async openStory(post) {
            this.touchStart = null;
            this.stopMedia();
            if (this.activeStory?.id !== post.id && this.$refs.storyStage) this.$refs.storyStage.scrollTop = 0;
            this.activeStory = post;
            if (!this.$refs.storyDialog.open) this.$refs.storyDialog.showModal();
            if (!post.hasVideo) return;
            const request = new AbortController();
            this.mediaRequest = request;
            try {
                const blob = await SchoolApi.request(this.schoolId, 'GET', this.endpoint() + '/' + post.id + '/video',
                    undefined, accessMessages, { binary: true, signal: request.signal });
                if (!request.signal.aborted) this.playbackUrl = URL.createObjectURL(blob);
            } catch (error) {
                if (request.signal.aborted) return;
                if (postNotFound(error)) {
                    this.closeStory();
                    return this.load(this.page);
                }
                if (accessLost(error)) return this.blockAccess(error);
                this.mediaError = 'ویدیو دریافت نشد. دوباره تلاش کنید.';
            }
        },

        async openComposer() {
            const nav = this.$store.nav;
            if (!nav.selectedSchoolId || !nav.permissions.includes('SCHOOL_POST_MANAGE')) return;
            const generation = ++this.schoolGeneration;
            this.schoolId = nav.selectedSchoolId;
            this.draft.kind = 'STORY';
            this.error = '';
            this.blocked = false;
            this.loading = true;
            if (!this.$refs.composer.open) this.$refs.composer.showModal();
            try {
                const roles = await SchoolApi.request(this.schoolId, 'GET', this.endpoint() + '/audiences', undefined, accessMessages);
                if (generation === this.schoolGeneration) this.availableRoles = roles;
            } catch (error) {
                if (generation === this.schoolGeneration) this.error = SchoolApi.messageOf(error);
            } finally {
                if (generation === this.schoolGeneration) this.loading = false;
            }
        },

        guardComposerExit(event) {
            if (this.$refs.composer.open && (this.busy || this.pendingPublication)) {
                event.preventDefault();
                event.returnValue = '';
            }
        },

        requestComposerClose() {
            if (this.busy) return;
            if (!this.pendingPublication) {
                this.$refs.composer.close();
                return;
            }
            // Escape from the discard prompt returns to the same retryable draft.
            this.confirmDiscard = !this.confirmDiscard;
            this.$nextTick(() => {
                const target = this.confirmDiscard ? this.$refs.keepStory : this.$refs.publishStory;
                target.focus();
            });
        },

        resetComposer() {
            this.schoolGeneration++;
            this.confirmDiscard = false;
            this.availableRoles = null;
            this.pendingPublication = null;
            this.fieldErrors = {};
            this.draft = emptyDraft();
            this.chooseVideo(null);
            this.error = '';
            this.busy = null;
        },

        init() {
            if (composer) return;
            return this.changeSchool(this.$store.nav.selectedSchoolId);
        },

        destroy() {
            this.closeStory();
            this.chooseVideo(null);
            clearTimeout(this.expiryTimer);
            this.schoolGeneration++;
            this.listGeneration++;
        },

        changeSchool(schoolId) {
            if (schoolId === this.schoolId) {
                return;
            }
            this.schoolGeneration++;
            this.listGeneration++;
            clearTimeout(this.expiryTimer);
            this.closeStory();
            this.chooseVideo(null);
            this.$refs.withdrawDialog?.close();
            this.schoolId = schoolId;
            this.availableRoles = null;
            this.draft = emptyDraft();
            this.fieldErrors = {};
            this.pendingWithdrawal = null;
            this.pendingPublication = null;
            this.feedClock = null;
            this.kind = dashboard || new URLSearchParams(globalThis.location?.search).has('stories') ? 'STORY' : 'ANNOUNCEMENT';
            if (publisher && this.kind === 'STORY') this.draft.kind = 'STORY';
            this.searchInput = '';
            this.query = '';
            this.page = 0;
            this.items = [];
            this.hasNext = false;
            this.hasLoaded = false;
            this.loading = false;
            this.checkingExpiry = false;
            this.blocked = false;
            this.retryPage = null;
            this.busy = null;
            this.error = '';
            this.notice = '';
            if (schoolId) {
                return this.load(0);
            }
        },

        get canCompose() {
            return this.schoolId && this.availableRoles !== null && !this.blocked;
        },

        get bodyLimit() {
            return this.draft.kind === 'STORY' ? 1000 : 4000;
        },

        get emptyMessage() {
            if (this.query) {
                return 'پیامی با این عبارت پیدا نشد. عبارت دیگری را جست‌وجو کنید.';
            }
            const message = this.kind === 'STORY' ? 'در حال حاضر استوری فعالی وجود ندارد.' : 'هنوز اطلاعیه‌ای منتشر نشده است.';
            return publisher ? message + ' از فرم بالا پیام تازه‌ای منتشر کنید.' : message;
        },

        endpoint() {
            const area = publisher ? 'admin' : 'me';
            return `/api/${area}/schools/${this.schoolId}/school-posts`;
        },

        selectKind(kind) {
            if (kind !== this.kind) {
                this.kind = kind;
                return this.load(0);
            }
        },

        search() {
            this.query = this.searchInput.trim();
            return this.load(0);
        },

        clearSearch() {
            this.searchInput = '';
            return this.search();
        },

        async readFeed(schoolId, url, retryAfterPause = true) {
            const generation = this.listGeneration;
            const isStory = this.kind === 'STORY';
            const startedAt = performance.now();
            const wallStartedAt = Date.now();
            const data = await SchoolApi.request(schoolId, 'GET', url, undefined, accessMessages);
            const receivedAt = performance.now();
            const wallReceivedAt = Date.now();
            if (isStory && clocksDiverged(wallReceivedAt - wallStartedAt, receivedAt - startedAt)) {
                if (retryAfterPause && generation === this.listGeneration) {
                    return this.readFeed(schoolId, url, false);
                }
                throw new Error('Story feed request interrupted by a clock pause');
            }
            const serverTime = Date.parse(data.serverTime);
            const clock = Number.isFinite(serverTime)
                ? { serverTime, startedAt, receivedAt, wallReceivedAt }
                : null;
            return { data, clock };
        },

        blockAccess(error) {
            this.schoolGeneration++;
            this.listGeneration++;
            clearTimeout(this.expiryTimer);
            this.closeStory();
            this.chooseVideo(null);
            this.$refs.withdrawDialog?.close();
            Object.assign(this, {
                blocked: true, items: [], availableRoles: null, draft: emptyDraft(), fieldErrors: {},
                pendingPublication: null, pendingWithdrawal: null, feedClock: null, hasNext: false,
                hasLoaded: false, loading: false, checkingExpiry: false, retryPage: null, busy: null,
                error: SchoolApi.messageOf(error), notice: ''
            });
        },

        async load(page, recheck = false) {
            if (!this.schoolId) {
                return;
            }
            const request = ++this.listGeneration;
            const schoolId = this.schoolId;
            const endpoint = this.endpoint();
            const params = new URLSearchParams({ kind: this.kind, page });
            if (this.query) {
                params.set('q', this.query);
            }
            let fallback = recheck ? {
                data: { items: this.items, page: this.page, hasNext: this.hasNext },
                clock: this.feedClock
            } : null;
            this.loading = !recheck;
            this.checkingExpiry = recheck;
            this.retryPage = null;
            this.error = '';
            if (!recheck) {
                this.closeStory();
                this.items = [];
                this.feedClock = null;
                clearTimeout(this.expiryTimer);
            }
            try {
                const url = `${endpoint}?${params}`;
                let [feed, roles] = await Promise.all([
                    this.readFeed(schoolId, url),
                    publisher && this.availableRoles === null
                        ? SchoolApi.request(schoolId, 'GET', `${endpoint}/audiences`, undefined, accessMessages)
                        : this.availableRoles
                ]);
                if (request !== this.listGeneration) {
                    return;
                }
                this.availableRoles = roles;
                const pauseAfterRead = this.kind === 'STORY' && this.clockPaused(feed.clock);
                const uncertainExpiry = !recheck && this.kind === 'STORY' && this.hasUncertainExpiry(feed.data.items, feed.clock);
                if (pauseAfterRead || uncertainExpiry) {
                    fallback = pauseAfterRead ? null : feed;
                    feed = await this.readFeed(schoolId, url);
                    if (request !== this.listGeneration) {
                        return;
                    }
                }
                if (page > 0 && feed.data.items.length === 0) {
                    return this.load(0);
                }
                this.blocked = false;
                this.showFeed(feed, recheck, fallback?.clock);
            } catch (error) {
                if (request === this.listGeneration) {
                    if (accessLost(error)) {
                        this.blockAccess(error);
                        return;
                    }
                    this.error = SchoolApi.messageOf(error);
                    this.retryPage = page;
                    const transient = error.status == null || error.status >= 500 || [408, 429].includes(error.status);
                    if (fallback && transient && !this.clockPaused(fallback.clock)) {
                        this.showFeed(fallback);
                    } else {
                        this.closeStory();
                        this.items = [];
                        this.feedClock = null;
                        clearTimeout(this.expiryTimer);
                    }
                }
            } finally {
                if (request === this.listGeneration) {
                    this.loading = false;
                    this.checkingExpiry = false;
                }
            }
        },

        showFeed({ data, clock }, recheck = false, priorClock = null) {
            const previousIds = new Set(recheck ? this.items.map(post => post.id) : []);
            if (clock && priorClock) {
                const elapsed = performance.now();
                const { earliest } = this.expiryBounds(priorClock, elapsed);
                clock.earliestAtReceipt = Math.max(clock.serverTime, earliest - (elapsed - clock.receivedAt));
            }
            this.items = data.items;
            this.feedClock = clock;
            this.page = data.page;
            this.hasNext = data.hasNext;
            this.hasLoaded = true;
            if (this.kind === 'STORY' && clock) {
                const { earliest, latest } = this.expiryBounds(clock);
                // A fresh reply can preserve a displayed story during its remaining timing uncertainty.
                clock.confirmed = new Set(data.items.filter(post => {
                    const expiry = Date.parse(post.expiresAt);
                    return previousIds.has(post.id) && earliest < expiry && expiry <= latest;
                }).map(post => post.id));
                this.pruneAndScheduleStories(latest, earliest);
            }
        },

        validateDraft() {
            const errors = {};
            const title = this.draft.title.trim();
            const body = this.draft.body.trim();
            const video = this.draft.kind === 'STORY' && this.videoFile;
            if (video && this.videoProblem()) errors.video = this.videoProblem();
            if ((!video && !title) || title.length > 120) {
                errors.title = 'عنوان را در ۱ تا ۱۲۰ نویسه وارد کنید.';
            }
            if ((!video && !body) || body.length > this.bodyLimit) {
                errors.body = 'متن را در ۱ تا ' + Calendar.digits(this.bodyLimit) + ' نویسه وارد کنید.';
            }
            if (!this.draft.audience) {
                errors.audience = 'گیرندگان پیام را انتخاب کنید.';
            } else if (this.draft.audience === 'ROLES' && !this.draft.roleCodes.length) {
                errors.roleCodes = 'دست‌کم یک نقش گیرنده را انتخاب کنید.';
            }
            return errors;
        },

        focusField(field) {
            if (Object.hasOwn(fieldTargets, field)) {
                this.$nextTick(() => this.$root.querySelector(fieldTargets[field])?.focus());
            }
        },

        focusPublishError() {
            this.$nextTick(() => {
                if (!this.$refs.composer.open || !this.error) return;
                this.$refs.composer.scrollTop = 0;
                this.$refs.publishError.focus({ preventScroll: true });
            });
        },

        async publishPost() {
            if (composer && (this.schoolId !== this.$store.nav.selectedSchoolId ||
                    !this.$store.nav.permissions.includes('SCHOOL_POST_MANAGE'))) return;
            if (!this.canCompose || this.busy !== null || this.confirmDiscard) {
                return;
            }
            this.notice = '';
            this.error = '';
            this.fieldErrors = this.validateDraft();
            const firstError = Object.keys(this.fieldErrors)[0];
            if (firstError) {
                this.error = 'پیام منتشر نشد. موارد مشخص‌شده در فرم را بررسی کنید.';
                this.focusField(firstError);
                return;
            }
            const generation = this.schoolGeneration;
            const payload = {
                kind: this.draft.kind,
                title: this.draft.title.trim(),
                body: this.draft.body.trim(),
                audience: this.draft.audience,
                roleCodes: this.draft.audience === 'ROLES' ? [...this.draft.roleCodes].sort() : []
            };
            const content = JSON.stringify(payload);
            const video = payload.kind === 'STORY' ? this.videoFile : null;
            if (this.pendingPublication?.content !== content || this.pendingPublication?.video !== video) {
                const parts = crypto.getRandomValues(new Uint32Array(4));
                const requestId = Array.from(parts, part => part.toString(16).padStart(8, '0')).join('');
                this.pendingPublication = { content, requestId, video };
            }
            this.busy = 'publish';
            try {
                const post = { ...payload, requestId: this.pendingPublication.requestId };
                let body = post;
                if (video) {
                    body = new FormData();
                    body.append('post', new Blob([JSON.stringify(post)], { type: 'application/json' }));
                    body.append('video', video);
                }
                await SchoolApi.request(this.schoolId, 'POST', this.endpoint(), body, accessMessages);
                if (generation === this.schoolGeneration) {
                    this.pendingPublication = null;
                    this.chooseVideo(null);
                    this.draft = { ...emptyDraft(), kind: payload.kind };
                    this.kind = payload.kind;
                    this.searchInput = '';
                    this.query = '';
                    if (composer) {
                        this.$refs.composer.close();
                        this.$dispatch('story-published', { id: this.schoolId });
                        return;
                    }
                    this.notice = payload.kind === 'STORY' ? 'استوری منتشر شد.' : 'اطلاعیه منتشر شد.';
                    await this.load(0);
                }
            } catch (error) {
                if (generation === this.schoolGeneration) {
                    if (postNotFound(error)) {
                        this.pendingPublication = null;
                        this.error = 'انتشار قبلی برداشته شده یا به پایان رسیده است. برای انتشار دوباره، دکمهٔ انتشار را بزنید.';
                        if (composer) this.focusPublishError();
                        return;
                    }
                    if (accessLost(error)) {
                        this.blockAccess(error);
                        if (composer) this.focusPublishError();
                        return;
                    }
                    this.error = SchoolApi.messageOf(error);
                    if (Object.hasOwn(fieldTargets, error.field) && (!composer || error.field !== 'kind')) {
                        this.fieldErrors = { [error.field]: this.error };
                        this.focusField(error.field);
                    } else if (composer) {
                        if (error.status == null || error.status >= 500) {
                            this.error = 'انتشار استوری تأیید نشد. بدون بستن این پنجره دوباره «انتشار استوری» را بزنید.';
                        }
                        this.focusPublishError();
                    }
                }
            } finally {
                if (generation === this.schoolGeneration) {
                    this.busy = null;
                }
            }
        },

        askToWithdraw(post) {
            this.pendingWithdrawal = post;
            this.$refs.withdrawDialog.showModal();
            this.$refs.cancelWithdrawal.focus();
        },

        async withdrawPost() {
            if (!this.pendingWithdrawal || this.busy !== null) {
                return;
            }
            const generation = this.schoolGeneration;
            const { id } = this.pendingWithdrawal;
            this.notice = '';
            this.error = '';
            this.busy = 'withdraw';
            try {
                await SchoolApi.request(this.schoolId, 'DELETE', `${this.endpoint()}/${id}`, undefined, accessMessages);
                if (generation === this.schoolGeneration) {
                    this.$refs.withdrawDialog.close();
                    this.notice = 'پیام از فهرست برداشته شد.';
                    await this.load(this.page);
                    if (generation === this.schoolGeneration) {
                        this.$refs.searchInput?.focus();
                    }
                }
            } catch (error) {
                if (generation === this.schoolGeneration) {
                    if (postNotFound(error)) {
                        this.$refs.withdrawDialog.close();
                        this.notice = 'این پیام دیگر در فهرست نیست.';
                        await this.load(this.page);
                    } else if (accessLost(error)) {
                        this.blockAccess(error);
                    } else {
                        this.$refs.withdrawDialog.close();
                        this.error = SchoolApi.messageOf(error);
                    }
                }
            } finally {
                if (generation === this.schoolGeneration) {
                    this.busy = null;
                }
            }
        },

        expiryBounds(clock, elapsed = performance.now()) {
            // The server sampled its clock between this request's start and receipt.
            const earliest = (clock.earliestAtReceipt ?? clock.serverTime) + (elapsed - clock.receivedAt);
            return {
                earliest,
                latest: Math.max(earliest, clock.serverTime + (elapsed - clock.startedAt))
            };
        },

        clockPaused(clock) {
            // Clock jumps trigger a fresh read. Local wall time never establishes expiry.
            return clock && clocksDiverged(Date.now() - clock.wallReceivedAt, performance.now() - clock.receivedAt);
        },

        refreshStoriesOnResume() {
            if (document.hidden) {
                this.$refs.player?.pause();
                return;
            }
            if (this.kind !== 'STORY' || !this.schoolId || this.blocked) {
                return;
            }
            if (this.clockPaused(this.feedClock)) {
                return this.load(this.page);
            }
            if (this.feedClock) {
                this.pruneAndScheduleStories(this.expiryBounds(this.feedClock).earliest);
            }
            if (!this.loading && !this.checkingExpiry) {
                return this.load(this.page, Boolean(this.feedClock));
            }
        },

        hasUncertainExpiry(items, clock) {
            if (!clock) {
                return false;
            }
            const { earliest, latest } = this.expiryBounds(clock);
            return items.some(post => {
                const expiry = Date.parse(post.expiresAt);
                return !clock.confirmed?.has(post.id) && earliest < expiry && expiry <= latest;
            });
        },

        removeExpiredStories() {
            if (this.kind !== 'STORY' || !this.feedClock) {
                return;
            }
            if (this.clockPaused(this.feedClock)) {
                return this.load(this.page);
            }
            const { earliest, latest } = this.expiryBounds(this.feedClock);
            if (this.checkingExpiry || this.hasUncertainExpiry(this.items, this.feedClock)) {
                this.pruneAndScheduleStories(earliest);
                if (!this.checkingExpiry) {
                    return this.load(this.page, true);
                }
                return;
            }
            this.pruneAndScheduleStories(latest, earliest);
        },

        pruneAndScheduleStories(now, confirmedNow = now) {
            clearTimeout(this.expiryTimer);
            let nextDelay = Infinity;
            this.items = this.items.filter((post) => {
                const expiry = Date.parse(post.expiresAt);
                const delay = expiry - (this.feedClock?.confirmed?.has(post.id) ? confirmedNow : now);
                if (delay <= 0) {
                    return false;
                }
                if (Number.isFinite(delay)) {
                    nextDelay = Math.min(delay, nextDelay);
                }
                return true;
            });
            if (this.activeStory && this.storyIndex < 0) this.closeStory();
            if (Number.isFinite(nextDelay)) {
                this.expiryTimer = setTimeout(() => this.removeExpiredStories(), Math.min(nextDelay, clockCheckInterval));
            }
        },

        dateLabel(value) {
            if (!value) {
                return '';
            }
            const time = new Date(value);
            const hours = String(time.getHours()).padStart(2, '0');
            const minutes = String(time.getMinutes()).padStart(2, '0');
            return Calendar.formatDate(time) + '، ' + Calendar.digits(hours + ':' + minutes);
        },

        audienceLabel(post) {
            if (post.audience === 'ALL') {
                return 'همهٔ اعضای مدرسه';
            }
            return post.roleCodes.map((code) =>
                this.availableRoles?.find((role) => role.code === code)?.displayName || 'نقش حذف‌شده'
            ).join('، ');
        }
    }));
});
