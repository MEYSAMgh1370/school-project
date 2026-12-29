@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar

@template.layout.main(title = "سوابق انضباطی",
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/date-input.js", "/js/school-api.js", "/js/disciplinary-records.js"),
    styles = java.util.List.of("/css/disciplinary-records.css"),
    content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="disciplinaryRecords(true)"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container discipline-content">
        <header class="discipline-header mb-5">
            @template.layout.page-header(title = "سوابق انضباطی")
            <button class="button is-primary" type="button" x-show="loaded && !blocked && !editor && !selected" x-cloak
                    @click="startDraft" x-ref="newDraft">ایجاد پیش‌نویس</button>
        </header>
        @template.layout.school-scope(noSchoolMessage = "برای مدیریت سوابق انضباطی، یک مدرسه انتخاب کنید.", content = @`
            @template.disciplinary-records.list(staff = true)
            <div x-show="!blocked && (selected || editor)" x-cloak>
                <button type="button" class="button is-light mb-4" :disabled="busy"
                        @click="closeRecord(); $nextTick(() => $refs.newDraft?.focus())">بازگشت به فهرست</button>
                <template x-if="selected">
                    <article class="box">
                        <div class="discipline-header mb-3">
                            <h2 class="title is-5 mb-0" tabindex="-1" x-ref="recordHeading" dir="auto" x-text="selected.title"></h2>
                            <span class="tag is-light" x-text="selected.finalizedAt ? 'نهایی‌شده' : 'پیش‌نویس'"></span>
                        </div>
                        <p class="is-size-7 mb-2">
                            <bdi x-text="studentName(selected.studentId)"></bdi>
                            <span aria-hidden="true"> · </span>
                            <time :datetime="selected.incidentDate" x-text="dateLabel(selected.incidentDate)"></time>
                            <span aria-hidden="true"> · </span>
                            <span x-text="'نسخهٔ ' + Calendar.digits(selected.revision)"></span>
                        </p>
                        <p class="discipline-text mb-4" dir="auto" x-text="selected.details"></p>
                        <div x-show="stale" class="notification">
                            <p x-show="!currentRevision">برای ادامه، نسخهٔ کنونی این سابقه را باز کنید.</p>
                            <p x-show="currentRevision">نسخهٔ کنونی در بالای همین بخش آمده است. آن را با تغییرات خود مقایسه کنید.</p>
                            <button type="button" class="button is-light mt-3" x-show="!currentRevision" :disabled="busy"
                                    :class="{ 'is-loading': busy }" @click="reviewCurrent">باز کردن نسخهٔ کنونی</button>
                            <button type="button" class="button is-light mt-3" x-show="currentRevision"
                                    @click="stale = false; currentRevision = false">ادامه با این نسخه</button>
                        </div>
                        <div class="buttons" x-show="!editor && !confirming && !stale">
                            <button type="button" class="button is-light" x-show="!selected.finalizedAt"
                                    x-ref="finalizationTrigger" @click="openConfirmation">ثبت نهایی</button>
                            <button type="button" class="button is-light" @click="startCorrection">اصلاح سابقه</button>
                            <button type="button" class="button is-light" :aria-expanded="historyOpen"
                                    aria-controls="discipline-history" @click="if (historyOpen) hideHistory(); else loadHistory()">
                                <span x-text="historyOpen ? 'بستن تاریخچه' : 'مشاهدهٔ تاریخچه'"></span>
                            </button>
                        </div>
                        <section class="notification" x-show="confirming" @keydown.escape.stop="cancelConfirmation">
                            <h3 class="title is-6">ثبت نهایی سابقه</h3>
                            <p class="mb-3">با ثبت نهایی، دانش‌آموز و سرپرست‌های مرتبط می‌توانند این سابقه را ببینند.</p>
                            <div class="buttons">
                                <button type="button" class="button is-primary" :disabled="busy" :class="{ 'is-loading': busy }"
                                        @click="finalize">تأیید ثبت نهایی</button>
                                <button type="button" class="button is-light" :disabled="busy" x-ref="cancelFinalization"
                                        @click="cancelConfirmation">انصراف</button>
                            </div>
                        </section>
                        <section class="mt-5" id="discipline-history" x-show="historyOpen" aria-label="تاریخچهٔ سابقه">
                            <h3 class="title is-6">تاریخچهٔ سابقه</h3>
                            <p role="status" x-show="historyLoading">در حال بارگذاری تاریخچه…</p>
                            <button class="button is-light" type="button" x-show="historyRetry && !historyLoading"
                                    @click="loadHistory(history.length > 0)">تلاش دوباره</button>
                            <ul class="discipline-history" role="list">
                                <template x-for="revision in history" :key="revision.revision">
                                    <li class="discipline-revision">
                                        <strong x-text="actionLabel(revision.action) + ' · نسخهٔ ' + Calendar.digits(revision.revision)"></strong>
                                        <p class="is-size-7">
                                            <bdi x-show="revision.actorName" x-text="revision.actorName"></bdi>
                                            <span x-show="revision.actorName" aria-hidden="true"> · </span>
                                            <time :datetime="revision.recordedAt" x-text="timestamp(revision.recordedAt)"></time>
                                        </p>
                                        <p class="mt-2"><strong dir="auto" x-text="revision.title"></strong></p>
                                        <p class="discipline-text" dir="auto" x-text="revision.details"></p>
                                        <p class="is-size-7"><span>تاریخ رویداد</span> <time :datetime="revision.incidentDate" x-text="dateLabel(revision.incidentDate)"></time></p>
                                        <p class="mt-2" x-show="revision.reason">
                                            <strong>دلیل اصلاح</strong> <bdi class="discipline-text" x-text="revision.reason"></bdi>
                                        </p>
                                    </li>
                                </template>
                            </ul>
                            <button class="button is-light mt-3" type="button" x-show="historyMore && !historyRetry" :disabled="historyLoading"
                                    @click="loadHistory(true)">نسخه‌های قدیمی‌تر</button>
                        </section>
                    </article>
                </template>
                <template x-if="editor">
                    @template.disciplinary-records.editor()
                </template>
            </div>
        `)
    </div>
</main>
`)
