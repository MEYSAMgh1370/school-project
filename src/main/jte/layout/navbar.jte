@import com.example.roshdeandishe.web.model.NavCatalog
@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar
@param boolean guardEdits = false

<%-- سوییچر مدرسه/نقش (Open Question 2 - حل‌شده): انتخاب فقط client-side
     است و در localStorage می‌ماند؛ نقش صرفاً نمایشی است (backend همه‌ی
     نقش‌های فعال را چک می‌کند - CLAUDE.md بند ۱۱ سؤال ۲). کاربر بدون
     عضویت (فرد B2C آینده) دراپ‌داون مدرسه را اصلاً نمی‌بیند. منطق در
     static/js/navbar.js (قاعده‌ی جانمایی کد ۲۰۲۶-۰۷-۰۵: fetch/regex در
     فایل استاتیک، نه inline).
     لینک‌های صفحه‌ها در سایدبار (aside.app-sidebar) زندگی می‌کنند و از منبع
     واحدِ NavCatalog رندر می‌شوند (کارت‌های «دسترسی سریع» پیشخوان هم از
     همان) - هر صفحه‌ی مدیریتی جدید باید لینکش را در NavCatalog به گروه
     مناسب اضافه کند، نه اینجا (UX_ROADMAP.md §2: هیچ URL یتیمی وجود ندارد). نمایش لینک (و برچسبِ
     گروه) می‌تواند تابع نقشِ انتخاب‌شده باشد (فقط نمایش - کنترل دسترسی
     همیشه سمت سرور می‌ماند). نوار بالا سوییچر مدرسه/نقش، سال جاری، اعلان‌ها و منوی کاربر
     را دارد. wrapper با display: contents است تا nav و aside هر دو زیر
     همان x-data (selectedRole) باشند بی‌آنکه لایوت را تغییر دهد؛ چیدمانِ
     سایدبار در app.css («Sidebar layout»). هر گروه آکاردئون است: دکمه‌ی
     سرگروه (aria-expanded) لینک‌هایش را باز/بسته می‌کند؛ وضعیت در
     localStorage می‌ماند و گروهِ صفحه‌ی جاری همیشه باز است (navbar.js). --%>
<div class="app-shell-nav" data-week-starts="${navbar.weekStartsJson()}"
     x-data="schoolNavbar({@for(var school : navbar.schools())${school.id()}: [@for(var role : school.roles())'${role}',@endfor],@endfor}, {@for(var school : navbar.schools())${school.id()}: {@for(var role : school.roles())'${role}': [@for(var code : school.rolePermissions().getOrDefault(role, java.util.List.of()))'${code}',@endfor],@endfor},@endfor})"
     @keydown.escape.window="schoolOpen = false; roleOpen = false; menuOpen = false"
     x-effect="updateMobileLinks(selectedRole, selectedSchoolId, permissions, $store.nav.wardId)"
     @touchcancel.window="swipe = null" @touchstart.window.passive="beginSwipe($event)" @touchend.window.passive="endSwipe($event)"
     @input.window="trackEdit($event)" @change.window="trackEdit($event)"
     @workspace-theme.window="setTheme($event.detail)"
     @approval-retry.window="refreshPending()"
     @approval-count.window="setPending($event.detail)"
     @inbox-updated.window="onInboxUpdated($event.detail)"
     @notifications-count.window="setUnreadNotifications($event.detail)">
    <nav class="app-topbar" aria-label="ناوبری اصلی">
        <div class="app-topbar-inner">
            <div class="app-topbar-brand">
                <button type="button" class="navbar-burger" :class="{ 'is-active': menuOpen }"
                        aria-label="منو" aria-controls="app-sidebar" :aria-expanded="menuOpen" @click="toggleMenu($event.currentTarget)">
                    <span aria-hidden="true"></span>
                    <span aria-hidden="true"></span>
                    <span aria-hidden="true"></span>
                    <span aria-hidden="true"></span>
                </button>
                <a class="app-topbar-home" href="/dashboard" x-school-link aria-label="پیشخوان رشدِاندیشه">
                    @template.layout.icon(name = "school", size = 24)
                </a>
            </div>

            @if(!navbar.schools().isEmpty())
                <div class="app-topbar-context">
                    <div class="app-topbar-menu" @click.outside="schoolOpen = false">
                        <button type="button" class="app-topbar-control"
                                aria-controls="app-school-menu" :aria-expanded="schoolOpen"
                                @click="schoolOpen = !schoolOpen; roleOpen = false">
                            <span class="is-sr-only">انتخاب مدرسه: </span>
                            @template.layout.icon(name = "class", size = 16)
                            @for(var school : navbar.schools())
                                <span class="app-topbar-label" data-school-name="${school.id()}" x-cloak x-show="selectedSchoolId === ${school.id()}">${school.name()}</span>
                            @endfor
                            <span class="app-topbar-chevron" aria-hidden="true"></span>
                        </button>
                        <div id="app-school-menu" class="app-topbar-dropdown" x-cloak x-show="schoolOpen">
                            @for(var school : navbar.schools())
                                <button type="button" class="app-sidebar-account-item" @click="selectSchool(${school.id()})">
                                    <span x-show="selectedSchoolId === ${school.id()}" aria-hidden="true">✓</span>
                                    ${school.name()}
                                </button>
                            @endfor
                        </div>
                    </div>
                    @for(var school : navbar.schools())
                        @if(school.currentYear() != null)
                            <span class="app-year-tag" x-cloak x-show="selectedSchoolId === ${school.id()}" title="سال تحصیلی جاری">
                                @template.layout.icon(name = "calendar", size = 16)
                                سال <bdi dir="ltr">${school.currentYearDisplay()}</bdi>
                            </span>
                        @endif
                    @endfor
                    <div class="app-topbar-menu" @click.outside="roleOpen = false">
                        <button type="button" class="app-topbar-control app-topbar-role"
                                aria-controls="app-role-menu" :aria-expanded="roleOpen"
                                @click="roleOpen = !roleOpen; schoolOpen = false">
                            <span class="is-sr-only">انتخاب نقش: </span>
                            @template.layout.icon(name = "people", size = 16)
                            @for(var school : navbar.schools())
                                @for(var role : school.roles())
                                    <span class="app-topbar-label" x-cloak
                                          x-show="selectedSchoolId === ${school.id()} && selectedRole === '${role}'">${navbar.roleLabel(school.id(), role)}</span>
                                @endfor
                            @endfor
                            <span class="app-topbar-chevron" aria-hidden="true"></span>
                        </button>
                        <div id="app-role-menu" class="app-topbar-dropdown" x-cloak x-show="roleOpen">
                            @for(var school : navbar.schools())
                                @for(var role : school.roles())
                                    <button type="button" class="app-sidebar-account-item"
                                            x-show="selectedSchoolId === ${school.id()}" @click="selectRole('${role}')">
                                        <span x-show="selectedRole === '${role}'" aria-hidden="true">✓</span>
                                        ${navbar.roleLabel(school.id(), role)}
                                    </button>
                                @endfor
                            @endfor
                        </div>
                    </div>
                </div>
            @endif

            <div class="app-toolbar-actions">
                @for(var school : navbar.schools())
                    @if(school.slug() != null && !school.slug().isBlank())
                        <a class="app-portal-link" href="/s/${school.slug()}" x-cloak x-show="selectedSchoolId === ${school.id()}">
                            @template.layout.icon(name = "school", size = 16)
                            پرتال عمومی
                        </a>
                    @endif
                @endfor
                @if(!navbar.schools().isEmpty())
                    <a class="app-navbar-notifications" href="/notifications" x-school-link
                       aria-label="اعلان‌ها" :aria-label="notificationLabel()" aria-haspopup="dialog" aria-controls="inbox-panel"
                       @click="if (!$event.ctrlKey && !$event.metaKey && !$event.shiftKey && !$event.altKey) { $event.preventDefault(); $dispatch('show-inbox', $el); }"
                       :aria-current="onNotificationsPage ? 'page' : null">
                        @template.layout.icon(name = "bell", size = 19)
                        <span class="is-sr-only">اعلان‌ها</span>
                        <span class="tag is-primary is-light" aria-hidden="true" x-cloak
                              x-show="unreadNotifications > 0" x-text="formatCount(unreadNotifications)"></span>
                    </a>
                @endif
                <button type="button" class="app-theme-switch" @click="toggleTheme()"
                        :aria-label="dark ? 'تغییر به حالت روز' : 'تغییر به حالت شب'">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
                        <g x-show="dark"><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1 1m12 12 1 1M5 19l1-1M18 6l1-1"/></g>
                        <path x-show="!dark" d="M21 13A9 9 0 0 1 11 3a7 7 0 0 0 10 10Z"/>
                    </svg>
                </button>
                <div class="app-topbar-menu app-topbar-account">
                    <button type="button" class="app-topbar-control app-topbar-person" aria-controls="app-account-menu"
                            aria-label="منوی حساب کاربری ${navbar.fullName()}"
                            :disabled="$store.profilePhone.submitting" aria-haspopup="dialog"
                            @click="schoolOpen = false; roleOpen = false; $dispatch('show-profile', $el)">
                        <span class="app-topbar-avatar" aria-hidden="true">@template.layout.icon(name = "person", size = 16)</span>
                        <span class="app-topbar-label">${navbar.fullName()}<small>ویرایش پروفایل</small></span>
                        <span class="app-topbar-chevron" aria-hidden="true"></span>
                    </button>
                </div>
                <button type="button" class="app-theme-switch app-signout" aria-label="خروج" title="خروج" @click="logout">
                    @template.layout.icon(name = "logout", size = 20)
                </button>
            </div>
        </div>
    </nav>

    <aside class="app-sidebar menu" id="app-sidebar" x-ref="drawer"
           :role="menuOpen ? 'dialog' : null" :aria-modal="menuOpen ? 'true' : null"
           @keydown.tab="if (menuOpen) window.ModalFocus.trap($event, $el)"
           :class="{ 'is-open': menuOpen }" aria-label="صفحه‌های مدرسه">
        <div class="app-sidebar-header">
            <a class="app-sidebar-brand" href="/dashboard" x-school-link>رشدِاندیشه</a>
            <button type="button" class="delete app-sidebar-close" aria-label="بستن منو" @click="menuOpen = false"></button>
        </div>
        <ul class="menu-list">
            <li><a href="/dashboard" x-school-link>@template.layout.icon(name = "dashboard", size = 16)<span>پیشخوان اصلی</span></a></li>
            @if(navbar.platformAdmin())
                <%-- فقط برای مدیر پلتفرم (iam.platform_admins)؛ فقط نمایش - مجوز را API پلتفرم می‌سنجد --%>
                <li><a href="/platform/holidays" data-platform-link>تعطیلی‌های سراسری</a></li>
                <li><a href="/platform/question-reports" data-platform-link>گزارش‌های سؤال پلتفرم</a></li>
            @endif
        </ul>
        @if(!navbar.schools().isEmpty())
            @for(var group : NavCatalog.groups())
                <div x-cloak x-show="${group.visibleWhen("selectedRole", "permissions")}" data-group="${group.id()}">
                    <button type="button" class="app-sidebar-toggle" aria-controls="sidebar-group-${group.id()}-list"
                            :aria-expanded="isGroupOpen('${group.id()}')" @click="toggleGroup('${group.id()}')">
                        <span>${group.label()}</span>
                        <span class="app-sidebar-chevron" aria-hidden="true"></span>
                    </button>
                    <ul class="menu-list" id="sidebar-group-${group.id()}-list" x-show="isGroupOpen('${group.id()}')">
                        @for(var link : group.links())
                            <li><a href="${link.href()}" x-show="${link.visibleWhen("selectedRole", "permissions")}" x-school-link>@template.layout.icon(name = link.icon(), size = 16)<span>${link.sidebarLabel()}</span>
                                @if("/approval-queue".equals(link.href()))
                                    <span class="tag is-warning" x-show="pending > 0" x-text="formatCount(pending)"></span>
                                @endif
                            </a></li>
                        @endfor
                    </ul>
                </div>
            @endfor
        @endif
        <div class="app-sidebar-account">
            <p class="app-sidebar-account-label">${navbar.fullName()}</p>
            @if(!navbar.schools().isEmpty())
                <p class="app-sidebar-account-sub">مدرسه</p>
                @for(var school : navbar.schools())
                    <button type="button" class="app-sidebar-account-item" @click="selectSchool(${school.id()})">
                        <span class="app-inline-gap" x-show="selectedSchoolId === ${school.id()}">✓</span>
                        ${school.name()}
                    </button>
                @endfor
                <p class="app-sidebar-account-sub">نقش</p>
                @for(var school : navbar.schools())
                    @for(var role : school.roles())
                        <button type="button" class="app-sidebar-account-item" x-show="selectedSchoolId === ${school.id()}" @click="selectRole('${role}')">
                            <span class="app-inline-gap" x-show="selectedRole === '${role}'">✓</span>
                            ${navbar.roleLabel(school.id(), role)}
                        </button>
                    @endfor
                @endfor
                <hr class="navbar-divider">
            @endif
            @for(var school : navbar.schools())
                @if(school.slug() != null && !school.slug().isBlank())
                    <a class="app-sidebar-account-item" href="/s/${school.slug()}" x-show="selectedSchoolId === ${school.id()}">پرتال عمومی</a>
                @endif
            @endfor
            <button type="button" class="app-sidebar-account-item" @click="logout">خروج</button>
        </div>
        <button type="button" class="app-sidebar-account-item" @click="toggleTheme()" :aria-pressed="dark">
            <span x-text="dark ? 'حالت روشن' : 'حالت تاریک'"></span>
        </button>
    </aside>
    <div class="mobile-position" x-cloak x-show="pages.length > 1 && position >= 0">
        <strong x-text="pages[position]?.title"></strong>
        <span x-text="'(' + formatCount(position + 1) + ' از ' + formatCount(pages.length) + ')'"></span>
        <span class="mobile-hint" x-show="!edited">ورق بزنید</span>
        <template x-for="(page, i) in pages" :key="page.path">
            <a :href="page.href" @click="keepCurrentPage($event, i)" :aria-label="page.label" :aria-current="position === i ? 'page' : null"></a>
        </template>
    </div>
    <nav class="mobile-dock" aria-label="دسترسی سریع" x-cloak>
        <template x-for="(page, i) in pages" :key="page.path">
            <a :href="page.href" @click="keepCurrentPage($event, i)" :aria-current="position === i ? 'page' : null" :title="page.title">
                <span x-init="$el.append(page.icon.cloneNode(true))"></span>
                <span x-text="page.label"></span>
                <span class="dock-count" x-show="page.path === '/approval-queue' && pending > 0" x-text="formatCount(pending)"></span>
            </a>
        </template>
        <button type="button" aria-controls="app-sidebar" :aria-current="position < 0 ? 'page' : null" :aria-expanded="menuOpen"
                @click="toggleMenu($event.currentTarget)">
            @template.layout.icon(name = "menu", size = 20)
            منو
        </button>
    </nav>
    @if(!navbar.schools().isEmpty())
        <div x-data="notificationsPage(true)" @show-inbox.window="openPanel($event.detail)"
             @school-changed.window="if ($refs.inbox.open) $refs.inbox.close()"
             @inbox-updated.window="refreshInbox($event.detail)">
            <dialog class="edu-dialog inbox-panel" x-ref="inbox" id="inbox-panel" aria-labelledby="inbox-title"
                    @close="if (!$el.open) closePanel()" @click.self="if ($event.target === $refs.inbox) $refs.inbox.close()"
                    @resize.window="positionPanel()">
                <div class="inbox-body">
                    <header class="edu-dialog-head">
                        <h2 class="title is-5 mb-0" id="inbox-title">اعلان‌ها</h2>
                        <span class="tag is-light" x-text="formatCount(unreadNotifications) + ' خوانده‌نشده'"></span>
                        <button type="button" class="button is-small is-light" :disabled="loading || busyKey" @click="load(page)">تازه‌سازی</button>
                        <button type="button" class="delete" aria-label="بستن اعلان‌ها" autofocus @click="$refs.inbox.close()"></button>
                    </header>
                    <p class="is-size-7" x-text="$store.nav.schoolName"></p>
                    <div class="inbox-types" role="group" aria-label="فیلتر نوع در این صفحه">
                        <template x-for="type in types" :key="type">
                            <button type="button" class="button is-small" :aria-pressed="category === type"
                                    @click="category = type" x-text="type ? typeLabel(type) : 'همه'"></button>
                        </template>
                    </div>
                    <p role="status" class="help" x-text="loading ? 'در حال دریافت اعلان‌ها…' : notice"></p>
                    <div :hidden="!error" role="alert">
                        <p x-text="error"></p>
                        <button class="button is-light" type="button" x-ref="retryInbox"
                                :disabled="loading || busyKey !== null" @click="load(retryPage ?? page)">تلاش دوباره</button>
                    </div>
                    <p x-show="!loading && !error && !filtered.length" class="py-4"
                       x-text="category ? 'در این صفحه اعلانی از این نوع نیست.' : 'اعلانی برای نمایش ندارید.'"></p>
                    <ul class="inbox-list" x-ref="inboxList" tabindex="-1" aria-label="فهرست اعلان‌ها">
                        <template x-for="item in filtered" :key="item.key">
                            <li :class="{ unread: !item.read }">
                                <div><span x-text="typeLabel(item.type)"></span> · <time :datetime="item.dueDate" x-text="formatDate(item.dueDate)"></time>
                                    <span class="tag is-warning" x-show="item.overdue">سررسید گذشته</span>
                                </div>
                                <a :href="schoolHref(item.href)" x-text="item.title"></a>
                                <p role="alert" class="help is-danger" :hidden="readFailure?.key !== item.key"
                                   x-text="readFailure?.key === item.key ? readFailure.message : ''"></p>
                                <button type="button" class="button is-light is-small" x-show="!item.read"
                                        :aria-disabled="loading || busyKey !== null" @click="markRead(item, $el)"
                                        x-text="readFailure?.key === item.key ? 'تلاش دوباره برای ثبت خواندن' : 'علامت‌گذاری به‌عنوان خوانده‌شده'"></button>
                            </li>
                        </template>
                    </ul>
                    <footer class="edu-dialog-head">
                        <a href="/notifications" x-school-link>همهٔ اعلان‌ها</a>
                        <template x-if="hasNext() || page">
                            <div class="buttons">
                                <button class="button is-small" type="button" :disabled="loading || busyKey || !page" @click="load(page - 1)">قبلی</button>
                                <button class="button is-small" type="button" :disabled="loading || busyKey || !hasNext()" @click="load(page + 1)">بعدی</button>
                            </div>
                        </template>
                    </footer>
                </div>
            </dialog>
        </div>
    @endif
    <div x-data="phoneNumberField(true)" data-profile-phone="${navbar.phoneNumber() == null ? "" : navbar.phoneNumber()}"
         x-init="$store.profilePhone.saved = $el.dataset.profilePhone" @show-profile.window="openProfile($event.detail)">
        <dialog class="edu-dialog" id="app-account-menu" x-ref="profile" aria-labelledby="profile-title"
                @close="closeProfile()" @cancel="if (submitting) $event.preventDefault()">
            <header class="edu-dialog-head">
                <h2 class="title is-5 mb-0" id="profile-title">ویرایش پروفایل</h2>
                <button type="button" class="delete" aria-label="بستن پروفایل" :disabled="submitting" @click="$refs.profile.close()"></button>
            </header>
            <div class="profile-preview">
                <span class="app-topbar-avatar" x-show="!photo">@template.layout.icon(name = "person", size = 24)</span>
                <template x-if="photo"><img :src="photo" alt="پیش‌نمایش تصویر حساب"></template>
                <strong>${navbar.fullName()}</strong>
            </div>
            <label for="profile-photo" class="label">پیش‌نمایش عکس</label>
            <input id="profile-photo" x-ref="photoFile" type="file" accept="image/jpeg,image/png,image/webp"
                   @change="previewPhoto($el.files[0])">
            <p class="help">عکس فقط در این پنجره نمایش داده می‌شود و ذخیره نمی‌شود.</p>
            <form class="mt-4" @submit.prevent="save()">
                <label for="profile-phone" class="label">شماره تلفن همراه</label>
                <input id="profile-phone" class="input" dir="ltr" type="tel" inputmode="tel" autocomplete="tel"
                       x-model="phoneNumber" :disabled="submitting" @input="successMessage = errorMessage = ''" placeholder="۰۹۱۲۳۴۵۶۷۸۹" required>
                <p role="alert" class="help is-danger" x-text="errorMessage"></p>
                <p role="status" class="help is-success" x-text="successMessage"></p>
                <div class="buttons mt-4">
                    <button type="submit" class="button is-primary" :disabled="submitting">ذخیرهٔ شماره</button>
                    <button type="button" class="button is-light" :disabled="submitting" @click="$refs.profile.close()">بستن</button>
                </div>
            </form>
        </dialog>
    </div>
    @if(guardEdits)
        <div class="modal" role="dialog" aria-modal="true" aria-labelledby="discard-title" x-cloak
             x-ref="discardDialog" :class="{ 'is-active': discardRequest }"
             @discard-request.window="askDiscard($event.detail)"
             @keydown.escape.stop="closeDiscard(false)" @keydown.tab="window.ModalFocus.trap($event, $el)">
            <div class="modal-background" @click="closeDiscard(false)"></div>
            <div class="modal-content box">
                <h2 class="title is-6" id="discard-title">تغییرات ذخیره‌نشده کنار گذاشته شوند؟</h2>
                <div class="buttons">
                    <button type="button" class="button" @click="closeDiscard(false)">ادامهٔ ویرایش</button>
                    <button type="button" class="button is-danger" @click="closeDiscard(true)">کنار گذاشتن تغییرات</button>
                </div>
            </div>
        </div>
    @endif
    <div class="app-sidebar-backdrop" x-cloak x-show="menuOpen" @click="menuOpen = false"></div>
</div>
