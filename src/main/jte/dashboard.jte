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
        <section x-data="schoolPosts(false, true)" x-cloak x-show="items.length || notice || retryPage !== null || $store.nav.permissions.includes('SCHOOL_POST_MANAGE')"
                 @story-published.window="if ($event.detail.id === schoolId) { notice = 'استوری منتشر شد.'; load(0); }"
                 @school-changed.window="changeSchool($event.detail.id)" @visibilitychange.document="refreshStoriesOnResume()"
                 @focus.window="refreshStoriesOnResume()" @pageshow.window="if ($event.persisted) refreshStoriesOnResume()"
                 class="box mb-5 dashboard-stories" :class="{ 'story-cards': storyCards }" aria-label="استوری‌های مدرسه">
            <div class="story-toolbar">
                <h2 class="title is-5 mb-0">استوری‌ها و اخبار فوری
                    @for(var school : navbar.schools())
                        <span x-show="schoolId === ${school.id()}">${school.name()}</span>
                    @endfor
                </h2>
                <span class="story-live" x-show="items.length">زنده • ۲۴ ساعت</span>
                <a class="is-size-7" href="/school-feed?stories" x-school-link>همهٔ استوری‌ها</a>
                <div class="story-mode" role="group" aria-label="نمایش استوری‌ها" x-show="items.length">
                    <button type="button" :aria-pressed="!storyCards" @click="storyCards = false">حلقه‌ای</button>
                    <button type="button" :aria-pressed="storyCards" @click="storyCards = true">کارت‌ها</button>
                </div>
                <button type="button" class="button is-primary is-small story-compose-button" @click="$dispatch('compose-story')"
                        x-show="$store.nav.permissions.includes('SCHOOL_POST_MANAGE')">＋ ثبت استوری</button>
            </div>
            <button type="button" class="button is-light" x-show="retryPage !== null"
                    @click="load(0)">تلاش دوباره برای دریافت استوری‌ها</button>
            <p role="status" class="help" x-show="notice" x-text="notice"></p>
            @template.school-posts.stories(dashboard = true)
        </section>
        <div x-data="schoolPosts(true, false, true)" @compose-story.window="openComposer()"
             @school-changed.window="if ($refs.composer.open) $refs.composer.close()">
            <dialog class="edu-dialog story-composer" x-ref="composer" aria-labelledby="composer-title"
                    :closedby="busy || pendingPublication ? 'none' : 'closerequest'"
                    @keydown.escape.window="if ($el.open) { $event.preventDefault(); if (!$event.repeat) requestComposerClose(); }"
                    @beforeunload.window="guardComposerExit($event)"
                    @cancel.prevent="requestComposerClose()" @close="resetComposer()">
                <header class="edu-dialog-head">
                    <h2 class="title is-5 mb-0" id="composer-title">ثبت استوری</h2>
                    <button type="button" class="delete" aria-label="انصراف" :disabled="!!busy" @click="requestComposerClose()"></button>
                </header>
                <p role="status" x-show="loading">در حال دریافت گیرندگان…</p>
                <p role="alert" x-ref="publishError" tabindex="-1" class="notification is-danger" :hidden="!error || confirmDiscard" x-text="error"></p>
                <button type="button" class="button is-light" x-show="error && !canCompose" @click="openComposer()">تلاش دوباره</button>
                <div x-show="canCompose && !confirmDiscard" class="composer-body">
                    @template.school-posts.compose(storyOnly = true)
                    <aside class="composer-preview">
                        <p>پیش‌نمایش • ۲۴ ساعت</p>
                        <template x-if="previewUrl">
                            <video class="story-preview" :src="previewUrl" controls playsinline preload="metadata"></video>
                        </template>
                        <strong dir="auto" x-text="draft.title || 'عنوان استوری'"></strong>
                        <p dir="auto" x-text="draft.body || 'متن استوری'"></p>
                    </aside>
                </div>
                <footer class="buttons mt-4" x-show="!confirmDiscard">
                    <button type="submit" form="school-post-form" x-ref="publishStory" class="button is-primary" :class="{ 'is-loading': busy }"
                            :disabled="busy !== null || !canCompose">انتشار استوری</button>
                    <button type="button" class="button is-light" :disabled="!!busy" @click="requestComposerClose()">انصراف</button>
                    <template x-if="!busy">
                        <a href="/school-posts?stories" x-school-link>مدیریت استوری‌ها</a>
                    </template>
                </footer>
                <div x-show="confirmDiscard">
                    <p id="discard-story-message">با بستن این پنجره پیش‌نویس استوری از دست می‌رود.</p>
                    <div class="buttons mt-4">
                        <button type="button" class="button is-light" x-ref="keepStory" aria-describedby="discard-story-message"
                                @click="requestComposerClose()">ادامهٔ ویرایش</button>
                        <button type="button" class="button is-danger" @click="$refs.composer.close()">حذف پیش‌نویس</button>
                    </div>
                </div>
            </dialog>
        </div>

        <header class="app-dashboard-welcome">
            <div>
                @for(var school : navbar.schools())
                    @if(school.currentYear() != null)
                        <p class="app-dashboard-year is-size-7" x-data x-cloak x-show="$store.nav.selectedSchoolId === ${school.id()}">
                            <span x-text="'امروز: ' + Calendar.formatDate('${school.today().toString()}')"></span> •
                            <span>سال تحصیلی جاری: <span dir="ltr">${school.currentYearDisplay()}</span></span>
                        </p>
                    @endif
                @endfor
                <h1 class="title is-4">سلام، ${model.fullName()} عزیز 👋</h1>
                @for(var school : navbar.schools())
                    @for(var role : school.roles())
                        <p class="app-dashboard-identity is-size-7" x-data x-cloak
                           x-show="$store.nav.selectedSchoolId === ${school.id()} && $store.nav.selectedRole === '${role}'">
                            ${navbar.roleLabel(school.id(), role)} • ${school.name()}
                        </p>
                    @endfor
                @endfor
                <p class="is-sr-only"><bdi dir="ltr">${model.email()}</bdi></p>
            </div>
            <div class="welcome-links" x-data>
                <a class="button" href="/settings" x-school-link x-cloak x-show="$store.nav.permissions.includes('SCHOOL_SETTINGS_MANAGE')">تنظیمات مدرسه</a>
                @for(var link : NavCatalog.dailyShortcuts())
                    @if(link.isFeatured())
                        <a class="button app-dashboard-welcome-action" href="${link.href()}" x-school-link x-data x-cloak
                           x-show="${link.shortcutVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
                            @template.layout.icon(name = link.icon(), size = 16)
                            <span>${link.label()}</span>
                        </a>
                    @endif
                @endfor
            </div>
        </header>

        <%-- «خلاصهٔ من» دانش‌آموز: آخرین نمره‌ها، آزمون‌های پیش‌رو و غیبتِ امسال (changes/student-summary.md) --%>
        @if(!model.ownSummaries().isEmpty())
            <section class="mb-5" aria-labelledby="dashboard-summary-title" x-data
                     x-cloak x-show="$store.nav.selectedRole === 'STUDENT' && [@for(var own : model.ownSummaries())${own.schoolId()},@endfor].includes($store.nav.selectedSchoolId)" id="dashboardStudentSummary">
                <h2 class="title is-5" id="dashboard-summary-title">خلاصه‌ی من</h2>
                @for(var own : model.ownSummaries())
                    <div class="box" x-show="$store.nav.selectedSchoolId === ${own.schoolId()}">
                        @if(model.ownSummaries().size() > 1)
                            <h3 class="title is-6 mb-2">${own.schoolName()}</h3>
                        @endif
                        @template.layout.student-summary(summary = own.summary(), gradesHref = "/my-grades?school=" + own.schoolId())
                    </div>
                @endfor
            </section>
        @endif

        <section class="dashboard-review mb-5" x-data x-cloak x-show="$store.nav.pending > 0 || $store.nav.pendingError">
            <span class="app-tile">@template.layout.icon(name = "check", size = 24)</span>
            <div x-show="$store.nav.pending > 0">
                <h2 class="title is-6 mb-1">صف تأیید و نظارت مدیر • <span x-text="Calendar.digits($store.nav.pending)"></span> مورد در انتظار بررسی</h2>
                <p>تکالیف کلاسی در انتظار بررسی و انتشار شما هستند.</p>
            </div>
            <p x-show="$store.nav.pendingError" role="alert">تعداد تکالیف در انتظار بررسی دریافت نشد.</p>
            <button type="button" class="button" x-show="$store.nav.pendingError" @click="$dispatch('approval-retry')">تلاش دوباره</button>
            <a href="/approval-queue" x-school-link class="button">بررسی و تأیید تکالیف</a>
        </section>

        <%-- «کلاس‌های من»: فقط برای معلمِ فعالِ یک مدرسه (چکِ literal TEACHER در کنترلر)؛ کلاس‌ها و وضعیتِ
             حضور و غیابِ امروز از TeacherClassesAssembler می‌آیند. مدرسه‌ی بدونِ کلاس پیامِ روشن می‌گیرد. --%>
        @for(var mine : model.teacherClasses())
            <section class="mb-5" aria-labelledby="dashboard-my-classes-${mine.schoolId()}" x-data x-cloak
                     x-show="$store.nav.selectedSchoolId === ${mine.schoolId()} && $store.nav.selectedRole === 'TEACHER'">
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
                                    <p class="mb-2" x-show="$store.nav.permissions.includes('GRADES_EDIT')">
                                        <a class="button is-light is-small" href="/grades?class=${klass.classId()}" x-school-link="${mine.schoolId()}">ثبت نمره</a>
                                    </p>
                                    @if(klass.taken())
                                        <p><span class="tag is-success is-light">حضور و غیاب امروز ثبت شد</span></p>
                                    @elseif(klass.pending())
                                        <p><a class="button is-link is-small" href="/attendance?class=${klass.classId()}" x-data x-school-link="${mine.schoolId()}">ثبت حضور و غیاب امروز</a></p>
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
                    <div class="ward-options" x-data="familyPicker()" x-effect="selectSchool($store.nav.selectedSchoolId)">
                        <div class="buttons" role="group" aria-label="انتخاب فرزند" x-show="count > 1">
                            @for(var child : model.wards())
                                <button type="button" class="button" data-school="${child.schoolId()}" data-child="${child.studentId()}"
                                        x-show="$store.nav.selectedSchoolId === ${child.schoolId()}"
                                        :aria-pressed="$store.nav.wardId === ${child.studentId()}"
                                        @click="$store.nav.wardId = ${child.studentId()}">${child.name()}</button>
                            @endfor
                        </div>
                        <p class="notification is-light" x-show="!count">فرزندی در این مدرسه به حساب شما متصل نیست.</p>
                    </div>
                    <div class="columns is-multiline is-variable is-3">
                        @for(var ward : model.wards())
                            <div class="column is-12" x-show="$store.nav.selectedSchoolId === ${ward.schoolId()} && $store.nav.wardId === ${ward.studentId()}">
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
                     x-data="setupChecklist" data-school-id="${checklist.schoolId()}" x-cloak x-show="!hidden && $store.nav.selectedSchoolId === ${checklist.schoolId()} && $store.nav.permissions.includes('CLASS_MANAGE')">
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
                                <a class="app-setup-step-label" href="${step.href()}" x-school-link="${checklist.schoolId()}">${step.label()}</a>
                                <span class="is-size-7 has-text-grey">${step.hint()}</span>
                            @endif
                        </li>
                    @endfor
                </ul>
            </section>
        @endfor

        <div class="app-dashboard-overview">
            <section class="app-dashboard-overview-item student-stat" aria-labelledby="student-stat-title"
                     x-data="dashboardMetric('students/counts', 'STUDENT_VIEW')" x-effect="refresh($store.nav)"
                     x-cloak x-show="loading || value !== null || error">
                <div class="box app-dashboard-stat">
                    <div class="app-dashboard-stat-heading">
                        <h2 class="title is-6 mb-0" id="student-stat-title">کل دانش‌آموزان فعال</h2>
                        <span class="app-tile">@template.layout.icon(name = "people", size = 20)</span>
                    </div>
                    <p role="status" x-show="loading">در حال دریافت آمار…</p>
                    <p x-show="value !== null">
                        <strong x-text="Calendar.digits(value?.students ?? 0)"></strong> نفر
                        <span x-show="value?.classes">در <span x-text="Calendar.digits(value?.classes ?? 0)"></span> کلاس</span>
                    </p>
                    <button class="button is-light" type="button" x-show="error" @click="refresh($store.nav)">دریافت دوبارهٔ آمار</button>
                </div>
            </section>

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
                        <p class="mt-3 mb-0"><a x-school-link href="/attendance/report">غایبان امروز</a></p>
                    </div>
                </section>
              @endif
            @endfor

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
                        <p class="mt-3 mb-0"><a href="/finance" x-school-link>امور مالی</a></p>
                    </div>
                </section>
              @endif
            @endfor
            <section class="app-dashboard-overview-item exam-stat" aria-labelledby="exam-stat-title"
                     x-data="dashboardMetric('exams/active-count', 'EXAM_VIEW')" x-effect="refresh($store.nav)"
                     x-cloak x-show="loading || value !== null || error">
                <div class="box app-dashboard-stat">
                    <div class="app-dashboard-stat-heading">
                        <h2 class="title is-6 mb-0" id="exam-stat-title">آزمون‌های فعال مدرسه</h2>
                        <span class="app-tile">@template.layout.icon(name = "exam", size = 20)</span>
                    </div>
                    <p role="status" x-show="loading">در حال دریافت آمار…</p>
                    <p x-show="value !== null"><strong x-text="Calendar.digits(value ?? 0)"></strong> آزمون آنلاین</p>
                    <button class="button is-light" type="button" x-show="error" @click="refresh($store.nav)">دریافت دوبارهٔ آمار</button>
                </div>
            </section>
        </div>

        <div class="dashboard-charts">
            @if(navbar.schools().stream().anyMatch(school -> school.currentYear() != null && school.roles().contains("SCHOOL_ADMIN")))
                <section class="dashboard-chart" aria-labelledby="school-grade-trend-title" x-data="dashboardGradeAverages()"
                         x-cloak x-show="schoolId" @school-changed.window="selectSchool()"
                         x-init="$watch('$store.nav.selectedRole', () => selectSchool()); selectSchool()">
                    @for(var school : navbar.schools())
                        @if(school.currentYear() != null)
                            <span hidden data-grade-trend-school="${school.id()}" data-year="${school.currentYear()}"></span>
                        @endif
                    @endfor
                    <div class="box">
                        <header class="chart-heading">
                            <h2 class="title is-6 mb-0 chart-title" id="school-grade-trend-title">@template.layout.icon(name = "grades", size = 20)روند عملکرد و نمرات تحصیلی</h2>
                            <div class="story-mode" role="group" aria-label="نمایش میانگین نمره‌ها" x-show="rows.length">
                                <button type="button" :aria-pressed="!byTerm" @click="setView(false)">به تفکیک دروس</button>
                                <button type="button" :aria-pressed="byTerm" @click="setView(true)">سیر زمانی نوبت‌ها</button>
                            </div>
                        </header>
                        <p class="is-size-7 has-text-grey mb-3">میانگین نمره‌های عددی ثبت‌شده در سال تحصیلی جاری از ۲۰</p>
                        <p role="status" x-show="loading">در حال بارگذاری…</p>
                        <div role="alert" x-show="error">
                            <p x-text="error"></p>
                            <button class="button is-light mt-2" type="button" @click="load()">تلاش دوباره</button>
                        </div>
                        <p x-show="!loading && !error && !rows.length">هنوز نمرهٔ عددی برای این سال ثبت نشده است.</p>
                        <div class="grade-plot" x-show="visiblePoints.length">
                            <div class="grade-scale" aria-hidden="true"><span>۲۰</span><span>۱۵</span><span>۱۰</span><span>۵</span><span>۰</span></div>
                            <svg viewBox="0 0 600 160" preserveAspectRatio="none" aria-hidden="true">
                                <defs><linearGradient id="grade-fill" x2="0" y2="1">
                                    <stop stop-color="#0d9488" stop-opacity=".32"/>
                                    <stop offset="1" stop-color="#0d9488" stop-opacity=".02"/>
                                </linearGradient></defs>
                                <path fill="url(#grade-fill)" :d="visiblePoints.length > 1 ? line + ' L' + (600 - 300 / visiblePoints.length) + ' 160 L' + 300 / visiblePoints.length + ' 160 Z' : ''"/>
                                <line x1="0" x2="600" :y1="160 - summary.average * 8" :y2="160 - summary.average * 8"
                                      stroke="currentColor" stroke-dasharray="6 5" vector-effect="non-scaling-stroke"/>
                                <path :d="line" stroke="#0d9488" stroke-width="2.5" vector-effect="non-scaling-stroke" fill="none"/>
                            </svg>
                            <ol>
                                <template x-for="(point, index) in visiblePoints" :key="index">
                                    <li>
                                        <div class="grade-axis"><span :style="{ bottom: point.score * 5 + '%' }"></span></div>
                                        <span x-text="point.label"></span>
                                        <small x-show="point.grade" x-text="point.grade"></small>
                                        <strong x-text="Calendar.digits(point.score)"></strong>
                                    </li>
                                </template>
                            </ol>
                        </div>
                        <footer class="metric-foot" x-show="summary.count">
                            <span class="compare-key">میانگین سال مدرسه <strong x-text="Calendar.digits(summary.average ?? 0)"></strong></span>
                            <span x-text="Calendar.digits(summary.count) + ' نمرهٔ ثبت‌شده'"></span>
                        </footer>
                        <div class="chart-controls" x-show="points.length > 6">
                            <button type="button" class="button is-light" :disabled="page === 0" @click="page--">قبلی</button>
                            <span x-text="Calendar.digits(page + 1) + ' از ' + Calendar.digits(Math.ceil(points.length / 6))"></span>
                            <button type="button" class="button is-light" :disabled="(page + 1) * 6 >= points.length" @click="page++">بعدی</button>
                        </div>
                    </div>
                </section>
            @endif
            @if(!model.attendanceToday().isEmpty())
                <section class="dashboard-chart" aria-labelledby="dashboard-attendance-trend-title" x-data="dashboardAttendanceTrend()"
                         x-cloak x-show="schoolId" @school-changed.window="selectSchool()"
                         x-init="$watch('$store.nav.selectedRole', () => selectSchool()); selectSchool()">
                    @for(var attendance : model.attendanceToday())
                        <span hidden data-attendance-trend-school="${attendance.schoolId()}"></span>
                    @endfor
                    <div class="box">
                        <header class="chart-heading">
                            <h2 class="title is-6 mb-0 chart-title" id="dashboard-attendance-trend-title">@template.layout.icon(name = "check", size = 20)شاخص‌ها و آمار حضور و غیاب</h2>
                            <div class="story-mode" role="group" aria-label="بازهٔ حضور" x-show="rows.length">
                                <button type="button" :aria-pressed="!distribution" @click="distribution = false">هفتگی</button>
                                <button type="button" :aria-pressed="distribution" @click="distribution = true">توزیع کل</button>
                            </div>
                        </header>
                        <p class="is-size-7 has-text-grey mb-3">۳۰ روز اخیر در سال تحصیلی جاری</p>
                        <p role="status" x-show="loading">در حال بارگذاری…</p>
                        <div class="notification is-danger" role="alert" x-show="error">
                            <p x-text="error"></p>
                            <button type="button" class="button is-light mt-2" @click="load()">تلاش دوباره</button>
                        </div>
                        <p x-show="!loading && !error && !rows.length">در این بازه از سال تحصیلی جاری داده‌ای برای نمایش نیست.</p>
                        <div x-show="days.length">
                            <div class="chart-legend">
                                <span>حاضر</span><span>غیبت موجه</span><span>غیبت غیرموجه</span><span>— بدون داده</span>
                            </div>
                            <div class="attendance-total" x-show="distribution">
                                <div class="attendance-stack" aria-hidden="true" x-show="summary.expected">
                                    <template x-for="part in segments(summary)" :key="part.key">
                                        <span :class="part.key" :style="{width: part.width + '%'}"></span>
                                    </template>
                                </div>
                                <p x-show="!summary.expected">برای محاسبهٔ توزیع، حضوری ثبت نشده است.</p>
                            </div>
                            <ul class="dashboard-analytics-days" x-show="!distribution">
                                <template x-for="row in days" :key="row.day">
                                    <li :title="Calendar.formatDate(row.day) + ' • ' + coverage(row)">
                                        <div class="attendance-bar" aria-hidden="true" :class="{ 'has-roll': row.presentPercent !== null }">
                                            <template x-for="part in segments(totals([row]))" :key="part.key">
                                                <span :class="part.key" :style="{ height: part.width + '%' }"></span>
                                            </template>
                                        </div>
                                        <time :datetime="row.day" x-text="dayName(row.day)"></time>
                                        <strong x-text="row.presentPercent === null ? '—' : Calendar.digits(row.presentPercent) + '٪'"></strong>
                                    </li>
                                </template>
                            </ul>
                            <footer class="metric-foot" x-show="summary.expected">
                                <template x-for="part in segments(summary)" :key="part.key">
                                    <span x-text="part.label + ' ' + Calendar.digits(part.count) + ' (' + Calendar.digits(Math.floor(part.width)) + '٪)'"></span>
                                </template>
                                <span x-text="Calendar.digits(summary.expected) + ' نفرروز در ' + Calendar.digits(summary.days) + ' روز دارای ثبت'"></span>
                            </footer>
                            <div class="chart-controls" x-show="!distribution">
                                <button type="button" class="button is-light" x-show="rows.length > 7" :disabled="(page + 1) * 7 >= rows.length" @click="page++">قبلی</button>
                                <span dir="ltr" aria-live="polite" x-text="days.length ? Calendar.formatDate(days[0].day) + ' – ' + Calendar.formatDate(days[days.length - 1].day) : ''"></span>
                                <button type="button" class="button is-light" x-show="rows.length > 7" :disabled="page === 0" @click="page--">بعدی</button>
                            </div>
                            <details>
                                <summary>جزئیات ثبت حضور و غیاب</summary>
                                <p>تأخیر در تعداد حاضران است. فقط کلاس‌های دارای ثبت در درصدها محاسبه می‌شوند.</p>
                                <template x-for="row in distribution ? rows : days" :key="row.day">
                                    <p><time dir="ltr" :datetime="row.day" x-text="Calendar.formatDate(row.day)"></time> · <span x-text="coverage(row)"></span>
                                        <span x-show="row.presentPercent !== null" x-text="segments(totals([row])).map(part => part.label + ' ' + Calendar.digits(part.count)).join(' · ')"></span></p>
                                </template>
                            </details>
                        </div>
                        <a class="button is-light mt-3" :href="'/attendance/report?school=' + schoolId">گزارش حضور و غیاب</a>
                    </div>
                </section>
            @endif
        </div>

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
                    <p x-show="!loading && !error && !visibleStudents.length">برای سال تحصیلی جاری نمره‌ای ثبت نشده است.</p>
                    <template x-for="student in visibleStudents" :key="student.id">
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
                    <p class="mt-3"><a href="/my-grades" x-school-link>کارنامه</a></p>
                </div>
            </section>
        @endif

        <%-- «دسترسی سریع»: همان لینک‌های سایدبار، از منبع واحد NavCatalog (فقط
             نمایش - کنترل دسترسی سمت سرور می‌ماند). نقشِ انتخاب‌شده از
             $store.nav (آینه‌ی سوییچر navbar.js) می‌آید؛ کاربر بدون عضویت نقشی
             ندارد و کل بخش پنهان می‌ماند. x-data خالی لازم است: Alpine فقط داخل
             یک x-data ریشه را راه‌اندازی می‌کند و این بخش ریشه‌ی دیگری ندارد. --%>
        <section class="box mb-5 dashboard-shortcuts" aria-labelledby="dashboard-shortcuts-title" x-data
                 x-cloak x-show="${NavCatalog.anyShortcutVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
            <h2 class="title is-5" id="dashboard-shortcuts-title">دسترسی سریع به امکانات سامانه</h2>
            <div class="shortcut-grid">
                @for(var link : NavCatalog.orderedShortcuts())
                    <div class="shortcut-cell" x-cloak x-show="${link.gridVisibleWhen("$store.nav.selectedRole", "$store.nav.permissions")}">
                        <a class="app-shortcut" href="${link.href()}" data-shortcut x-school-link title="${link.description()}">
                            <span class="app-tile">@template.layout.icon(name = link.icon(), size = 24)</span>
                            <span>${link.label()}</span>
                        </a>
                    </div>
                @endfor
            </div>
        </section>

        <div class="dashboard-links">
        <%-- «رویدادهای نزدیک»: رویدادهای برنامه‌ی سالانه‌ی مدرسه‌ی انتخاب‌شده که پنجره‌ی یادآوری‌شان شروع شده
             (openspec/changes/event-reminders.md). کاملاً client-side از /api/me/schools/{id}/upcoming-events؛ برای
             غیرگیرنده لیست خالی می‌آید. بخش تا وقتی رویدادی نباشد (بارگذاری، لیست خالی، مدرسه‌ی انتخاب‌نشده، خطا)
             پنهان می‌ماند. --%>
        <section class="mb-5" aria-labelledby="dashboard-upcoming-title" x-data="dashboardUpcoming()"
                 x-cloak x-show="rows.length > 0" id="dashboardUpcoming">
            <div class="box">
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
                <p class="mt-3 mb-0"><a x-school-link href="/yearly-plan">برنامه‌ی سالانه</a></p>
            </div>
        </section>
        @if(!model.schoolEntries().isEmpty())
            <div class="box portal-card" x-data="schoolEntryLinks()" @school-changed.window="resetFeedback()" x-cloak x-show="[@for(var entry : model.schoolEntries())${entry.schoolId()},@endfor].includes($store.nav.selectedSchoolId)">
                <h2 class="title is-5">نشانی ورود مدرسه</h2>
                <p class="is-size-7 has-text-grey mb-3">
                    این نشانی را برای معلمان، دانش‌آموزان و والدین بفرستید تا
                    از صفحهٔ ورود مدرسهٔ شما وارد شوند.
                </p>
                @for(var entry : model.schoolEntries())
                    <div class="mb-4" x-show="$store.nav.selectedSchoolId === ${entry.schoolId()}">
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
        </div>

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

                <p class="mt-3 mb-0"><a x-school-link href="/my-timetable">برنامه‌ی کل هفته</a></p>
            </div>
        </section>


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


        <%-- شماره تلفن روی data-attribute (نه داخل عبارت x-data) قرار می‌گیرد
             تا از escape شدنِ صحیحِ HTML مطمئن باشیم - setPhoneNumber فقط طول
             را اعتبارسنجی می‌کند، نه نویسه‌ها، پس درج مستقیم داخل یک عبارت JS
             می‌توانست با یک تکِ‌کوتیشن در مقدار بشکند. --%>
        <div class="box" id="account-contact" data-phone-number="${model.phoneNumber() == null ? "" : model.phoneNumber()}"
             x-data="phoneNumberField()" @phone-updated.window="syncSavedPhone($event.detail)" x-init="phoneNumber = $el.dataset.phoneNumber">
            <h2 class="title is-5">شماره تلفن</h2>
            <p class="is-size-7 has-text-grey mb-3">
                با ثبت شماره تلفن می‌توانید ربات بله را به حساب خود متصل کنید.
                اگر ورود پیامکی فعال باشد، می‌توانید با کد پیامکی هم وارد شوید.
            </p>
            <form @submit.prevent="save">
                <label class="label" for="dashboardPhone">شماره تلفن همراه</label>
                <div class="field has-addons">
                    <div class="control is-expanded">
                        <input class="input" id="dashboardPhone" type="tel" dir="ltr" x-model="phoneNumber" :disabled="submitting"
                               @input="successMessage = errorMessage = ''"
                               autocomplete="tel" inputmode="tel" placeholder="۰۹۱۲۳۴۵۶۷۸۹"
                               aria-describedby="dashboardPhoneHelp" required>
                    </div>
                    <div class="control">
                        <button class="button is-link" type="submit" :disabled="submitting" :class="{ 'is-loading': submitting }">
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
