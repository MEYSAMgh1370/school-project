@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar
@param String mode

!{var detail = mode.equals("detail");
    var title = detail ? "جزئیات ثبت سرویس" : "سرویس مدرسه";
    var formId = detail ? "transport-correction-form" : "transport-record-form";
    var submitAction = detail ? "saveCorrection" : "saveRecord";}
@template.layout.main(title = title,
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/digits.js", "/js/date-input.js",
        "/js/school-api.js", "/js/transport-check-ins.js"),
    styles = java.util.List.of("/css/transport-check-ins.css"), content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="transportCheckIns('${mode}')"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container transport-content">
        @if(detail)
            <a class="button is-light mb-4" href="/manage-transport" :href="backHref">بازگشت به فهرست سرویس</a>
        @endif
        <header class="transport-line mb-4">
            @template.layout.page-header(title = title)
            @if(detail)
                <button id="transport-open-correction" class="button is-primary" type="button" x-ref="openForm" x-cloak
                        x-show="record && !blocked && !editing" :disabled="busy || loading"
                        @click="openCorrection">اصلاح ثبت</button>
            @else
                <button id="transport-open-record" class="button is-primary" type="button" x-ref="openForm" x-cloak
                        x-show="loaded && !blocked && !editing" :disabled="busy || loading"
                        @click="openRecord">ثبت رویداد</button>
            @endif
        </header>
        @template.layout.school-scope(noSchoolMessage = "برای مدیریت سرویس، یک مدرسه انتخاب کنید.", content = @`
        <div x-cloak x-show="!blocked">
            <p role="status" class="mb-4" x-show="loading">در حال بارگذاری سرویس مدرسه…</p>
            <button class="button is-light mb-4" type="button" x-show="failed && !loading" @click="retry">تلاش دوباره</button>
            @if(detail)
                <p class="notification" x-show="missing && !loading">این ثبت در مدرسهٔ انتخاب‌شده در دسترس نیست. از فهرست سرویس، ثبت مورد نظر را باز کنید.</p>
                <template x-if="record">
                    <section class="box" aria-labelledby="transport-current-title">
                        <div class="transport-line mb-3">
                            <h2 id="transport-current-title" class="title is-5" x-text="typeLabel(record.kind)"></h2>
                            <span class="tag is-light" x-text="record.occurredAt ? 'ثبت‌شده' : 'باطل‌شده'"></span>
                        </div>
                        <p class="has-text-weight-semibold"><bdi x-text="studentLabel(record.studentId)"></bdi></p>
                        <p>تاریخ سفر <time :datetime="record.tripDate" x-text="formatDate(record.tripDate)"></time></p>
                        <p x-show="record.occurredAt">زمان رویداد <time :datetime="record.occurredAt" x-text="record.occurredAt ? formatInstant(record.occurredAt) : ''"></time></p>
                        <p class="is-size-7 has-text-grey">منطقهٔ زمانی مدرسه <bdi dir="ltr" x-text="timeZone"></bdi></p>
                    </section>
                </template>
            @else
                <form class="box" x-show="loaded && !editing" @submit.prevent="setDate" novalidate>
                    <div class="transport-fields">
                        <div class="field mb-0">
                            <label class="label" for="transport-trip-date">تاریخ سفر</label>
                            <input id="transport-trip-date" class="input" type="text" dir="ltr" maxlength="10"
                                   x-model="dateInput" :disabled="loading || busy" :class="{ 'is-danger': errors.date }"
                                   :aria-invalid="Boolean(errors.date)" aria-describedby="transport-date-error">
                            <p id="transport-date-error" class="help is-danger" x-show="errors.date" x-text="errors.date"></p>
                        </div>
                        <button class="button is-light transport-date-submit" type="submit" :disabled="loading || busy"
                                :class="{ 'is-loading': loading }">نمایش روز</button>
                    </div>
                    <p class="is-size-7 has-text-grey mt-2">منطقهٔ زمانی مدرسه <bdi dir="ltr" x-text="timeZone"></bdi></p>
                </form>
            @endif

            <template x-if="editing">
                <form id="${formId}" class="box" @submit.prevent="${submitAction}" novalidate>
                    <h2 class="title is-5">${detail ? "اصلاح ثبت" : "ثبت رویداد"}</h2>
                    @if(detail)
                        <fieldset class="field" :disabled="busy">
                            <legend class="label">نوع اصلاح</legend>
                            <div class="transport-line transport-radio">
                                <label class="radio">
                                    <input x-ref="formStart" type="radio" value="replace" name="transport-action" x-model="form.action">
                                    اصلاح زمان
                                </label>
                                <label class="radio" x-show="record && record.occurredAt">
                                    <input type="radio" value="void" name="transport-action" x-model="form.action">
                                    ابطال ثبت
                                </label>
                            </div>
                        </fieldset>
                    @else
                        <p class="mb-4">تاریخ سفر <time :datetime="tripDate" x-text="formatDate(tripDate)"></time></p>
                        <div class="field">
                            <label class="label" for="transport-student-search">جست‌وجوی دانش‌آموز</label>
                            <input id="transport-student-search" class="input" type="search" dir="auto" x-ref="formStart"
                                   x-model="studentQuery" :disabled="busy">
                        </div>
                        <div class="field">
                            <label class="label" for="transport-student">دانش‌آموز</label>
                            <div class="select is-fullwidth" :class="{ 'is-danger': errors.studentId }">
                                <select id="transport-student" x-model="form.studentId" :disabled="busy"
                                        :aria-invalid="Boolean(errors.studentId)" aria-describedby="transport-student-error">
                                    <option value="">دانش‌آموز را انتخاب کنید</option>
                                    <template x-for="student in studentOptions" :key="student.id">
                                        <option :value="student.id" x-text="studentLabel(student.id)"></option>
                                    </template>
                                </select>
                            </div>
                            <p id="transport-student-error" class="help is-danger" x-show="errors.studentId" x-text="errors.studentId"></p>
                            <p class="help" x-show="!studentOptions.length">دانش‌آموزی مطابق جست‌وجو پیدا نشد.</p>
                        </div>
                        <div class="field">
                            <label class="label" for="transport-kind">نوع رویداد</label>
                            <div class="select is-fullwidth" :class="{ 'is-danger': errors.kind }">
                                <select id="transport-kind" x-model="form.kind" :disabled="busy"
                                        :aria-invalid="Boolean(errors.kind)" aria-describedby="transport-kind-error">
                                    <option value="BOARDING">سوار شدن</option>
                                    <option value="DROP_OFF">پیاده شدن</option>
                                </select>
                            </div>
                            <p id="transport-kind-error" class="help is-danger" x-show="errors.kind" x-text="errors.kind"></p>
                        </div>
                    @endif
                    <div x-show="form.action !== 'void'">
                        <div class="field">
                            <label class="label" for="transport-time">ساعت رویداد</label>
                            <input id="transport-time" class="input" type="text" dir="ltr" maxlength="5" x-model="form.time"
                                   @input="timeChanged()" :disabled="busy" :class="{ 'is-danger': errors.time }"
                                   :aria-invalid="Boolean(errors.time)" aria-describedby="transport-time-hint transport-time-error">
                            <p id="transport-time-hint" class="help">زمان را به وقت مدرسه با قالب <bdi dir="ltr" x-text="Calendar.digits('08:30')"></bdi> وارد کنید.</p>
                            <p id="transport-time-error" class="help is-danger" x-show="errors.time" x-text="errors.time"></p>
                        </div>
                        <div class="field" x-show="offsetOptions.length">
                            <label class="label" for="transport-offset">اختلاف ساعت با UTC</label>
                            <div class="select is-fullwidth" :class="{ 'is-danger': errors.offset }">
                                <select id="transport-offset" x-model="form.offset" :disabled="busy"
                                        :aria-invalid="Boolean(errors.offset)" aria-describedby="transport-offset-hint transport-offset-error">
                                    <option value="">اختلاف ساعت را انتخاب کنید</option>
                                    <template x-for="offset in offsetOptions" :key="offset.value">
                                        <option :value="offset.value" dir="ltr" x-text="offset.label"></option>
                                    </template>
                                </select>
                            </div>
                            <p id="transport-offset-hint" class="help">این ساعت محلی دو بار رخ می‌دهد. اختلاف مورد نظر با UTC را مشخص کنید.</p>
                            <p id="transport-offset-error" class="help is-danger" x-show="errors.offset" x-text="errors.offset"></p>
                        </div>
                    </div>

                    @if(detail)
                        <div class="field">
                            <label class="label" for="transport-reason">دلیل اصلاح</label>
                            <textarea id="transport-reason" class="textarea" rows="3" maxlength="500" dir="auto" x-model="form.reason"
                                      :disabled="busy" :class="{ 'is-danger': errors.reason }" :aria-invalid="Boolean(errors.reason)"
                                      aria-describedby="transport-reason-error"></textarea>
                            <p id="transport-reason-error" class="help is-danger" x-show="errors.reason" x-text="errors.reason"></p>
                        </div>
                        <div class="notification is-light" role="status" x-show="stale">
                            <p class="mb-2">این ثبت تغییر کرده است. نسخهٔ فعلی را بارگذاری و پیش از ذخیره بررسی کنید.</p>
                            <button class="button is-light" type="button" :disabled="busy || loading"
                                    @click="reloadCorrection">بارگذاری نسخهٔ فعلی</button>
                        </div>
                    @else
                        <p class="mb-4" x-show="duplicateHref">
                            <a :href="duplicateHref">باز کردن ثبت موجود و سابقهٔ آن</a>
                        </p>
                    @endif
                    <div class="buttons">
                        @if(detail)
                            <button class="button is-primary" type="submit" x-ref="correctionSubmit"
                                    :disabled="busy || stale" :class="{ 'is-loading': busy }"
                                    x-text="form.action === 'void' ? 'بررسی ابطال' : 'ذخیرهٔ اصلاح'"></button>
                        @else
                            <button class="button is-primary" type="submit" :disabled="busy" :class="{ 'is-loading': busy }">ثبت رویداد</button>
                        @endif
                        <button class="button is-light" type="button" :disabled="busy" @click="closeForm">انصراف</button>
                    </div>
                </form>
            </template>

            @if(detail)
                <section x-show="record" aria-labelledby="transport-audit-title">
                    <h2 id="transport-audit-title" class="title is-5">سابقهٔ اصلاحات</h2>
                    <ol class="transport-audit">
                        <template x-for="entry in audit" :key="entry.id">
                            <li class="box">
                                <div class="transport-line mb-2">
                                    <h3 class="title is-6" x-text="'نسخهٔ ' + Calendar.digits(entry.revision)"></h3>
                                    <span class="tag is-light" x-text="entry.occurredAt ? (entry.revision === 1 ? 'ثبت اولیه' : 'اصلاح‌شده') : 'باطل‌شده'"></span>
                                </div>
                                <p x-show="entry.occurredAt">زمان رویداد <time :datetime="entry.occurredAt" x-text="entry.occurredAt ? formatInstant(entry.occurredAt) : ''"></time></p>
                                <p>زمان ثبت نسخه <time :datetime="entry.recordedAt" x-text="formatInstant(entry.recordedAt)"></time></p>
                                <p>شناسهٔ ثبت‌کننده <bdi dir="ltr" x-text="Calendar.digits(entry.actorUserId)"></bdi></p>
                                <p class="transport-reason mt-2" dir="auto" x-show="entry.reason" x-text="entry.reason"></p>
                            </li>
                        </template>
                    </ol>
                </section>
                <dialog class="box transport-dialog" x-ref="voidDialog" aria-labelledby="transport-void-title"
                        aria-describedby="transport-void-body" @close="voidClosed" @click.self="closeVoid">
                    <h2 id="transport-void-title" class="title is-5">ابطال ثبت سرویس</h2>
                    <p id="transport-void-body" class="mb-4">این ثبت باطل می‌شود و دلیل آن در سابقه باقی می‌ماند. سرپرستان مجاز اعلان اصلاح‌شده را می‌بینند.</p>
                    <div class="buttons">
                        <button class="button is-light" type="button" autofocus @click="closeVoid">بازگشت به فرم</button>
                        <button class="button is-danger" type="button" :disabled="busy" @click="submitVoid">تأیید ابطال</button>
                    </div>
                </dialog>
            @else
                <section x-show="loaded && !editing && !loading && !failed" aria-labelledby="transport-list-title">
                    <h2 id="transport-list-title" class="title is-5" x-text="'رویدادهای ' + formatDate(tripDate)"></h2>
                    <p class="notification" x-show="!items.length">برای این تاریخ رویدادی ثبت نشده است. برای افزودن سوار شدن یا پیاده شدن، «ثبت رویداد» را انتخاب کنید.</p>
                    <div class="field" x-show="items.length">
                        <label class="label" for="transport-list-search">جست‌وجو در این صفحه</label>
                        <input id="transport-list-search" class="input" type="search" dir="auto" x-model="query">
                    </div>
                    <p class="notification" x-show="items.length && !visibleItems.length">در این صفحه رویدادی مطابق جست‌وجو پیدا نشد.</p>
                    <template x-for="item in visibleItems" :key="item.id">
                        <article class="box transport-row">
                            <div>
                                <div class="transport-line mb-2">
                                    <h3 class="title is-6"><bdi x-text="studentLabel(item.studentId)"></bdi></h3>
                                    <span class="tag is-light" x-text="item.occurredAt ? 'ثبت‌شده' : 'باطل‌شده'"></span>
                                </div>
                                <p x-text="typeLabel(item.kind)"></p>
                                <p x-show="item.occurredAt"><time :datetime="item.occurredAt" x-text="item.occurredAt ? formatInstant(item.occurredAt) : ''"></time></p>
                            </div>
                            <a class="button is-light" :href="detailHref(item)"
                               :aria-label="'جزئیات و سابقهٔ ' + studentLabel(item.studentId) + '، ' + typeLabel(item.kind)">جزئیات و سابقه</a>
                        </article>
                    </template>
                    <nav class="buttons" aria-label="صفحه‌بندی رویدادهای سرویس" x-show="page > 0 || hasNext">
                        <button class="button is-light" type="button" x-show="page > 0"
                                @click="loadList(page - 1)">صفحهٔ قبل</button>
                        <span class="is-size-7 has-text-grey" role="status" x-text="'صفحهٔ ' + Calendar.digits(page + 1)"></span>
                        <button class="button is-light" type="button" x-show="hasNext"
                                @click="loadList(page + 1)">صفحهٔ بعد</button>
                    </nav>
                </section>
            @endif
        </div>
        `)
    </div>
</main>
`)
