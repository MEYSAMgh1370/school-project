@import com.example.roshdeandishe.web.model.DashboardModel
@import com.example.roshdeandishe.web.model.NavCatalog
@import com.example.roshdeandishe.web.model.NavbarModel

@param DashboardModel model
@param NavbarModel navbar

@template.layout.main(title = "پیشخوان", scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/timetable-grid.js", "/js/date-input.js", "/js/school-api.js", "/js/upcoming-events-logic.js", "/js/school-posts.js", "/js/dashboard.js", "/js/dashboard-timetable.js", "/js/dashboard-upcoming.js", "/js/copy-field.js", "/js/setup-checklist.js", "/js/grade-labels.js", "/js/dashboard-analytics.js"),
        styles = java.util.List.of("/css/school-posts.css", "/css/dashboard.css", "/css/timetable.css"), content = @`
@template.layout.navbar(navbar = navbar)

<section class="section" id="main-content" role="main" tabindex="-1">
    <div class="container">
        <header class="app-dashboard-welcome">
            <div>
                @for(var school : navbar.schools())
                    @if(school.currentYear() != null)
                        <p class="app-dashboard-year is-size-7" x-data x-cloak x-show="$store.nav.selectedSchoolId === ${school.id()}">
                            @template.layout.icon(name = "calendar", size = 16)
                            <span>سال تحصیلی جاری: <span dir="ltr">${school.currentYearDisplay()}</span></span>
                        </p>
                    @endif
                @endfor
                <h1 class="title is-4">سلام، ${model.fullName()}</h1>
                @if(!model.rolesSummary().isEmpty())
                    <p class="app-dashboard-identity is-size-7">${model.rolesSummary()}</p>
                @endif
                <p class="app-dashboard-identity is-size-7"><bdi dir="ltr">${model.email()}</bdi></p>
            </div>
            @for(var link : NavCatalog.dailyShortcuts())
                @if(link.isFeatured())
                    <a class="button app-dashboard-welcome-action" href="${link.href()}" x-data x-cloak
                       x-show="${link.shortcutVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
                        @template.layout.icon(name = link.icon(), size = 16)
                        <span>${link.label()}</span>
                    </a>
                @endif
            @endfor
        </header>

        <section x-data="schoolPosts(false, true)" x-cloak x-show="items.length || retryPage !== null"
                 @school-changed.window="changeSchool($event.detail.id)" @visibilitychange.document="refreshStoriesOnResume()"
                 @focus.window="refreshStoriesOnResume()" @pageshow.window="if ($event.persisted) refreshStoriesOnResume()"
                 class="box mb-5" aria-label="استوری‌های مدرسه">
            <div class="is-flex is-justify-content-space-between is-align-items-center">
                <h2 class="title is-5 mb-0">استوری‌های مدرسه</h2>
                <a class="is-size-7" href="/school-feed?stories">همهٔ استوری‌ها</a>
            </div>
            <button type="button" class="button is-light" x-show="retryPage !== null"
                    @click="load(0)">تلاش دوباره برای دریافت استوری‌ها</button>
            @template.school-posts.stories()
        </section>

        <%-- «کلاس‌های من»: فقط برای معلمِ فعالِ یک مدرسه (چکِ literal TEACHER در کنترلر)؛ کلاس‌ها و وضعیتِ
             حضور و غیابِ امروز از TeacherClassesAssembler می‌آیند. مدرسه‌ی بدونِ کلاس پیامِ روشن می‌گیرد. --%>
        @for(var mine : model.teacherClasses())
            <section class="mb-5" aria-labelledby="dashboard-my-classes-${mine.schoolId()}">
                <h2 class="title is-5 mb-3" id="dashboard-my-classes-${mine.schoolId()}">
                    کلاس‌های من
                    @if(model.teacherClasses().size() > 1)
                        <span class="has-text-grey is-size-6"> - ${mine.schoolName()}</span>
                    @endif
                </h2>
                @if(mine.empty())
                    <div class="notification" role="status">
                        هنوز کلاسی برای تدریس ندارید. از مدیر مدرسه بخواهید شما را به کلاس یا برنامهٔ کلاسی اضافه کند.
                    </div>
                @else
                    <div class="columns is-multiline">
                        @for(var klass : mine.classes())
                            <div class="column is-4-desktop is-6-tablet">
                                <article class="box">
                                    <h3 class="title is-6 mb-1">
                                        ${klass.name()}
                                        @if(klass.hasSection())
                                            <span class="has-text-grey"> ${klass.section()}</span>
                                        @endif
                                    </h3>
                                    <p class="is-size-7 has-text-grey mb-3">پایه‌ی ${klass.gradeLevel()} · ${klass.studentCount()} دانش‌آموز</p>
                                    @if(klass.taken())
                                        <p><span class="tag is-success is-light">حضور و غیاب امروز ثبت شد</span></p>
                                    @elseif(klass.pending())
                                        <p><a class="button is-link is-small" href="/attendance">ثبت حضور و غیاب امروز</a></p>
                                    @endif
                                </article>
                            </div>
                        @endfor
                    </div>
                @endif
            </section>
        @endfor

        <%-- «فرزندان من»: فقط برای کاربری که در حداقل یک مدرسه والدِ فعال است و فقط
             وقتی نقشِ انتخاب‌شده «والد» است (همان مدل کارت‌های دسترسی سریع،
             $store.nav). داده فقط فرزندانِ واقعاً لینک‌شده به همین کاربر است
             (WardsAssembler). وضعیت مالی فقط شمارش فاکتورها بر اساس وضعیتشان است،
             نه مبلغ (واحد پولی هنوز تصمیم‌نگرفته). عددها اینجا ASCII رندر می‌شوند و
             با Calendar.digits به رقم فارسی درمی‌آیند (DESIGN.md §8).
             x-data خالی لازم است: Alpine بدون ریشه‌ی x-data x-show را اجرا نمی‌کند. --%>
        @if(model.parent())
            <section class="mb-5" aria-labelledby="dashboard-wards-title" x-data
                     x-cloak x-show="['PARENT'].includes($store.nav.selectedRole)">
                <h2 class="title is-5" id="dashboard-wards-title">فرزندان من</h2>
                @if(model.wards().isEmpty())
                    <div class="notification is-light">
                        هنوز فرزندی در حساب شما ثبت نشده است. از مدیر مدرسه بخواهید شما را به‌عنوان والد فرزندتان ثبت کند.
                    </div>
                @else
                    <div class="columns is-multiline is-variable is-3">
                        @for(var ward : model.wards())
                            <div class="column is-6-desktop is-12-tablet is-12-mobile">
                                <article class="box app-ward">
                                    <h3 class="title is-6 mb-2">${ward.name()}</h3>
                                    <p class="is-size-7 has-text-grey mb-2">${ward.schoolName()}</p>
                                    <div class="tags mb-2">
                                        @if(ward.hasClass())
                                            <span class="tag is-light">کلاس ${ward.className()}</span>
                                        @endif
                                        @if(ward.hasSection())
                                            <span class="tag is-light">بخش ${ward.section()}</span>
                                        @endif
                                    </div>
                                    @if(ward.hasAttendance())
                                        <p class="mb-2">
                                            <span class="is-size-7 has-text-grey">امروز:</span>
                                            @if(ward.attendance().name().equals("PRESENT"))
                                                <span class="tag is-success is-light">حاضر</span>
                                            @elseif(ward.attendance().name().equals("LATE"))
                                                <span class="tag is-warning is-light">با تأخیر</span>
                                            @elseif(ward.attendance().name().equals("ABSENT"))
                                                <span class="tag is-danger">غایب</span>
                                            @elseif(ward.attendance().name().equals("ABSENT_EXCUSED"))
                                                <span class="tag is-warning">غایب (موجه)</span>
                                            @elseif(ward.attendance().name().equals("PENDING"))
                                                <span class="tag is-light">هنوز ثبت نشده</span>
                                            @else
                                                <span class="tag is-light">امروز روز درسی نیست</span>
                                            @endif
                                        </p>
                                    @endif
                                    @if(ward.hasSummary())
                                        @template.layout.student-summary(summary = ward.summary(), gradesHref = "/my-grades?student=" + ward.studentId() + "&school=" + ward.schoolId())
                                    @endif
                                    <p class="mb-0">
                                        <span class="is-size-7 has-text-grey">وضعیت مالی:</span>
                                        @if(ward.hasNoInvoices())
                                            <span class="tag is-light">فاکتوری صادر نشده</span>
                                        @elseif(ward.isOverdue())
                                            <span class="tag is-danger"><span x-text="Calendar.digits('${ward.overdueCount()}')">${ward.overdueCount()}</span>&nbsp;فاکتور با سررسید گذشته</span>
                                        @elseif(ward.isOpen())
                                            <span class="tag is-warning"><span x-text="Calendar.digits('${ward.openCount()}')">${ward.openCount()}</span>&nbsp;فاکتور در انتظار پرداخت</span>
                                        @else
                                            <span class="tag is-success">همهٔ فاکتورها تسویه شده‌اند</span>
                                        @endif
                                    </p>
                                    <%-- لینک‌های هر فرزند: فقط شناسه‌ی او و شناسه‌ی مدرسه در URL می‌رود
                                         (نه نام - اطلاعات کودک نباید در تاریخچه/لاگ نشت کند). navbar
                                         مقصد، ?school را به‌عنوان مدرسه‌ی انتخاب‌شده می‌پذیرد، پس لینک
                                         بدون وابستگی به کلیک (تب جدید، کلیک میانی) درست کار می‌کند.
                                         کنترل‌ها اندازه‌ی عادی دارند (۴۴px). --%>
                                    <div class="buttons mt-3 mb-0">
                                        <a class="button is-light" href="/my-grades?student=${ward.studentId()}&school=${ward.schoolId()}">نمره‌ها</a>
                                        <a class="button is-light" href="/my-invoices?student=${ward.studentId()}&school=${ward.schoolId()}">فاکتورها</a>
                                        <a class="button is-light" href="/my-attendance?school=${ward.schoolId()}">غیبت‌ها</a>
                                    </div>
                                </article>
                            </div>
                        @endfor
                    </div>
                @endif
            </section>
        @endif

        <%-- «راه‌اندازی مدرسه» (school-admin-onboarding.md، بسته‌ی ۲): فقط برای دارنده‌ی MEMBERSHIP_MANAGE و
             CLASS_MANAGE (کنترلر) و فقط تا وقتی
             گامی انجام‌نشده مانده؛ گام‌ها از SetupChecklistAssembler می‌آیند. «پنهان کردن» فقط در
             localStorageِ همین مرورگر می‌ماند (setup-checklist.js). --%>
        @for(var checklist : model.setupChecklists())
            <section class="box app-dashboard-setup mb-5" aria-labelledby="dashboard-setup-title-${checklist.schoolId()}"
                     x-data="setupChecklist" data-school-id="${checklist.schoolId()}" x-show="!hidden">
                <div class="is-flex is-justify-content-space-between is-align-items-center mb-2">
                    <h2 class="title is-5 mb-0" id="dashboard-setup-title-${checklist.schoolId()}">راه‌اندازی ${checklist.schoolName()}</h2>
                    <button class="button is-text is-small" type="button" @click="hide">پنهان کردن</button>
                </div>
                <p class="is-size-7 has-text-grey mb-2">${checklist.doneCount()} از ${checklist.total()} گام انجام شده</p>
                <progress class="progress is-link is-small" value="${checklist.percent()}" max="100"
                          aria-label="پیشرفت راه‌اندازی">${checklist.percent()}%</progress>
                <ul class="app-setup-steps">
                    @for(var step : checklist.steps())
                        <li class="app-setup-step">
                            @if(step.done())
                                <span class="tag is-success is-light">انجام شد</span>
                                <span class="app-setup-step-label">${step.label()}</span>
                            @else
                                <span class="tag is-light">مانده</span>
                                <a class="app-setup-step-label" href="${step.href()}">${step.label()}</a>
                                <span class="is-size-7 has-text-grey">${step.hint()}</span>
                            @endif
                        </li>
                    @endfor
                </ul>
            </section>
        @endfor

        <div class="app-dashboard-overview">
            <%-- «وضعیت شهریه»: فقط برای دارنده‌ی FINANCE_VIEW_ALL در این مدرسه (کنترلر) و فقط وقتی
                 نقشِ انتخاب‌شده همین Permission را دارد و مدرسه‌ی انتخاب‌شده همین مدرسه است (نمایشی، مثل
                 بقیه‌ی بخش‌ها). فقط درصدِ پرداخت به صورت‌حساب است، نه مبلغ (واحد پولی
                 تصمیم‌نگرفته). --%>
            @for(var row : model.tuition())
              @if(row.hasInvoices() || !model.setupIncomplete(row.schoolId()))
                <section class="app-dashboard-overview-item" aria-labelledby="dashboard-tuition-title-${row.schoolId()}" x-data
                         x-cloak x-show="$store.nav.permissions.includes('FINANCE_VIEW_ALL') && $store.nav.selectedSchoolId === ${row.schoolId()}">
                    <div class="box app-dashboard-stat">
                        <div class="app-dashboard-stat-heading">
                            <h2 class="title is-6 mb-0" id="dashboard-tuition-title-${row.schoolId()}">وضعیت شهریه</h2>
                            <span class="app-tile">@template.layout.icon(name = "finance", size = 20)</span>
                        </div>
                        <p class="is-size-7 has-text-grey mb-3">${row.schoolName()}</p>
                        @if(row.hasInvoices())
                            <p class="mb-2">
                                <strong><span x-text="Calendar.digits('${row.percentPaid()}')">${row.percentPaid()}</span>٪</strong>
                                از مبلغ فاکتورهای شهریه پرداخت شده است.
                            </p>
                            <progress class="progress is-primary" value="${row.percentPaid()}" max="100"
                                      aria-label="درصد پرداخت شهریه">${row.percentPaid()}٪</progress>
                        @else
                            <p class="mb-0">هنوز فاکتور شهریه‌ای صادر نشده است.</p>
                        @endif
                        <p class="mt-3 mb-0"><a href="/finance">امور مالی</a></p>
                    </div>
                </section>
              @endif
            @endfor

            <%-- «حضور و غیاب امروز»: کنارِ «وضعیت شهریه»، با همان الگو: فقط برای دارنده‌ی ATTENDANCE_VIEW_ALL
                 (کنترلر) و فقط مدرسه‌ای که ماژول حضور و غیاب را دارد (AttendanceTodayAssembler)؛
                 نمایشِ سمتِ کلاینت هم به نقشِ انتخاب‌شده و مدرسه‌ی انتخاب‌شده وابسته است. فقط رقم‌های خلاصه
                 (غایب، درصدِ حضور، کلاسِ بدونِ ثبت)، نه نامِ دانش‌آموزان؛ نام‌ها در /attendance/report می‌مانند. --%>
            @for(var attendance : model.attendanceToday())
              @if(attendance.hasRoll() || !model.setupIncomplete(attendance.schoolId()))
                <section class="app-dashboard-overview-item" aria-labelledby="dashboard-attendance-title-${attendance.schoolId()}" x-data
                         x-cloak x-show="$store.nav.permissions.includes('ATTENDANCE_VIEW_ALL') && $store.nav.selectedSchoolId === ${attendance.schoolId()}">
                    <div class="box app-dashboard-stat">
                        <div class="app-dashboard-stat-heading">
                            <h2 class="title is-6 mb-0" id="dashboard-attendance-title-${attendance.schoolId()}">حضور و غیاب امروز</h2>
                            <span class="app-tile">@template.layout.icon(name = "check", size = 20)</span>
                        </div>
                        <p class="is-size-7 has-text-grey mb-3">${attendance.schoolName()}</p>
                        @if(!attendance.schoolDay())
                            <p class="mb-0">امروز طبق تقویم مدرسه تعطیل است.</p>
                        @elseif(!attendance.hasRoll())
                            <p class="mb-0">هنوز حضور و غیابی ثبت نشده است.</p>
                        @else
                            <p class="mb-2">
                                <strong><span x-text="Calendar.digits('${attendance.absent()}')">${attendance.absent()}</span> غایب</strong>
                                ·
                                <strong><span x-text="Calendar.digits('${attendance.percentValue()}')">${attendance.percentValue()}</span>٪ حضور</strong>
                            </p>
                            <progress class="progress is-primary" value="${attendance.percentValue()}" max="100"
                                      aria-label="درصد حضور امروز">${attendance.percentValue()}٪</progress>
                            @if(attendance.classesWithoutRoll() > 0)
                                <p class="is-size-7 has-text-grey mb-0">
                                    <span x-text="Calendar.digits('${attendance.classesWithoutRoll()}')">${attendance.classesWithoutRoll()}</span> کلاس بدون حضور و غیاب
                                </p>
                            @endif
                        @endif
                        <p class="mt-3 mb-0"><a href="/attendance/report">غایبان امروز</a></p>
                    </div>
                </section>
              @endif
            @endfor

            <%-- «رویدادهای نزدیک»: رویدادهای برنامه‌ی سالانه‌ی مدرسه‌ی انتخاب‌شده که پنجره‌ی یادآوری‌شان شروع شده
                 (openspec/changes/event-reminders.md). کاملاً client-side از /api/me/schools/{id}/upcoming-events؛ برای
                 غیرگیرنده لیست خالی می‌آید. بخش تا وقتی رویدادی نباشد (بارگذاری، لیست خالی، مدرسه‌ی انتخاب‌نشده، خطا)
                 پنهان می‌ماند. --%>
            <section class="app-dashboard-overview-item" aria-labelledby="dashboard-upcoming-title" x-data="dashboardUpcoming()"
                     x-cloak x-show="rows.length > 0" id="dashboardUpcoming">
                <div class="box app-dashboard-stat">
                    <div class="app-dashboard-stat-heading">
                        <h2 class="title is-6 mb-0" id="dashboard-upcoming-title">رویدادهای نزدیک</h2>
                        <span class="app-tile">@template.layout.icon(name = "calendar", size = 20)</span>
                    </div>
                    <ul id="dashboardUpcomingList">
                        <template x-for="row in rows" :key="row.id">
                            <li class="mb-2">
                                <span class="has-text-weight-semibold" x-text="row.title"></span>
                                <span class="is-block is-size-7 has-text-grey" x-text="row.date + '، ' + row.relative"></span>
                            </li>
                        </template>
                    </ul>
                    <p class="mt-3 mb-0"><a href="/yearly-plan">برنامه‌ی سالانه</a></p>
                </div>
            </section>
        </div>

        <%-- «دسترسی سریع»: همان لینک‌های سایدبار، از منبع واحد NavCatalog (فقط
             نمایش - کنترل دسترسی سمت سرور می‌ماند). نقشِ انتخاب‌شده از
             $store.nav (آینه‌ی سوییچر navbar.js) می‌آید؛ کاربر بدون عضویت نقشی
             ندارد و کل بخش پنهان می‌ماند. x-data خالی لازم است: Alpine فقط داخل
             یک x-data ریشه را راه‌اندازی می‌کند و این بخش ریشه‌ی دیگری ندارد. --%>
        <section class="mb-5" aria-labelledby="dashboard-shortcuts-title" x-data
                 x-cloak x-show="${NavCatalog.anyShortcutVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
            <h2 class="title is-5" id="dashboard-shortcuts-title">دسترسی سریع</h2>
            <%-- چیدمان (DESIGN.md §5a): کارتِ تمام‌عرض ← کارت‌های نیم‌عرض ← ردیف‌های فهرست به تفکیک
                 گروهِ NavCatalog. جایگاهِ هر لینک (Tier) ثابت است، چون نقشِ انتخاب‌شده client-side
                 عوض می‌شود و هر زیرمجموعه‌ای از کارت‌ها باید درست چیده شود. همه‌ی لینک‌ها
                 data-shortcut دارند (تست‌ها با همین نشانه می‌شمارند). --%>
            <div class="columns is-multiline is-mobile is-variable is-3">
                @for(var link : NavCatalog.dailyShortcuts())
                    <div class="column ${link.isFeatured() ? "is-12" : "is-6 is-6-mobile"}"
                         x-cloak x-show="${link.shortcutVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
                        <a class="box app-shortcut${link.isFeatured() ? " app-shortcut--featured" : ""}" href="${link.href()}" data-shortcut>
                            <span class="app-tile">@template.layout.icon(name = link.icon(), size = 24)</span>
                            <span class="app-shortcut__text">
                                <span class="title ${link.isFeatured() ? "is-5" : "is-6"} mb-1">${link.label()}</span>
                                <span class="is-size-7 has-text-grey">${link.description()}</span>
                            </span>
                            @if(link.isFeatured())
                                @template.layout.icon(name = "chevron", size = 20)
                            @endif
                        </a>
                    </div>
                @endfor
            </div>
            @for(var group : NavCatalog.groups())
                @if(!group.rowShortcuts().isEmpty())
                    <div class="mb-4" x-cloak
                         x-show="${group.rowsVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
                        <h3 class="title is-6 mb-2">${group.label()}</h3>
                        <div class="app-list">
                            @for(var link : group.rowShortcuts())
                                <a class="app-row" href="${link.href()}" data-shortcut
                                   x-cloak x-show="${link.shortcutVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
                                    @template.layout.icon(name = link.icon(), size = 20)
                                    <span class="app-row__label">${link.label()}</span>
                                    @if("/settings".equals(link.href()))
                                        @for(var school : navbar.schools())
                                            @if(school.currentYear() != null)
                                                <span class="is-size-7 has-text-grey" dir="ltr"
                                                      x-show="$store.nav.selectedSchoolId === ${school.id()}">${school.currentYearDisplay()}</span>
                                            @endif
                                        @endfor
                                    @endif
                                    @template.layout.icon(name = "chevron", size = 16)
                                </a>
                            @endfor
                        </div>
                    </div>
                @endif
            @endfor
        </section>

        @if(!model.attendanceToday().isEmpty())
            <section class="mb-5" aria-labelledby="dashboard-attendance-trend-title" x-data="dashboardAttendanceTrend()"
                     x-cloak x-show="schoolId" @school-changed.window="selectSchool()"
                     x-init="$watch('$store.nav.selectedRole', () => selectSchool()); selectSchool()">
                @for(var attendance : model.attendanceToday())
                    <span hidden data-attendance-trend-school="${attendance.schoolId()}"></span>
                @endfor
                <div class="box">
                    <div class="is-flex is-flex-wrap-wrap is-align-items-center is-justify-content-space-between is-gap-2 mb-2">
                        <h2 class="title is-5 mb-0" id="dashboard-attendance-trend-title">روند حضور و غیاب</h2>
                        <a class="button is-light" :href="'/attendance/report?school=' + schoolId">گزارش حضور و غیاب</a>
                    </div>
                    <p class="is-size-7 has-text-grey mb-3">۳۰ روز اخیر در سال تحصیلی جاری</p>
                    <p role="status" x-show="loading">در حال بارگذاری…</p>
                    <div class="notification is-danger" role="alert" x-show="error">
                        <p x-text="error"></p>
                        <button type="button" class="button is-light mt-2" @click="load()">تلاش دوباره</button>
                    </div>
                    <p x-show="!loading && !error && !rows.length">در این بازه از سال تحصیلی جاری داده‌ای برای نمایش نیست.</p>
                    <ul class="dashboard-analytics-days" x-show="rows.length">
                        <template x-for="row in rows" :key="row.day">
                            <li>
                                <p class="dashboard-analytics-day mb-1"><time :datetime="row.day" x-text="Calendar.formatDate(row.day)"></time>
                                    <strong x-show="row.presentPercent !== null" x-text="Calendar.digits(row.presentPercent) + '٪'"></strong>
                                </p>
                                <progress class="progress is-primary mb-1" aria-hidden="true" max="100" value="0"
                                          :value="row.presentPercent ?? 0" x-show="row.presentPercent !== null"></progress>
                                <p class="is-size-7 has-text-grey" x-text="coverage(row)"></p>
                            </li>
                        </template>
                    </ul>
                </div>
            </section>
        @endif

        @if(navbar.schools().stream().anyMatch(school -> school.roles().contains("STUDENT") || school.roles().contains("PARENT")))
            <section class="mb-5" aria-labelledby="dashboard-grade-trend-title" x-data="dashboardGradeTrend()"
                     x-cloak x-show="schoolId" @school-changed.window="selectSchool()"
                     x-init="$watch('$store.nav.selectedRole', () => selectSchool()); selectSchool()">
                @for(var school : navbar.schools())
                    @if(school.currentYear() != null)
                        <span hidden data-grade-trend-school="${school.id()}" data-year="${school.currentYear()}"></span>
                    @endif
                @endfor
                @for(var ward : model.wards())
                    <span hidden data-grade-trend-ward="${ward.studentId()}" data-school="${ward.schoolId()}"
                          data-name="${ward.name()}"></span>
                @endfor
                <div class="box">
                    <h2 class="title is-5 mb-2" id="dashboard-grade-trend-title">نمره‌ها به تفکیک درس و نوبت</h2>
                    <p role="status" x-show="loading">در حال بارگذاری…</p>
                    <div class="notification is-danger" role="alert" x-show="error">
                        <p x-text="error"></p>
                        <button type="button" class="button is-light mt-2" @click="load()">تلاش دوباره</button>
                    </div>
                    <p x-show="!loading && !error && !rows.length">برای سال تحصیلی جاری نمره‌ای ثبت نشده است.</p>
                    <template x-for="student in rows" :key="student.id">
                        <section class="mb-4">
                            <h3 class="title is-6 mb-2" x-text="student.label"></h3>
                            <ul class="dashboard-analytics-courses">
                                <template x-for="course in student.courses" :key="course.key">
                                    <li>
                                        <p class="has-text-weight-semibold mb-1" x-text="course.label"></p>
                                        <p class="is-size-7 has-text-grey mb-1" x-show="student.multipleClasses"
                                           x-text="'کلاس ' + Calendar.digits(course.classId)"></p>
                                        <dl class="dashboard-analytics-terms">
                                            <template x-for="term in course.terms" :key="term.label">
                                                <div>
                                                    <dt class="is-size-7 has-text-grey" x-text="term.label"></dt>
                                                    <dd>
                                                        <span x-show="term.value !== '—'" x-text="term.value"></span>
                                                        <span x-show="term.value === '—'" aria-hidden="true">—</span>
                                                        <span x-show="term.value === '—'" class="is-sr-only">ثبت نشده</span>
                                                        <progress class="progress is-primary" aria-hidden="true" max="20" value="0"
                                                                  :value="term.score ?? 0" x-show="term.score !== null"></progress>
                                                    </dd>
                                                </div>
                                            </template>
                                        </dl>
                                    </li>
                                </template>
                            </ul>
                        </section>
                    </template>
                    <p class="mt-3"><a href="/my-grades">کارنامه</a></p>
                </div>
            </section>
        @endif

        <%-- «برنامه‌ی امروز»: برای نقشِ انتخاب‌شده‌ی «دانش‌آموز» (کلاسِ خودش) و «معلم» (درس‌هایی که
             خودش می‌دهد، با نامِ کلاس)؛ والد برنامه را در /my-timetable می‌بیند. داده کاملاً
             client-side از /api/me/schools/{id}/timetable می‌آید و برای نقش‌های دیگر هیچ
             درخواستی نمی‌رود. --%>
        <section class="mb-5" aria-labelledby="dashboard-timetable-title" x-data="dashboardTimetable()"
                 x-cloak x-show="applies()" id="dashboardTimetable">
            <div class="box">
                <h2 class="title is-5 mb-1" id="dashboard-timetable-title">برنامه‌ی امروز</h2>
                <p class="is-size-7 has-text-grey mb-3" x-show="isSchoolDay()">
                    <span id="dashboardTimetableDay" x-text="dayTitle()"></span><span x-show="className && !isTeacher()" x-text="'، کلاس ' + className"></span>
                </p>

                <p x-show="loading">در حال بارگذاری...</p>
                <div class="notification is-danger" role="alert" x-show="error"><span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span x-text="error"></span></span></div>

                <div x-show="loaded && !error">
                    <p id="dashboardTimetableNotEnrolled" x-show="!enrolled && !isTeacher()">
                        هنوز در کلاسی ثبت‌نام نشده‌اید. پس از ثبت‌نام، برنامهٔ کلاس را اینجا می‌بینید.
                    </p>
                    <p id="dashboardTimetableNoYear" x-show="enrolled && academicYear === null">
                        برنامهٔ امروز هنوز آماده نیست.
                    </p>
                    <p id="dashboardTimetableHoliday" x-show="enrolled && academicYear !== null && !isSchoolDay()">
                        امروز روز کلاسی نیست (روزهای کلاسی <span x-text="schoolDaysLabel()"></span> است).
                    </p>
                    <p id="dashboardTimetableNone"
                       x-show="enrolled && academicYear !== null && isSchoolDay() && todayRows().length === 0">
                        <span x-show="!isTeacher()">برای امروز درسی در برنامه‌ی کلاس شما ثبت نشده است.</span><span x-show="isTeacher()">امروز کلاسی برای تدریس ندارید.</span>
                    </p>
                    <ul class="app-tt-today-list" id="dashboardTimetableList" x-show="enrolled && isSchoolDay() && todayRows().length > 0">
                        <template x-for="row in todayRows()" :key="row.period.id">
                            <li>
                                <span class="app-tt-time" x-text="rangeLabel(row.period)"></span>
                                <span>
                                    <span class="app-tt-subject" x-text="subjectOf(row.entry)"></span>
                                    <span class="app-tt-meta" x-show="metaOf(row.entry)" x-text="metaOf(row.entry)"></span>
                                </span>
                            </li>
                        </template>
                    </ul>
                </div>

                <p class="mt-3 mb-0"><a href="/my-timetable">برنامه‌ی کل هفته</a></p>
            </div>
        </section>


        <%-- «خلاصهٔ من» دانش‌آموز: آخرین نمره‌ها، آزمون‌های پیش‌رو و غیبتِ امسال (changes/student-summary.md) --%>
        @if(!model.ownSummaries().isEmpty())
            <section class="mb-5" aria-labelledby="dashboard-summary-title" x-data
                     x-cloak x-show="$store.nav.selectedRole === 'STUDENT'" id="dashboardStudentSummary">
                <h2 class="title is-5" id="dashboard-summary-title">خلاصه‌ی من</h2>
                @for(var own : model.ownSummaries())
                    <div class="box">
                        @if(model.ownSummaries().size() > 1)
                            <h3 class="title is-6 mb-2">${own.schoolName()}</h3>
                        @endif
                        @template.layout.student-summary(summary = own.summary(), gradesHref = "/my-grades")
                    </div>
                @endfor
            </section>
        @endif

        <%-- CTA ثبت مدرسه فقط در حالت بدون عضویت (جریان بنیان‌گذار):
             به دانش‌آموز/والدِ دعوت‌شده پیشنهاد «مدرسه بسازید» نمی‌دهیم
             (تصمیم ۲۰۲۶-۰۷-۰۶؛ فرم به /schools/new منتقل شد). --%>
        @if(model.memberships().isEmpty())
            <%-- کاربرِ بدونِ مدرسه: دو مسیرِ کاملاً جدا (مدیرِ آینده / دعوت‌شده) به‌جای یک جمله‌ی مبهم.
                 دعوت‌شده باید بداند چه ایمیلی را به مدیر مدرسه بدهد (user-onboarding: roleless-user). --%>
            <section class="mb-5" aria-labelledby="roleless-title">
                <h2 class="title is-5" id="roleless-title">هنوز عضو هیچ مدرسه‌ای نیستید</h2>
                <div class="columns">
                    <div class="column">
                        <div class="box">
                            <h3 class="title is-6">مدیر یا صاحب مدرسه‌ام</h3>
                            <p class="mb-3">مدرسه‌ی خود را ثبت کنید؛ بلافاصله مدیر آن می‌شوید.</p>
                            <a class="button is-link" href="/schools/new">ثبت مدرسه</a>
                        </div>
                    </div>
                    <div class="column">
                        <div class="box" x-data="copyField">
                            <h3 class="title is-6">از طرف مدرسه دعوت شده‌ام</h3>
                            <p class="mb-3">
                                از مدیر مدرسه بخواهید شما را <strong>با همین ایمیل</strong> اضافه کند.
                                بعد از افزودن، مدرسه همین‌جا ظاهر می‌شود.
                            </p>
                            <div class="field has-addons">
                                <div class="control is-expanded">
                                    <input class="input" type="text" dir="ltr" readonly x-ref="field"
                                           value="${model.email()}" aria-label="ایمیل حساب شما">
                                </div>
                                <div class="control">
                                    <button class="button" type="button" @click="copy"
                                            x-text="copied ? 'کپی شد' : 'کپی'">کپی</button>
                                </div>
                            </div>
                            <p class="is-size-7">
                                ایمیل دعوت یا کد فعال‌سازی دارید؟
                                <a href="/activate">فعال‌سازی حساب</a>
                            </p>
                        </div>
                    </div>
                </div>
            </section>
        @else
            <div class="table-container">
            <table class="table is-fullwidth is-striped">
                <thead>
                <tr>
                    <th scope="col">مدرسه</th>
                    <th scope="col">نقش</th>
                    <th scope="col">وضعیت</th>
                </tr>
                </thead>
                <tbody>
                @for(var membership : model.memberships())
                    <tr>
                        <td>${membership.schoolName()}</td>
                        <td>${navbar.roleLabel(membership.schoolId(), membership.roleCode())}</td>
                        <td>
                            @if(membership.active())
                                <span class="tag is-success">فعال</span>
                            @else
                                <span class="tag is-danger">غیرفعال</span>
                            @endif
                        </td>
                    </tr>
                @endfor
                </tbody>
            </table>
            </div>
        @endif

        <%-- نشانی ورود مدرسه: فقط برای مدرسه‌هایی که کاربر در آن‌ها مدیرِ
             فعال است. داده سمت سرور رندر می‌شود (بدون fetch، بدون
             X-School-ID) و به سوییچرِ ناوبار واکنش نشان نمی‌دهد چون هر
             مدرسه‌ی مدیریت‌شده هم‌زمان فهرست می‌شود، نه فقط مدرسه‌ی انتخابی. --%>
        @if(!model.schoolEntries().isEmpty())
            <div class="box" x-data="schoolEntryLinks()">
                <h2 class="title is-5">نشانی ورود مدرسه</h2>
                <p class="is-size-7 has-text-grey mb-3">
                    این نشانی را برای معلمان، دانش‌آموزان و والدین بفرستید تا
                    از صفحهٔ ورود مدرسهٔ شما وارد شوند.
                </p>
                @for(var entry : model.schoolEntries())
                    <div class="mb-4">
                        <h3 class="title is-6 mb-2">${entry.schoolName()}</h3>
                        @if(entry.hasSlug())
                            <%-- slug از طریق data-attribute به Alpine می‌رسد، نه
                                 با درج مستقیم در عبارت JS - همان قاعده‌ای که
                                 باکس شماره تلفن بالاتر رعایت می‌کند. اشتراک‌گذاری
                                 اقدامِ اصلی است (برگه‌ی اشتراکِ گوشی)؛ «کپی نشانی»
                                 دومی (DESIGN.md §5a). --%>
                            <p class="app-url mb-3">
                                <a href="/s/${entry.slug()}" dir="ltr" data-slug="${entry.slug()}"
                                   x-text="entryUrl($el.dataset.slug)"></a>
                            </p>
                            <div class="buttons">
                                <button class="button is-primary" type="button" data-slug="${entry.slug()}"
                                        @click="share($el.dataset.slug)">
                                    @template.layout.icon(name = "share", size = 20)
                                    <span class="app-inline-gap-xs"></span>اشتراک‌گذاری
                                </button>
                                <button class="button is-light" type="button" data-slug="${entry.slug()}"
                                        @click="copy($el.dataset.slug)">
                                    کپی نشانی
                                </button>
                            </div>
                        @else
                            <p class="is-size-7 has-text-grey">
                                این مدرسه نشانی اختصاصی ندارد. نشانی فقط هنگام
                                ثبت مدرسه انتخاب می‌شود.
                            </p>
                        @endif
                    </div>
                @endfor
                <div class="notification is-danger mt-3" role="alert"
                     x-cloak x-show="errorMessage"><span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span x-text="errorMessage"></span></span></div>
                <div class="notification is-success mt-3" role="status" aria-live="polite"
                     x-cloak x-show="successMessage" x-text="successMessage"></div>
            </div>
        @endif

        <%-- شماره تلفن روی data-attribute (نه داخل عبارت x-data) قرار می‌گیرد
             تا از escape شدنِ صحیحِ HTML مطمئن باشیم - setPhoneNumber فقط طول
             را اعتبارسنجی می‌کند، نه نویسه‌ها، پس درج مستقیم داخل یک عبارت JS
             می‌توانست با یک تکِ‌کوتیشن در مقدار بشکند. --%>
        <div class="box" data-phone-number="${model.phoneNumber() == null ? "" : model.phoneNumber()}"
             x-data="phoneNumberField()" x-init="phoneNumber = $el.dataset.phoneNumber">
            <h2 class="title is-5">شماره تلفن</h2>
            <p class="is-size-7 has-text-grey mb-3">
                با ثبت شماره تلفن می‌توانید ربات بله را به حساب خود متصل کنید.
                اگر ورود پیامکی فعال باشد، می‌توانید با کد پیامکی هم وارد شوید.
            </p>
            <form @submit.prevent="save">
                <label class="label" for="dashboardPhone">شماره تلفن همراه</label>
                <div class="field has-addons">
                    <div class="control is-expanded">
                        <input class="input" id="dashboardPhone" type="tel" dir="ltr" x-model="phoneNumber"
                               autocomplete="tel" inputmode="tel" placeholder="۰۹۱۲۳۴۵۶۷۸۹"
                               aria-describedby="dashboardPhoneHelp" required>
                    </div>
                    <div class="control">
                        <button class="button is-link" type="submit" :class="{ 'is-loading': submitting }">
                            ذخیره
                        </button>
                    </div>
                </div>
                <p class="help" id="dashboardPhoneHelp">اگر از بله استفاده می‌کنید، همان شمارهٔ حساب بله را وارد کنید. نمونه: ۰۹۱۲۳۴۵۶۷۸۹</p>
            </form>
            <div class="notification is-danger mt-3" role="alert"
                 x-cloak x-show="errorMessage"><span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span x-text="errorMessage"></span></span></div>
            <div class="notification is-success mt-3" role="status" aria-live="polite"
                 x-cloak x-show="successMessage" x-text="successMessage"></div>
        </div>
    </div>
</section>
`)
