@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar
@param String mode

!{var staff = mode.equals("staff");
    var title = staff ? "مدیریت کلاس‌های تکمیلی" : "کلاس‌های تکمیلی من";}
@template.layout.main(title = title,
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/digits.js", "/js/date-input.js",
        "/js/school-api.js", "/js/extra-classes.js"),
    styles = java.util.List.of("/css/extra-classes.css"), content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="extraClasses('${mode}')"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container extra-classes-content">
        <header class="extra-classes-line mb-4">
            @template.layout.page-header(title = title)
            @if(staff)
                <button id="extra-class-create" class="button is-primary" type="button" x-ref="createButton" x-cloak
                        x-show="loaded && !blocked && !editing" :disabled="loading || busy"
                        @click="newSession">برنامه‌ریزی جلسه</button>
            @endif
        </header>
        @template.layout.school-scope(noSchoolMessage = "برای دیدن کلاس‌های تکمیلی، یک مدرسه انتخاب کنید.", successNotice = staff, content = @`
            <div x-cloak x-show="!blocked">
                <p class="mb-4" role="status" x-show="loading">در حال بارگذاری کلاس‌های تکمیلی…</p>
                <button class="button is-light mb-4" type="button" x-show="failed && !loading" @click="retry">تلاش دوباره</button>
                <p class="is-size-7 has-text-grey mb-3" x-show="timeZone">
                    منطقهٔ زمانی مدرسه <bdi dir="ltr" x-text="timeZone"></bdi>
                </p>
                @if(staff)
                    <template x-if="editing">
                        <form id="extra-class-form" class="box" @submit.prevent="saveSession" novalidate>
                            <h2 class="title is-5">برنامه‌ریزی جلسه</h2>
                            <div class="field">
                                <label class="label" for="extra-class-title">عنوان جلسه</label>
                                <input id="extra-class-title" class="input" type="text" dir="auto" x-ref="formTitle"
                                       x-model="form.title" :disabled="busy" :class="{ 'is-danger': errors.title }"
                                       :aria-invalid="Boolean(errors.title)" aria-describedby="extra-class-title-error">
                                <p id="extra-class-title-error" class="help is-danger" x-show="errors.title" x-text="errors.title"></p>
                            </div>
                            <div class="extra-classes-fields mb-4">
                                <div class="field mb-0">
                                    <label class="label" for="extra-class-class">کلاس</label>
                                    <div class="select is-fullwidth" :class="{ 'is-danger': errors.classId }">
                                        <select id="extra-class-class" x-model="form.classId" :disabled="busy"
                                                :aria-invalid="Boolean(errors.classId)" aria-describedby="extra-class-class-error">
                                            <option value="">کلاس را انتخاب کنید</option>
                                            <template x-for="classroom in classes" :key="classroom.id">
                                                <option :value="classroom.id" x-text="classLabel(classroom)"></option>
                                            </template>
                                        </select>
                                    </div>
                                    <p class="help" x-show="!classes.length">کلاسی برای انتخاب وجود ندارد.</p>
                                    <p id="extra-class-class-error" class="help is-danger" x-show="errors.classId" x-text="errors.classId"></p>
                                </div>
                                <div class="field mb-0">
                                    <label class="label" for="extra-class-teacher">معلم</label>
                                    <div class="select is-fullwidth" :class="{ 'is-danger': errors.teacherUserId }">
                                        <select id="extra-class-teacher" x-model="form.teacherUserId" :disabled="busy"
                                                :aria-invalid="Boolean(errors.teacherUserId)" aria-describedby="extra-class-teacher-error">
                                            <option value="">معلم را انتخاب کنید</option>
                                            <template x-for="teacher in teachers" :key="teacher.id">
                                                <option :value="teacher.id" x-text="teacherLabel(teacher)"></option>
                                            </template>
                                        </select>
                                    </div>
                                    <p class="help" x-show="!teachers.length">معلم واجد شرایطی برای انتخاب وجود ندارد.</p>
                                    <p id="extra-class-teacher-error" class="help is-danger" x-show="errors.teacherUserId" x-text="errors.teacherUserId"></p>
                                </div>
                            </div>
                            <p id="extra-class-date-hint" class="help mb-2" x-show="dateExample">
                                نمونهٔ تاریخ <bdi dir="ltr" x-text="dateExample"></bdi>
                            </p>
                            <p id="extra-class-time-hint" class="help mb-3">
                                زمان را به وقت مدرسه و با قالب <bdi dir="ltr" x-text="Calendar.digits('14:30')"></bdi> وارد کنید.
                            </p>
                            <div class="extra-classes-fields mb-4">
                                <template x-for="endpoint in ['start', 'end']" :key="endpoint">
                                    <div>
                                        <div class="field">
                                            <label class="label" :for="'extra-class-' + endpoint + '-date'"
                                                   x-text="endpoint === 'start' ? 'تاریخ شروع' : 'تاریخ پایان'"></label>
                                            <input :id="'extra-class-' + endpoint + '-date'" class="input" type="text" dir="ltr"
                                                   maxlength="10" x-model="form[endpoint + 'Date']"
                                                   @input="$nextTick(() => timeChanged(endpoint))" :disabled="busy"
                                                   :class="{ 'is-danger': errors[endpoint + 'Date'] }"
                                                   :aria-invalid="Boolean(errors[endpoint + 'Date'])"
                                                   :aria-describedby="'extra-class-date-hint extra-class-' + endpoint + '-date-error'">
                                            <p :id="'extra-class-' + endpoint + '-date-error'" class="help is-danger"
                                               x-show="errors[endpoint + 'Date']" x-text="errors[endpoint + 'Date']"></p>
                                        </div>
                                        <div class="field">
                                            <label class="label" :for="'extra-class-' + endpoint + '-time'"
                                                   x-text="endpoint === 'start' ? 'ساعت شروع' : 'ساعت پایان'"></label>
                                            <input :id="'extra-class-' + endpoint + '-time'" class="input" type="text" dir="ltr"
                                                   maxlength="5" x-model="form[endpoint + 'Time']"
                                                   @input="$nextTick(() => timeChanged(endpoint))" :disabled="busy"
                                                   :class="{ 'is-danger': errors[endpoint + 'Time'] }"
                                                   :aria-invalid="Boolean(errors[endpoint + 'Time'])"
                                                   :aria-describedby="'extra-class-time-hint extra-class-' + endpoint + '-time-error'">
                                            <p :id="'extra-class-' + endpoint + '-time-error'" class="help is-danger"
                                               x-show="errors[endpoint + 'Time']" x-text="errors[endpoint + 'Time']"></p>
                                        </div>
                                        <div class="field" x-show="offsetOptions(endpoint).length">
                                            <label class="label" :for="'extra-class-' + endpoint + '-offset'"
                                                   x-text="endpoint === 'start' ? 'اختلاف ساعت شروع با UTC' : 'اختلاف ساعت پایان با UTC'"></label>
                                            <div class="select is-fullwidth" :class="{ 'is-danger': errors[endpoint + 'Offset'] }">
                                                <select :id="'extra-class-' + endpoint + '-offset'" x-model="form[endpoint + 'Offset']"
                                                        :disabled="busy" :aria-invalid="Boolean(errors[endpoint + 'Offset'])"
                                                        :aria-describedby="'extra-class-' + endpoint + '-offset-hint extra-class-' + endpoint + '-offset-error'">
                                                    <option value="">اختلاف ساعت را انتخاب کنید</option>
                                                    <template x-for="option in offsetOptions(endpoint)" :key="option.value">
                                                        <option :value="option.value" dir="ltr" x-text="option.label"></option>
                                                    </template>
                                                </select>
                                            </div>
                                            <p :id="'extra-class-' + endpoint + '-offset-hint'" class="help">
                                                این ساعت محلی دو بار رخ می‌دهد. اختلاف مورد نظر با UTC را مشخص کنید.
                                            </p>
                                            <p :id="'extra-class-' + endpoint + '-offset-error'" class="help is-danger"
                                               x-show="errors[endpoint + 'Offset']" x-text="errors[endpoint + 'Offset']"></p>
                                        </div>
                                    </div>
                                </template>
                            </div>
                            <div class="buttons">
                                <button id="extra-class-save" class="button is-primary" type="submit" :disabled="busy"
                                        :class="{ 'is-loading': busy }">ثبت جلسه</button>
                                <button class="button is-light" type="button" :disabled="busy" @click="closeForm">انصراف</button>
                            </div>
                        </form>
                    </template>
                @endif
                <section x-show="loaded && !loading && !failed && !editing" aria-labelledby="extra-class-list-heading">
                    <div class="buttons mb-3" role="group" aria-label="بازهٔ جلسات">
                        <button type="button" class="button" :class="period === 'UPCOMING' ? 'is-primary is-light' : 'is-light'"
                                :aria-pressed="period === 'UPCOMING'" :disabled="busy || loading" @click="setPeriod('UPCOMING')">جلسات پیش‌رو</button>
                        <button type="button" class="button" :class="period === 'HISTORY' ? 'is-primary is-light' : 'is-light'"
                                :aria-pressed="period === 'HISTORY'" :disabled="busy || loading" @click="setPeriod('HISTORY')">سابقهٔ جلسات</button>
                    </div>
                    <h2 id="extra-class-list-heading" class="title is-5" tabindex="-1" x-ref="listHeading"
                        x-text="period === 'UPCOMING' ? 'برنامهٔ جلسات' : 'جلسات پایان‌یافته و لغوشده'"></h2>
                    <div class="field" x-show="items.length">
                        <label class="label" for="extra-class-search">جست‌وجو در این صفحه</label>
                        <input id="extra-class-search" class="input" type="search" dir="auto" x-model="query">
                    </div>
                    <p class="notification" x-show="!items.length && period === 'HISTORY'">جلسهٔ پایان‌یافته یا لغوشده‌ای وجود ندارد.</p>
                    @if(staff)
                        <p class="notification" x-show="!items.length && period === 'UPCOMING'">
                            جلسهٔ پیش‌رویی وجود ندارد. برای افزودن جلسه، «برنامه‌ریزی جلسه» را انتخاب کنید.
                        </p>
                    @else
                        <p class="notification" x-show="!items.length && period === 'UPCOMING'">
                            جلسهٔ پیش‌رویی برای شما وجود ندارد. جلسه‌های گذشته و لغوشده در «سابقهٔ جلسات» نمایش داده می‌شوند.
                        </p>
                    @endif
                    <p class="notification" x-show="items.length && !visibleItems.length">در این صفحه جلسه‌ای مطابق جست‌وجو پیدا نشد.</p>
                    <template x-for="item in visibleItems" :key="item.id">
                        <article class="box">
                            <div class="extra-classes-line mb-3">
                                <h3 class="title is-6"><bdi x-text="item.title"></bdi></h3>
                                <span class="tag is-light" x-text="statusLabel(item)"></span>
                            </div>
                            <p>شروع <time :datetime="item.startsAt" x-text="formatInstant(item.startsAt)"></time></p>
                            <p>پایان <time :datetime="item.endsAt" x-text="formatInstant(item.endsAt)"></time></p>
                            <p>کلاس <bdi x-text="sessionClass(item)"></bdi></p>
                            <p>معلم <bdi x-text="sessionTeacher(item)"></bdi></p>
                            @if(staff)
                                <div class="buttons mt-3" x-show="!item.canceledAt">
                                    <button type="button" class="button is-light" :disabled="busy || loading"
                                            :aria-label="'لغو جلسهٔ ' + item.title + '، کلاس ' + sessionClass(item) + '، معلم ' + sessionTeacher(item) + '، ' + formatInstant(item.startsAt)"
                                            @click="askCancellation(item, $el)">لغو جلسه</button>
                                </div>
                            @endif
                        </article>
                    </template>
                    <nav class="buttons" aria-label="صفحه‌بندی جلسات" x-show="page > 0 || hasNext">
                        <button type="button" class="button is-light" x-show="page > 0" :disabled="loading || busy"
                                @click="loadPage(page - 1)">صفحهٔ قبل</button>
                        <span class="is-size-7 has-text-grey" role="status" x-text="'صفحهٔ ' + Calendar.digits(page + 1)"></span>
                        <button type="button" class="button is-light" x-show="hasNext" :disabled="loading || busy"
                                @click="loadPage(page + 1)">صفحهٔ بعد</button>
                    </nav>
                </section>
                @if(staff)
                    <dialog class="box extra-classes-dialog" x-ref="cancellationDialog" aria-labelledby="extra-class-cancel-title"
                            aria-describedby="extra-class-cancel-body" @cancel="guardCancellation($event)" @close="cancellationClosed">
                        <h2 id="extra-class-cancel-title" class="title is-5">لغو جلسه</h2>
                        <p id="extra-class-cancel-body" class="mb-4">
                            جلسهٔ <bdi x-text="pendingCancellation?.title"></bdi>
                            برای کلاس <bdi x-text="sessionClass(pendingCancellation)"></bdi>
                            با معلم <bdi x-text="sessionTeacher(pendingCancellation)"></bdi> در
                            <time :datetime="pendingCancellation?.startsAt" x-text="pendingCancellation ? formatInstant(pendingCancellation.startsAt) : ''"></time>
                            لغو می‌شود و در سابقه می‌ماند.
                        </p>
                        <div class="buttons">
                            <button class="button is-light" type="button" autofocus :disabled="cancelSubmitting"
                                    @click="closeCancellation">بازگشت</button>
                            <button id="extra-class-confirm-cancel" class="button is-danger" type="button" :disabled="cancelSubmitting"
                                    :class="{ 'is-loading': cancelSubmitting }" @click="confirmCancellation">تأیید لغو جلسه</button>
                        </div>
                    </dialog>
                @endif
            </div>
        `)
    </div>
</main>
`)
