@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar
@param String mode

!{var title = switch (mode) {
    case "staff" -> "مدیریت جلسات مشاوره";
    case "notes" -> "یادداشت‌های مشاوره";
    default -> "جلسات مشاورهٔ من";
};}
@template.layout.main(title = title,
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/digits.js", "/js/date-input.js",
            "/js/school-api.js", "/js/counseling.js"),
    styles = java.util.List.of("/css/counseling.css"), content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="counselingPage('${mode}')"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container counseling-content">
        <header class="counseling-line mb-4">
            @template.layout.page-header(title = title)
            @if(mode.equals("staff"))
                <button id="counseling-new-booking" class="button is-primary" type="button" x-ref="newBooking" x-cloak
                        x-show="loaded && !blocked && !editing" :disabled="busy" @click="startBooking">رزرو جلسه</button>
            @endif
        </header>
        @template.layout.school-scope(noSchoolMessage = "برای دیدن جلسات مشاوره، یک مدرسه انتخاب کنید.", content = @`
            <div x-cloak x-show="!blocked">
                @if(mode.equals("staff"))
                    <template x-if="editing">
                        <form class="box" @submit.prevent="saveAppointment" novalidate>
                            <h2 class="title is-5" x-text="editing === 'new' ? 'رزرو جلسه' : 'تغییر زمان جلسه'"></h2>
                            <div class="counseling-fields" x-show="editing === 'new'">
                                <div class="field mb-0">
                                    <label class="label" for="counseling-student">دانش‌آموز</label>
                                    <div class="select is-fullwidth" :class="{ 'is-danger': errors.studentId }">
                                        <select id="counseling-student" x-ref="bookingStudent" x-model="form.studentId"
                                                :disabled="busy" :aria-invalid="Boolean(errors.studentId)"
                                                aria-describedby="counseling-student-error">
                                            <option value="">دانش‌آموز را انتخاب کنید</option>
                                            <template x-for="student in students" :key="student.id">
                                                <option :value="student.id" x-text="choiceLabel(student, students)"></option>
                                            </template>
                                        </select>
                                    </div>
                                    <p id="counseling-student-error" class="help is-danger" x-show="errors.studentId" x-text="errors.studentId"></p>
                                </div>
                                <div class="field mb-0">
                                    <label class="label" for="counseling-counselor">مشاور</label>
                                    <div class="select is-fullwidth" :class="{ 'is-danger': errors.counselorUserId }">
                                        <select id="counseling-counselor" x-model="form.counselorUserId"
                                                :disabled="busy" :aria-invalid="Boolean(errors.counselorUserId)"
                                                aria-describedby="counseling-counselor-error">
                                            <option value="">مشاور را انتخاب کنید</option>
                                            <template x-for="counselor in counselors" :key="counselor.id">
                                                <option :value="counselor.id" x-text="choiceLabel(counselor, counselors)"></option>
                                            </template>
                                        </select>
                                    </div>
                                    <p id="counseling-counselor-error" class="help is-danger" x-show="errors.counselorUserId" x-text="errors.counselorUserId"></p>
                                </div>
                            </div>
                            <template x-if="editing === 'reschedule' && editingAppointment">
                                <div class="counseling-line mb-4" aria-label="افراد جلسه">
                                    <p>دانش‌آموز <bdi x-text="choiceLabel({ id: editingAppointment.studentId, name: editingAppointment.studentName || 'دانش‌آموز' }, students)"></bdi></p>
                                    <p>مشاور <bdi x-text="choiceLabel({ id: editingAppointment.counselorUserId, name: editingAppointment.counselorName || 'مشاور مدرسه' }, counselors)"></bdi></p>
                                </div>
                            </template>
                            <p class="help mb-3" id="counseling-date-hint">
                                نمونهٔ تاریخ <bdi x-text="DateInput.format(DateInput.today())"></bdi>
                            </p>
                            <p class="help mb-3" id="counseling-time-hint">
                                ساعت را به وقت دستگاه (<bdi dir="ltr" x-text="deviceTimeZone"></bdi>) و با قالب
                                <bdi dir="ltr" x-text="Calendar.digits('14:30')"></bdi> وارد کنید.
                            </p>
                            <div class="counseling-fields mb-4">
                        <div class="field mb-0">
                            <label class="label" for="counseling-start-date">تاریخ شروع</label>
                            <input id="counseling-start-date" class="input" type="text" dir="ltr" maxlength="10" x-ref="bookingStart"
                                   x-model="form.startDate" :disabled="busy" :class="{ 'is-danger': errors.startDate }"
                                   :aria-invalid="Boolean(errors.startDate)" aria-describedby="counseling-date-hint counseling-start-date-error">
                            <p id="counseling-start-date-error" class="help is-danger" x-show="errors.startDate" x-text="errors.startDate"></p>
                        </div>
                        <div class="field mb-0">
                            <label class="label" for="counseling-start-time">ساعت شروع</label>
                            <input id="counseling-start-time" class="input" type="text" dir="ltr" maxlength="5"
                                   x-model="form.startTime" :disabled="busy" :class="{ 'is-danger': errors.startTime }"
                                   :aria-invalid="Boolean(errors.startTime)" aria-describedby="counseling-time-hint counseling-start-time-error">
                            <p id="counseling-start-time-error" class="help is-danger" x-show="errors.startTime" x-text="errors.startTime"></p>
                        </div>
                        <div class="field mb-0">
                            <label class="label" for="counseling-end-date">تاریخ پایان</label>
                            <input id="counseling-end-date" class="input" type="text" dir="ltr" maxlength="10"
                                   x-model="form.endDate" :disabled="busy" :class="{ 'is-danger': errors.endDate }"
                                   :aria-invalid="Boolean(errors.endDate)" aria-describedby="counseling-date-hint counseling-end-date-error">
                            <p id="counseling-end-date-error" class="help is-danger" x-show="errors.endDate" x-text="errors.endDate"></p>
                        </div>
                        <div class="field mb-0">
                            <label class="label" for="counseling-end-time">ساعت پایان</label>
                            <input id="counseling-end-time" class="input" type="text" dir="ltr" maxlength="5"
                                   x-model="form.endTime" :disabled="busy" :class="{ 'is-danger': errors.endTime }"
                                   :aria-invalid="Boolean(errors.endTime)" aria-describedby="counseling-time-hint counseling-end-time-error">
                            <p id="counseling-end-time-error" class="help is-danger" x-show="errors.endTime" x-text="errors.endTime"></p>
                        </div>
                            </div>
                            <template x-for="endpoint in ['start', 'end']" :key="endpoint">
                                <div class="field mb-4" x-show="timeOffsets(endpoint).length">
                                    <label class="label" :for="'counseling-' + endpoint + '-offset'"
                                           x-text="endpoint === 'start' ? 'اختلاف ساعت شروع با UTC' : 'اختلاف ساعت پایان با UTC'"></label>
                                    <div class="select is-fullwidth" :class="{ 'is-danger': errors[endpoint + 'Offset'] }">
                                        <select :id="'counseling-' + endpoint + '-offset'" x-model="form[endpoint + 'Offset']"
                                                :disabled="busy" :aria-invalid="Boolean(errors[endpoint + 'Offset'])"
                                                :aria-describedby="'counseling-' + endpoint + '-offset-hint counseling-' + endpoint + '-offset-error'">
                                            <option value="">اختلاف ساعت را انتخاب کنید</option>
                                            <template x-for="option in timeOffsets(endpoint)" :key="option.value">
                                                <option :value="option.value" dir="ltr" x-text="option.label"></option>
                                            </template>
                                        </select>
                                    </div>
                                    <p class="help" :id="'counseling-' + endpoint + '-offset-hint'">
                                        این ساعت محلی دو بار رخ می‌دهد. اختلاف مورد نظر با UTC را انتخاب کنید.
                                    </p>
                                    <p class="help is-danger" :id="'counseling-' + endpoint + '-offset-error'"
                                       x-show="errors[endpoint + 'Offset']" x-text="errors[endpoint + 'Offset']"></p>
                                </div>
                            </template>
                            <div class="notification is-light" x-show="staleEdit">
                                <p class="mb-2">بارگذاری زمان تازه، مقادیر این فرم را با اطلاعات فعلی جلسه جایگزین می‌کند.</p>
                                <button class="button is-light" type="button" :disabled="busy"
                                        @click="reviewLatest()">بارگذاری زمان تازه</button>
                            </div>
                            <div class="buttons">
                                <button class="button is-primary" type="submit" :disabled="busy || staleEdit" :class="{ 'is-loading': busy }"
                                        x-text="editing === 'new' ? 'ثبت رزرو' : 'ذخیرهٔ تغییر زمان'"></button>
                                <button class="button is-light" type="button" :disabled="busy" @click="discardForm">انصراف</button>
                            </div>
                        </form>
                    </template>
                @endif

                <section x-show="!editing && !selected" aria-label="فهرست جلسات مشاوره">
                    <div class="buttons mb-3" role="group" aria-label="بازهٔ جلسات">
                        <button type="button" class="button" :class="period === 'UPCOMING' ? 'is-primary is-light' : 'is-light'"
                                :aria-pressed="period === 'UPCOMING'" :disabled="busy"
                                @click="setPeriod('UPCOMING')">جلسات پیش‌رو</button>
                        <button type="button" class="button" :class="period === 'HISTORY' ? 'is-primary is-light' : 'is-light'"
                                :aria-pressed="period === 'HISTORY'" :disabled="busy"
                                @click="setPeriod('HISTORY')">سابقهٔ جلسات</button>
                    </div>
                    <p class="is-size-7 has-text-grey mb-4">زمان‌ها به وقت دستگاه نمایش داده می‌شوند
                        (<bdi dir="ltr" x-text="deviceTimeZone"></bdi>).
                    </p>
                    <div class="field mb-4" x-show="items.length">
                        <label class="label" for="counseling-query">جست‌وجو در این صفحه</label>
                        <input id="counseling-query" class="input" type="search" dir="auto" x-model="query">
                    </div>
                    <p class="mb-4" role="status" x-show="loading">در حال بارگذاری جلسات…</p>
                    <button class="button is-light mb-4" type="button" x-show="failed && !loading"
                            @click="retryList()">تلاش دوباره</button>
                    <div class="notification" x-show="loaded && !loading && !failed && !visibleItems.length">
                        <p x-show="items.length">جلسه‌ای مطابق جست‌وجو در این صفحه پیدا نشد.</p>
                        <p x-show="!items.length && period === 'HISTORY'">جلسهٔ گذشته یا لغوشده‌ای وجود ندارد.</p>
                        @if(mode.equals("staff"))
                            <p x-show="!items.length && period === 'UPCOMING'">جلسهٔ پیش‌رویی وجود ندارد. برای برنامه‌ریزی جلسه، «رزرو جلسه» را انتخاب کنید.</p>
                        @elseif(mode.equals("notes"))
                            <p x-show="!items.length && period === 'UPCOMING'">جلسهٔ پیش‌رویی به شما واگذار نشده است. برای دیدن جلسات گذشته، «سابقهٔ جلسات» را انتخاب کنید.</p>
                        @else
                            <p x-show="!items.length && period === 'UPCOMING'">جلسهٔ پیش‌رویی برای شما یا فرزندتان رزرو نشده است.</p>
                        @endif
                    </div>
                    <template x-for="item in visibleItems" :key="item.id">
                        <article class="box">
                            <div class="counseling-line mb-2">
                                <h2 class="title is-6"><time :datetime="item.startsAt" x-text="timestamp(item.startsAt)"></time></h2>
                                <span class="tag is-light" x-text="item.canceledAt ? 'لغوشده' : 'رزروشده'"></span>
                            </div>
                            <p class="is-size-7 has-text-grey mb-3">
                                تا <time :datetime="item.endsAt" x-text="timestamp(item.endsAt)"></time>
                            </p>
                            <div class="counseling-line">
                                <p>دانش‌آموز <bdi x-text="item.studentName || 'دانش‌آموز'"></bdi></p>
                                <p>مشاور <bdi x-text="item.counselorName || 'مشاور مدرسه'"></bdi></p>
                            </div>
                            @if(mode.equals("staff"))
                                <div class="buttons mt-3" x-show="!item.canceledAt">
                                    <button class="button is-light" type="button" :id="'counseling-item-' + item.id"
                                            :disabled="busy" @click="startReschedule(item)">تغییر زمان</button>
                                    <button class="button is-light" type="button" :disabled="busy"
                                            @click="askCancel(item)">لغو جلسه</button>
                                </div>
                            @elseif(mode.equals("notes"))
                                <button class="button is-light mt-3" type="button" :id="'counseling-item-' + item.id"
                                        :disabled="busy" @click="openNotes(item)">مشاهدهٔ یادداشت‌ها</button>
                            @endif
                        </article>
                    </template>
                    <nav class="buttons mt-4" aria-label="صفحه‌بندی جلسات" x-show="loaded && !failed && (page > 0 || hasNext)">
                        <button class="button is-light" type="button" x-show="page > 0" :disabled="loading || busy"
                                @click="load(page - 1)">صفحهٔ قبل</button>
                        <span class="is-size-7 has-text-grey" role="status" x-text="'صفحهٔ ' + Calendar.digits(page + 1)"></span>
                        <button class="button is-light" type="button" x-show="hasNext" :disabled="loading || busy"
                                @click="load(page + 1)">صفحهٔ بعد</button>
                    </nav>
                </section>

                @if(mode.equals("staff"))
                    <dialog class="box counseling-dialog" x-ref="cancelDialog" aria-labelledby="counseling-cancel-heading"
                            @cancel.prevent="dismissCancel()" @click.self="dismissCancel()">
                        <h2 id="counseling-cancel-heading" class="title is-5">لغو جلسهٔ مشاوره</h2>
                        <template x-if="pendingCancel">
                            <p class="mb-4">
                                جلسهٔ <bdi x-text="pendingCancel.studentName || 'دانش‌آموز'"></bdi> در
                                <time :datetime="pendingCancel.startsAt" x-text="timestamp(pendingCancel.startsAt)"></time> لغو می‌شود.
                            </p>
                        </template>
                        <div class="buttons">
                            <button class="button is-light" type="button" autofocus :disabled="busy" @click="dismissCancel()">انصراف</button>
                            <button class="button is-danger" type="button" :disabled="busy" @click="cancelAppointment()">تأیید لغو جلسه</button>
                        </div>
                    </dialog>
                @elseif(mode.equals("notes"))
                    <template x-if="selected">
                        <section aria-labelledby="counseling-notes-heading">
                            <button class="button is-light mb-4" type="button" :disabled="busy" @click="closeNotes(true)">بازگشت به جلسات</button>
                            <div class="box">
                                <div class="counseling-line mb-2">
                                    <h2 id="counseling-notes-heading" class="title is-5" x-ref="noteHeading" tabindex="-1">
                                        یادداشت‌های جلسهٔ <bdi x-text="selected.studentName || 'دانش‌آموز'"></bdi>
                                    </h2>
                                    <span class="tag is-light" x-text="selected.canceledAt ? 'لغوشده' : 'رزروشده'"></span>
                                </div>
                                <time class="is-size-7 has-text-grey" :datetime="selected.startsAt" x-text="timestamp(selected.startsAt)"></time>
                            </div>
                            <p class="mb-4" role="status" x-show="notesLoading">در حال بارگذاری یادداشت‌ها…</p>
                            <button class="button is-light mb-4" type="button" x-show="notesFailed && !notesLoading"
                                    @click="retryNotes()">تلاش دوباره</button>
                            <div x-show="!notesFailed && !notesLoading">
                                <p class="notification" x-show="!notes.length">
                                    هنوز یادداشتی برای این جلسه ثبت نشده است.
                                </p>
                                <ul class="counseling-notes mb-4" role="list" aria-label="یادداشت‌ها">
                                    <template x-for="note in notes" :key="note.id">
                                        <li class="box">
                                            <time class="is-size-7 has-text-grey" :datetime="note.createdAt" x-text="timestamp(note.createdAt)"></time>
                                            <p class="counseling-note-text mt-2" dir="auto" x-text="note.body"></p>
                                        </li>
                                    </template>
                                </ul>
                                <nav class="buttons" aria-label="صفحه‌بندی یادداشت‌ها" x-show="notePage > 0 || hasMoreNotes">
                                    <button class="button is-light" type="button" x-show="hasMoreNotes" :disabled="busy"
                                            @click="loadNotes(notePage + 1)">یادداشت‌های قدیمی‌تر</button>
                                    <button class="button is-light" type="button" x-show="notePage > 0" :disabled="busy"
                                            @click="loadNotes(notePage - 1)">یادداشت‌های تازه‌تر</button>
                                </nav>
                            </div>
                            <p class="notification" x-show="selected.canceledAt">جلسه لغو شده است. یادداشت‌های قبلی در دسترس‌اند.</p>
                            <form class="box" x-show="!selected.canceledAt && !notesFailed && !notesLoading"
                                  @submit.prevent="saveNote" novalidate>
                                <div class="field">
                                    <label class="label" for="counseling-note">متن یادداشت خصوصی</label>
                                    <textarea id="counseling-note" class="textarea" dir="auto" maxlength="4000" rows="4"
                                              x-ref="noteBody" x-model="noteBody" :disabled="busy" :class="{ 'is-danger': errors.note }"
                                              :aria-invalid="Boolean(errors.note)" aria-describedby="counseling-note-error"></textarea>
                                    <p id="counseling-note-error" class="help is-danger" x-show="errors.note" x-text="errors.note"></p>
                                </div>
                                <button class="button is-primary" type="submit" :disabled="busy"
                                        :class="{ 'is-loading': busy }">ثبت یادداشت</button>
                            </form>
                        </section>
                    </template>
                @endif
            </div>
        `)
    </div>
</main>
`)
