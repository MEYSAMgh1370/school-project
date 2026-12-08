@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "صف تأیید",
    styles = java.util.List.of("/css/approval-queue.css"),
    scripts = java.util.List.of("/js/navbar.js", "/js/digits.js", "/js/jalali.js", "/js/calendar.js", "/js/date-input.js",
                                "/js/list-search.js", "/js/modal-focus.js", "/js/school-api.js", "/js/approval-queue.js"),
    content = @`
@template.layout.navbar(navbar = navbar)
<section id="main-content" class="section" role="main" tabindex="-1" x-data="approvalQueue()">
    <div class="container">
        @template.layout.page-header(title = "صف تأیید")

        @template.layout.school-scope(
            noSchoolMessage = "برای بررسی تکالیف، یک مدرسه را از فهرست بالای صفحه انتخاب کنید.",
            content = @`
            <div class="buttons" aria-label="بخش‌های صف تأیید" role="group" x-show="loaded || loading || retry">
                <button class="button" type="button" :class="history ? 'is-light' : 'is-link'"
                        :aria-pressed="!history" :disabled="Boolean(busy)" @click="history && switchList(false)">در انتظار بررسی</button>
                <button class="button" type="button" :class="history ? 'is-link' : 'is-light'"
                        :aria-pressed="history" :disabled="Boolean(busy)" @click="!history && switchList(true)">تاریخچهٔ تصمیم‌ها</button>
            </div>

            <p role="status" x-show="loading" x-text="history ? 'در حال بارگذاری تاریخچهٔ تصمیم‌ها…' : 'در حال بارگذاری تکالیف…'"></p>
            <button class="button is-light" type="button" x-show="retry" @click="load">تلاش دوباره</button>
            <div x-show="!selected && (loaded || (history && (loading || retry)))" x-ref="reviewList" x-cloak>
                <h2 class="is-sr-only" tabindex="-1" x-ref="listHeading"
                    x-text="history ? 'تاریخچهٔ تصمیم‌ها' : 'تکالیف در انتظار بررسی'"></h2>
                <form class="mb-4" x-show="history || items.length" @submit.prevent="history && searchHistory()">
                    <label class="label" for="approvalSearch">جست‌وجوی عنوان تکلیف، نام کلاس یا نام افراد</label>
                    <div class="field" :class="{ 'has-addons': history }">
                        <div class="control is-expanded">
                            <input id="approvalSearch" class="input" type="search" dir="auto"
                                   x-model="query" :maxlength="history ? 250 : null" @input="!history && (page = 1)">
                        </div>
                        <div class="control" x-show="history">
                            <button class="button is-light" type="submit">جست‌وجو</button>
                        </div>
                    </div>
                </form>
                @template.layout.empty-state(
                    show = "loaded && items.length === 0 && !history",
                    art = "exam",
                    message = @`هنوز تکلیفی در انتظار بررسی نیست. وقتی معلم تکلیفی برای بررسی بفرستد، اینجا نمایش داده می‌شود.`)
                @template.layout.empty-state(
                    show = "loaded && items.length === 0 && history && !historyQuery",
                    art = "exam",
                    message = @`هنوز تصمیمی ثبت نشده است. برای بررسی تکلیف به «در انتظار بررسی» بروید.`)

                <div x-show="loaded">
                    <p x-show="history ? historyQuery && !items.length : items.length && !filtered.length"
                       role="status">تکلیفی با این عبارت پیدا نشد.</p>
                    <template x-for="item in visibleItems" :key="item.id">
                        <article class="box approval-content">
                            <h3 class="title is-5 mb-2" dir="auto" x-text="item.title"></h3>
                            <p class="mb-2">
                                <bdi x-text="item.className"></bdi>
                                <span aria-hidden="true"> · </span>
                                <bdi x-text="item.authorName"></bdi>
                            </p>
                            <p class="is-size-7 mb-2">
                                <span x-text="history ? 'زمان تصمیم' : 'زمان ارسال برای بررسی'"></span>
                                <time :datetime="history ? item.decidedAt : item.submittedAt"
                                      x-text="dateLabel(history ? item.decidedAt : item.submittedAt)"></time>
                            </p>
                            <p class="is-size-7 mb-3">
                                <span>مهلت ارسال</span>
                                <time :datetime="item.dueAt" x-text="dateLabel(item.dueAt)"></time>
                            </p>
                            <span class="tag is-light mb-3" x-show="history" x-text="statusLabel(item.status)"></span>
                            <div>
                                <button class="button is-light" type="button" :data-review-id="item.id"
                                        :aria-label="(history ? 'مشاهدهٔ تصمیم برای ' : 'بررسی ') + item.title"
                                        @click="openItem(item)" x-text="history ? 'مشاهدهٔ تصمیم' : 'بررسی تکلیف'"></button>
                            </div>
                        </article>
                    </template>
                    <nav class="pagination" aria-label="صفحه‌های صف تأیید" x-show="pageCount > 1">
                        <button class="pagination-previous" type="button" @click="changePage(-1)" :disabled="page === 1">قبلی</button>
                        <button class="pagination-next" type="button" @click="changePage(1)" :disabled="page >= pageCount">بعدی</button>
                        <p class="pagination-list" role="status"
                           x-text="Calendar.digits(page) + ' از ' + Calendar.digits(pageCount)"></p>
                    </nav>
                </div>
            </div>

            <template x-if="loaded && selected">
                <article class="box approval-content">
                    <div class="mb-4">
                        <button class="button is-light" type="button" @click="closeItem" :disabled="Boolean(busy)">بازگشت به فهرست</button>
                    </div>
                    <h2 class="title is-5 mb-2" tabindex="-1" x-ref="detailHeading" dir="auto" x-text="selected.title"></h2>
                    <p class="mb-2">
                        <bdi x-text="selected.className"></bdi>
                        <span aria-hidden="true"> · </span>
                        <bdi x-text="selected.authorName"></bdi>
                    </p>
                    <p role="status" x-show="detailLoading">در حال بارگذاری جزئیات تصمیم…</p>
                    <button class="button is-light" type="button" x-show="detailRetry" @click="openItem(selected)">تلاش دوباره</button>
                    <template x-if="!detailLoading && !detailRetry">
                        <div>
                            <p class="is-size-7 mb-2">
                                <span>زمان ارسال برای بررسی</span>
                                <time :datetime="selected.submittedAt" x-text="dateLabel(selected.submittedAt)"></time>
                            </p>
                            <p class="is-size-7 mb-4">
                                <span>مهلت ارسال</span>
                                <time :datetime="selected.dueAt" x-text="dateLabel(selected.dueAt)"></time>
                            </p>
                            <h3 class="title is-6 mb-2">شرح تکلیف</h3>
                            <p class="approval-review-text mb-5" dir="auto" x-text="selected.instructions"></p>
                        </div>
                    </template>
                    <template x-if="history && !detailLoading && !detailRetry">
                        <section aria-label="تصمیم ثبت‌شده">
                            <span class="tag is-light mb-3" x-text="statusLabel(selected.status)"></span>
                            <p class="mb-2">
                                <bdi x-text="selected.reviewerName"></bdi>
                                <span aria-hidden="true"> · </span>
                                <time :datetime="selected.decidedAt" x-text="dateLabel(selected.decidedAt)"></time>
                            </p>
                            <p class="approval-review-text" dir="auto" x-show="selected.note" x-text="selected.note"></p>
                        </section>
                    </template>
                    <template x-if="!history">
                        <div>
                            <div class="field">
                                <label class="label" for="approvalNote">یادداشت برای معلم</label>
                                <div class="control">
                                    <textarea class="textarea" id="approvalNote" x-ref="decisionNote" dir="auto" rows="3"
                                              maxlength="2000" x-model="note" :disabled="Boolean(busy)"
                                              :class="{ 'is-danger': noteError }" :aria-invalid="Boolean(noteError)"
                                              aria-describedby="approvalNoteHelp approvalNoteError"></textarea>
                                </div>
                                <p class="help" id="approvalNoteHelp">برای درخواست اصلاح یا رد تکلیف، دلیل تصمیم را بنویسید.</p>
                                <p class="help is-danger" id="approvalNoteError" x-show="noteError" x-text="noteError"></p>
                            </div>
                            <div class="buttons">
                                <button class="button is-link" type="button" :class="{ 'is-loading': busy === 'APPROVED' }"
                                        :disabled="Boolean(busy)" @click="choose('APPROVED')">تأیید و انتشار</button>
                                <button class="button is-light" type="button" :disabled="Boolean(busy)"
                                        :class="{ 'is-loading': busy === 'CHANGES_REQUESTED' }"
                                        @click="choose('CHANGES_REQUESTED')">درخواست اصلاح</button>
                                <button class="button is-danger is-light" type="button" x-ref="reject" :disabled="Boolean(busy)"
                                        :class="{ 'is-loading': busy === 'REJECTED' }"
                                        @click="choose('REJECTED')">رد درخواست</button>
                            </div>
                        </div>
                    </template>
                </article>
            </template>
            `)
    </div>

    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="approvalRejectionTitle" x-cloak
         :class="{ 'is-active': confirming }" @keydown.escape.stop="cancelRejection"
         @keydown.tab="window.ModalFocus.trap($event, $el)">
        <div class="modal-background" @click="cancelRejection"></div>
        <div class="modal-card">
            <header class="modal-card-head">
                <h2 class="modal-card-title" id="approvalRejectionTitle">رد درخواست</h2>
            </header>
            <section class="modal-card-body">
                <p>این درخواست بسته می‌شود و دلیل رد برای معلم قابل مشاهده خواهد بود.</p>
            </section>
            <footer class="modal-card-foot">
                <button class="button is-danger" type="button" @click="confirmRejection">رد درخواست</button>
                <button class="button is-light" type="button" x-ref="cancelRejection" @click="cancelRejection">انصراف</button>
            </footer>
        </div>
    </div>
</section>
`)
