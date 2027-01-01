{
    const saved = localStorage.getItem('workspaceTheme');
    document.documentElement.dataset.theme = saved === 'light' || saved === 'dark'
        ? saved : (window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
}

function mobileDestinations(role, links) {
    const preferred = {
        SCHOOL_ADMIN: ['/approval-queue', '/students', '/finance'],
        TEACHER: ['/homework', '/attendance', '/exams'],
        FINANCE_ADMIN: ['/finance', '/surveys', '/expenses'],
        STUDENT: ['/my-homework', '/my-grades', '/my-exams'],
        PARENT: ['/my-homework', '/my-grades', '/my-invoices']
    };
    const labels = {
        '/dashboard': 'پیشخوان', '/students': 'دانش‌آموزان', '/expenses': 'هزینه‌ها', '/exams': 'آزمون‌ها', '/my-homework': 'تکالیف', '/homework': 'تکالیف',
        '/attendance': 'حضور و غیاب', '/my-grades': 'کارنامه', '/my-exams': 'آزمون‌ها',
        '/my-invoices': 'شهریه فرزند', '/surveys': 'نظرسنجی', '/approval-queue': 'صف تأیید',
        '/finance': role === 'FINANCE_ADMIN' ? 'شهریه' : 'امور مالی'
    };
    const available = new Map(links.map(link => [link.pathname, link]));
    const paths = new Set(['/dashboard', ...(Object.hasOwn(preferred, role) ? preferred[role] : []), ...available.keys()]);
    return [...paths].filter(path => available.has(path)).slice(0, 4).map(path => {
        const link = available.get(path);
        const title = link.querySelector('span').textContent.trim();
        return { path, title, label: labels[path] || title, href: link.href, icon: link.querySelector('svg') };
    });
}

document.addEventListener('alpine:init', () => {
    // نقشِ انتخاب‌شده برای بخش‌هایی خارج از navbar (کارت‌های «دسترسی سریع»
    // پیشخوان) - منبع حقیقت همچنان state خودِ سوییچر است و این store فقط
    // آینه‌ی آن است.
    Alpine.store('nav', {
        selectedRole: '',
        dark: document.documentElement.dataset.theme === 'dark',
        wardId: null,
        wardSchoolId: null,
        schoolName: '',
        // مدرسه‌ی انتخاب‌شده (پیشخوان سالِ جاریِ همان مدرسه را نشان می‌دهد)
        selectedSchoolId: null,
        // Permissionهای نقشِ انتخاب‌شده در مدرسه‌ی انتخاب‌شده (برای نمایشِ لینک به نقش‌های سفارشی)
        permissions: [],
        pending: 0,
        pendingError: false
    });

    // سوییچر مدرسه/نقش (Open Question 2 - حل‌شده): انتخاب فقط client-side
    // است و در localStorage می‌ماند؛ نقش صرفاً نمایشی است (backend همه‌ی
    // نقش‌های فعال را چک می‌کند - CLAUDE.md بند ۱۱ سؤال ۲).
    // Resolve links before navigation so opening in another tab retains the displayed school.
    Alpine.directive('school-link', (element, { expression }, { effect }) => {
        const original = element.getAttribute('href');
        effect(() => {
            const nav = Alpine.store('nav');
            const id = expression || nav.selectedSchoolId;
            const url = new URL(original, window.location.origin);
            if (id) url.searchParams.set('school', id);
            if (url.pathname === '/my-grades' && !url.searchParams.has('student') &&
                    nav.selectedRole === 'PARENT' && nav.wardId && nav.wardSchoolId === Number(id)) {
                url.searchParams.set('student', nav.wardId);
            }
            element.setAttribute('href', url.pathname + url.search + url.hash);
        });
    });

    Alpine.store('profilePhone', { saved: '', submitting: false });

    Alpine.data('phoneNumberField', (panel = false) => ({
        photo: '',
        opener: null,
        openProfile(trigger) {
            if (this.submitting) return;
            this.opener = trigger;
            this.errorMessage = this.successMessage = '';
            this.phoneNumber = this.$store.profilePhone.saved;
            this.$refs.profile.showModal();
        },
        previewPhoto(file) {
            if (this.photo) URL.revokeObjectURL(this.photo);
            this.photo = file && ['image/jpeg', 'image/png', 'image/webp'].includes(file.type)
                ? URL.createObjectURL(file) : '';
        },
        closeProfile() {
            this.previewPhoto(null);
            this.$refs.photoFile.value = '';
            this.opener?.focus({ preventScroll: true });
            this.opener = null;
        },
        phoneNumber: '',
        get submitting() {
            return this.$store.profilePhone.submitting;
        },
        syncSavedPhone(previous) {
            // A separate edit in the dashboard form is still a draft.
            if (this.phoneNumber === previous) this.phoneNumber = this.$store.profilePhone.saved;
            this.successMessage = this.errorMessage = '';
        },
        errorMessage: '',
        successMessage: '',

        csrfToken() {
            const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
            return match ? decodeURIComponent(match[1]) : '';
        },

        normalizeDigits(value) {
            return value
                .replace(/[۰-۹]/g, digit => String(digit.charCodeAt(0) - 0x06F0))
                .replace(/[٠-٩]/g, digit => String(digit.charCodeAt(0) - 0x0660))
                .trim();
        },

        async save() {
            if (this.submitting) return;
            const account = this.$store.profilePhone;
            account.submitting = true;
            const draft = this.phoneNumber;
            this.errorMessage = '';
            this.successMessage = '';
            try {
                const canonicalPhoneNumber = this.normalizeDigits(draft);
                const response = await fetch('/api/me/phone', {
                    method: 'PUT',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-XSRF-TOKEN': this.csrfToken()
                    },
                    body: JSON.stringify({ phoneNumber: canonicalPhoneNumber })
                });
                if (!response.ok) {
                    try {
                        const body = await response.json();
                        this.errorMessage = body.detail || body.title || 'خطایی رخ داد.';
                    } catch (e) {
                        this.errorMessage = 'خطایی رخ داد. (' + response.status + ')';
                    }
                    return;
                }
                const previous = account.saved;
                account.saved = canonicalPhoneNumber;
                if (this.phoneNumber === draft) {
                    this.phoneNumber = canonicalPhoneNumber;
                    this.successMessage = 'شماره تلفن ذخیره شد.';
                }
                if (panel) this.$dispatch('phone-updated', previous);
            } catch (e) {
                this.errorMessage = 'ارتباط با سرور برقرار نشد.';
            } finally {
                account.submitting = false;
            }
        }
    }));

    Alpine.data('schoolNavbar', (schoolRoles, rolePermissions) => ({
        pages: [],
        position: -1,
        edited: false,
        swipe: null,
        get pending() {
            return Alpine.store('nav').pending;
        },
        approvalRequest: 0,
        setPending({ schoolId, count }) {
            if (schoolId !== this.selectedSchoolId || !this.permissions.includes('APPROVAL_QUEUE_MANAGE')) return;
            // The live queue supersedes any count request started before the decision.
            this.approvalRequest++;
            const nav = Alpine.store('nav');
            nav.pendingError = false;
            nav.pending = count;
        },
        async refreshPending() {
            const request = ++this.approvalRequest;
            const nav = Alpine.store('nav');
            nav.pending = 0;
            nav.pendingError = false;
            const id = this.selectedSchoolId;
            if (!id || !this.permissions.includes('APPROVAL_QUEUE_MANAGE')) return;
            try {
                const response = await fetch('/api/admin/schools/' + id + '/homework-approvals/count',
                    { headers: { 'X-School-ID': id } });
                if (!response.ok) {
                    if (request === this.approvalRequest && ![401, 403].includes(response.status)) nav.pendingError = true;
                    return;
                }
                const count = await response.json();
                if (request !== this.approvalRequest) return;
                if (Number.isInteger(count) && count >= 0) nav.pending = count;
                else nav.pendingError = true;
            } catch {
                if (request === this.approvalRequest) nav.pendingError = true;
            }
        },
        updateMobileLinks(role, schoolId, permissions) {
            // Wait for both x-show and x-school-link, even inside collapsed groups.
            this.$nextTick(() => {
                const links = [...this.$root.querySelectorAll('.app-sidebar .menu-list a[x-school-link]')]
                    .filter(link => link.style.display !== 'none');
                this.pages = mobileDestinations(role, links);
                this.position = this.pages.findIndex(page => page.path === location.pathname);
            });
        },
        trackEdit(event) {
            // Temporary dialogs already block swipes while open. Leave page drafts intact.
            if (!event.target.closest('[data-swipe-dirty], dialog.edu-dialog')) this.edited = true;
        },
        swipeBlocked() {
            return this.desktop || this.menuOpen || this.edited ||
                Boolean(document.querySelector('[data-swipe-dirty="true"],dialog[open],.modal.is-active'));
        },
        beginSwipe(event) {
            this.swipe = null;
            if (this.swipeBlocked() || event.touches.length !== 1 ||
                !event.target.closest('main, #main-content') ||
                event.target.closest('a,button,input,textarea,select,form,table,[contenteditable],.modal,.dashboard-stories,video')) return;
            for (let el = event.target; el && el !== document.body; el = el.parentElement) {
                if (el.scrollWidth > el.clientWidth && /auto|scroll/.test(getComputedStyle(el).overflowX)) return;
            }
            this.swipe = event.touches[0];
        },
        endSwipe(event) {
            const start = this.swipe;
            this.swipe = null;
            if (!start || this.swipeBlocked() || this.position < 0 || window.getSelection()?.toString()) return;
            const dx = event.changedTouches[0].clientX - start.clientX;
            const dy = event.changedTouches[0].clientY - start.clientY;
            if (Math.abs(dx) < 70 || Math.abs(dx) < 2 * Math.abs(dy)) return;
            const step = Math.sign(dx) * (document.documentElement.dir === 'rtl' ? 1 : -1);
            const next = this.pages[this.position + step];
            if (next) location.assign(next.href);
        },
        menuOpen: false,
        menuOpener: null,
        toggleMenu(trigger) {
            if (!this.menuOpen) this.menuOpener = trigger;
            this.menuOpen = !this.menuOpen;
        },
        syncMenuFocus(open) {
            const drawer = this.$refs.drawer;
            if (open) {
                this.$nextTick(() => {
                    if (this.menuOpen) window.ModalFocus.focusFirst(drawer, drawer.querySelector('.app-sidebar-close'));
                });
            } else {
                const opener = this.menuOpener;
                this.menuOpener = null;
                if (!this.desktop) window.ModalFocus.restore(opener, this.$root.querySelector('.navbar-burger'));
                else {
                    // A breakpoint can hide the focused school, role or close control before matchMedia fires.
                    this.$nextTick(() => {
                        if (!this.desktop || this.menuOpen) return;
                        const active = document.activeElement;
                        if (active === document.body || (drawer.contains(active) && !active.getClientRects().length)) {
                            window.ModalFocus.focusFirst(drawer, drawer.querySelector('a[aria-current="page"]'));
                        }
                    });
                }
            }
        },
        schoolOpen: false,
        roleOpen: false,
        dark: document.documentElement.dataset.theme === 'dark',
        toggleTheme() {
            this.setTheme(!this.dark);
        },
        setTheme(dark) {
            this.dark = dark;
            Alpine.store('nav').dark = dark;
            document.documentElement.dataset.theme = this.dark ? 'dark' : 'light';
            localStorage.setItem('workspaceTheme', document.documentElement.dataset.theme);
        },
        selectedSchoolId: null,
        selectedRole: '',
        schoolRoles,
        rolePermissions: rolePermissions || {},
        // Permissionهای نقشِ انتخاب‌شده؛ سایدبار با آن لینکِ مدیریتی را به نقشِ سفارشی هم نشان می‌دهد
        permissions: [],
        openGroups: {},
        desktop: false,
        unreadNotifications: 0,
        notificationRequest: 0,
        onNotificationsPage: window.location.pathname === '/notifications',
        init() {
            const ids = Object.keys(this.schoolRoles).map(Number);
            // ?school=<id> (لینک‌های فرزندانِ پیشخوان) بر مقدار ذخیره‌شده مقدم است و
            // فقط اگر عضویتِ کاربر باشد پذیرفته می‌شود؛ چون در خودِ URL است، با
            // کلیک میانی/«باز کردن در تب جدید» هم کار می‌کند. navbar قبل از
            // کامپوننت صفحه init می‌شود، پس صفحه همین مدرسه را از localStorage می‌خواند.
            const rawSchool = new URLSearchParams(window.location.search).get('school') || '';
            const urlId = /^\d+$/.test(rawSchool) ? parseInt(rawSchool, 10) : NaN;
            const savedId = ids.includes(urlId) ? urlId : parseInt(localStorage.getItem('selectedSchoolId') || '', 10);
            this.selectedSchoolId = ids.includes(savedId) ? savedId : (ids.length ? ids[0] : null);
            const roles = this.selectedSchoolId ? this.schoolRoles[this.selectedSchoolId] : [];
            const savedRole = localStorage.getItem('selectedRole') || '';
            this.selectedRole = roles.includes(savedRole) ? savedRole : (roles.length ? roles[0] : '');
            // انتخابِ پیش‌فرضِ حل‌شده هم باید ذخیره شود، نه فقط کلیک کاربر:
            // وگرنه ادمینِ تک‌مدرسه‌ای که هرگز دراپ‌داون را باز نکرده، در
            // /people پیام «مدرسه انتخاب کنید» می‌گیرد در حالی که navbar
            // همان مدرسه را انتخاب‌شده نشان می‌دهد. (navbar در ترتیب سند
            // قبل از کامپوننت صفحه init می‌شود، پس صفحه مقدار را می‌بیند.)
            if (this.selectedSchoolId !== null) {
                localStorage.setItem('selectedSchoolId', this.selectedSchoolId);
            }
            if (this.selectedRole) {
                localStorage.setItem('selectedRole', this.selectedRole);
            }
            try {
                this.openGroups = JSON.parse(localStorage.getItem('sidebarOpenGroups') || '{}') || {};
            } catch (e) {
                this.openGroups = {};
            }
            this.syncStore();
            this.markCurrentPage();
            const desktopMedia = window.matchMedia('(min-width: 768px)');
            this.desktop = desktopMedia.matches;
            this.refreshUnreadNotifications();
            // موبایل: کشوی منو صفحه را قفل می‌کند (Bulma .is-clipped) و با
            // رسیدن به عرض دسکتاپ بسته می‌شود تا قفل جا نماند.
            this.$watch('menuOpen', (open) => {
                document.documentElement.classList.toggle('is-clipped', open);
                this.syncMenuFocus(open);
            });
            desktopMedia.addEventListener('change', (event) => {
                this.desktop = event.matches;
                if (event.matches) {
                    this.menuOpen = false;
                }
            });
        },
        syncStore() {
            const schoolPermissions = this.rolePermissions[this.selectedSchoolId] || {};
            this.permissions = schoolPermissions[this.selectedRole] || [];
            this.refreshPending();
            Alpine.store('nav').schoolName = this.$root.querySelector('[data-school-name="' + this.selectedSchoolId + '"]')?.textContent.trim() || '';
            Alpine.store('nav').selectedRole = this.selectedRole;
            Alpine.store('nav').selectedSchoolId = this.selectedSchoolId;
            Alpine.store('nav').permissions = this.permissions;
        },
        formatCount(count) {
            return new Intl.NumberFormat(document.documentElement.lang || 'fa').format(count);
        },
        notificationLabel() {
            return this.unreadNotifications > 0
                ? 'اعلان‌ها، ' + this.formatCount(this.unreadNotifications) + ' خوانده‌نشده'
                : 'اعلان‌ها';
        },
        setUnreadNotifications({ schoolId, count }) {
            if (schoolId === this.selectedSchoolId) {
                this.notificationRequest++;
                this.unreadNotifications = count;
            }
        },
        onInboxUpdated({ schoolId }) {
            if (schoolId === this.selectedSchoolId) return this.refreshUnreadNotifications(true);
        },
        async refreshUnreadNotifications(preserveCount = false) {
            if (!preserveCount) this.unreadNotifications = 0;
            const request = ++this.notificationRequest;
            const schoolId = this.selectedSchoolId;
            if (!schoolId || this.onNotificationsPage) {
                return;
            }
            try {
                const response = await fetch(`/api/me/schools/${schoolId}/notifications?size=1`);
                if (response.ok) {
                    const result = await response.json();
                    if (request === this.notificationRequest) {
                        this.setUnreadNotifications({ schoolId, count: result.unreadCount });
                    }
                }
            } catch (error) {
                // Navigation remains available when the count cannot load.
            }
        },
        isGroupOpen(index) {
            return this.openGroups[index] ?? this.desktop;
        },
        toggleGroup(index) {
            this.openGroups = { ...this.openGroups, [index]: !this.isGroupOpen(index) };
            try {
                localStorage.setItem('sidebarOpenGroups', JSON.stringify(this.openGroups));
            } catch (e) {
                // حالت خصوصی/مسدود: فقط حالتِ همین صفحه می‌ماند.
            }
        },
        // صفحه‌ی جاری در سایدبار: aria-current + is-active (Bulma .menu-list).
        // سمت سرور مسیر جاری را نمی‌داند، پس از location می‌خوانیم؛ لینک‌ها
        // همه‌ی صفحه‌های مدیریتی را پوشش می‌دهند و مسیرها تخت‌اند.
        markCurrentPage() {
            const path = window.location.pathname;
            this.$root.querySelectorAll('.app-sidebar .menu-list a[href]').forEach((link) => {
                const current = link.pathname === path;
                link.classList.toggle('is-active', current);
                if (current) {
                    link.setAttribute('aria-current', 'page');
                    // گروهِ صفحه‌ی جاری باز می‌ماند تا کاربر جایش را گم نکند.
                    const group = link.closest('[data-group]');
                    if (group) {
                        this.openGroups = { ...this.openGroups, [group.dataset.group]: true };
                    }
                } else {
                    link.removeAttribute('aria-current');
                }
            });
        },
        keepCurrentPage(event, index) {
            if (index === this.position && event.button === 0 &&
                !event.ctrlKey && !event.metaKey && !event.shiftKey && !event.altKey) {
                event.preventDefault();
            }
        },
        discardRequest: null,
        askDiscard(request) {
            this.discardRequest = request;
            this.$nextTick(() => window.ModalFocus.focusFirst(this.$refs.discardDialog));
        },
        closeDiscard(accepted) {
            const request = this.discardRequest;
            if (!request) return;
            this.discardRequest = null;
            if (accepted) request.proceed();
            window.ModalFocus.restore(request.opener);
        },
        selectSchool(id) {
            this.schoolOpen = false;
            this.roleOpen = false;
            if (id === this.selectedSchoolId) return;
            if (this.$refs.discardDialog && document.querySelector('[data-swipe-dirty="true"]')) {
                const opener = this.menuOpen ? this.menuOpener : this.$root.querySelector('[aria-controls="app-school-menu"]');
                this.menuOpen = false;
                this.$nextTick(() => this.askDiscard({ opener, proceed: () => this.applySchool(id) }));
                return;
            }
            this.applySchool(id);
        },
        applySchool(id) {
            this.selectedSchoolId = id;
            const url = new URL(window.location.href);
            if (['/attendance', '/grades'].includes(url.pathname)) url.searchParams.delete('class');
            if (['/my-grades', '/my-invoices'].includes(url.pathname)) url.searchParams.delete('student');
            if (url.searchParams.has('school') || url.href !== window.location.href) {
                url.searchParams.set('school', id);
                window.history.replaceState(window.history.state, '', url);
            }
            localStorage.setItem('selectedSchoolId', id);
            const roles = this.schoolRoles[id] || [];
            if (!roles.includes(this.selectedRole)) {
                this.selectedRole = roles[0] || '';
                localStorage.setItem('selectedRole', this.selectedRole);
            }
            // نقشِ همنامِ مدرسه‌ی دیگر (نقش سفارشی) Permissionهای دیگری دارد
            this.syncStore();
            this.refreshUnreadNotifications();
            // صفحه‌های مدیریتی (مثلاً /people) با گوش‌دادن به این رویداد
            // داده‌ی خودشان را برای مدرسه‌ی تازه‌انتخاب‌شده دوباره می‌گیرند.
            window.dispatchEvent(new CustomEvent('school-changed', { detail: { id } }));
        },
        selectRole(role) {
            this.selectedRole = role;
            localStorage.setItem('selectedRole', role);
            this.syncStore();
            this.roleOpen = false;
        },
        csrfToken() {
            const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
            return match ? decodeURIComponent(match[1]) : '';
        },
        async logout() {
            try {
                await fetch('/api/auth/logout', { method: 'POST', headers: { 'X-XSRF-TOKEN': this.csrfToken() } });
            } finally {
                window.location.href = '/login';
            }
        }
    }));
});
