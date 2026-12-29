@import com.example.roshdeandishe.web.model.NavCatalog
@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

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
     @keydown.escape.window="schoolOpen = false; roleOpen = false; personOpen = false; menuOpen = false"
     @notifications-count.window="setUnreadNotifications($event.detail)">
    <nav class="app-topbar" aria-label="ناوبری اصلی">
        <div class="app-topbar-inner">
            <div class="app-topbar-brand">
                <button type="button" class="navbar-burger" :class="{ 'is-active': menuOpen }"
                        aria-label="منو" aria-controls="app-sidebar" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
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
                                @click="schoolOpen = !schoolOpen; roleOpen = false; personOpen = false">
                            <span class="is-sr-only">انتخاب مدرسه: </span>
                            @template.layout.icon(name = "class", size = 16)
                            @for(var school : navbar.schools())
                                <span class="app-topbar-label" x-cloak x-show="selectedSchoolId === ${school.id()}">${school.name()}</span>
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
                                @click="roleOpen = !roleOpen; schoolOpen = false; personOpen = false">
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
                       aria-label="اعلان‌ها" :aria-label="notificationLabel()"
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
                <div class="app-topbar-menu app-topbar-account" @click.outside="personOpen = false">
                    <button type="button" class="app-topbar-control app-topbar-person" aria-controls="app-account-menu"
                            aria-label="منوی حساب کاربری ${navbar.fullName()}"
                            :aria-expanded="personOpen" @click="personOpen = !personOpen; schoolOpen = false; roleOpen = false">
                        <span class="app-topbar-avatar" aria-hidden="true">@template.layout.icon(name = "person", size = 16)</span>
                        <span class="app-topbar-label">${navbar.fullName()}</span>
                        <span class="app-topbar-chevron" aria-hidden="true"></span>
                    </button>
                    <div id="app-account-menu" class="app-topbar-dropdown" x-cloak x-show="personOpen">
                        <a class="app-sidebar-account-item" href="/dashboard#account-contact" x-school-link @click="personOpen = false">ویرایش شماره تلفن</a>
                        <button type="button" class="app-sidebar-account-item" @click="logout">خروج</button>
                    </div>
                </div>
            </div>
        </div>
    </nav>

    <aside class="app-sidebar menu" id="app-sidebar" :class="{ 'is-open': menuOpen }" aria-label="صفحه‌های مدرسه">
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
                            <li><a href="${link.href()}" x-show="${link.visibleWhen("selectedRole", "permissions")}" x-school-link>@template.layout.icon(name = link.icon(), size = 16)<span>${link.label()}</span></a></li>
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
    </aside>
    <div class="app-sidebar-backdrop" x-cloak x-show="menuOpen" @click="menuOpen = false"></div>
</div>
