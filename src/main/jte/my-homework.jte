@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "تکالیف درسی من",
    scripts = java.util.List.of("/js/navbar.js", "/js/digits.js", "/js/list-search.js", "/js/jalali.js", "/js/calendar.js", "/js/date-input.js", "/js/school-api.js", "/js/homework.js"),
    styles = java.util.List.of("/css/homework.css"),
    content = @`
@template.layout.navbar(navbar = navbar)
<section id="main-content" class="section" role="main" tabindex="-1" x-data="myHomeworkPage()">
    <div class="container">
        @template.layout.page-header(title = "تکالیف درسی من")
        @template.layout.school-scope(
            noSchoolMessage = "برای دیدن تکالیف، مدرسه را از نوار بالا انتخاب کنید.",
            content = @`
            <p role="status" x-show="loading">در حال بارگذاری تکالیف…</p>
            <button class="button is-light" type="button" x-show="retry" @click="load">تلاش دوباره</button>
            <div x-show="loaded && !blocked">
                <div x-show="!selected">
                    @template.layout.empty-state(
                        show = "items.length === 0",
                        art = "calendar",
                        message = @`پس از انتشار تکلیف از سوی معلم، آن را اینجا می‌بینید.`)
                    <div x-show="items.length">
                        <h2 class="is-sr-only" tabindex="-1" x-ref="studentList">فهرست تکالیف</h2>
                        <div class="field">
                            <label class="label" for="myHomeworkSearch">جست‌وجوی عنوان یا کلاس</label>
                            <div class="control">
                                <input class="input" id="myHomeworkSearch" type="search" x-model="query" @input="page = 1">
                            </div>
                        </div>
                        <p role="status" x-show="!filtered.length">تکلیفی با این عبارت پیدا نشد.</p>
                        <template x-for="item in visibleItems" :key="item.assignment.id">
                            <article class="box">
                                <div class="level homework-row">
                                    <div class="level-left">
                                        <div class="level-item">
                                            <div>
                                                <h2 class="title is-5 mb-2 homework-heading" dir="auto" x-text="item.assignment.title"></h2>
                                                <p class="homework-heading" dir="auto" x-text="item.assignment.className"></p>
                                                <p class="is-size-7 mb-2">
                                                    <span>مهلت ارسال</span>
                                                    <time :datetime="item.assignment.dueAt" x-text="dateLabel(item.assignment.dueAt)"></time>
                                                </p>
                                                <span class="tag is-light" x-text="status(item)"></span>
                                            </div>
                                        </div>
                                    </div>
                                    <div class="level-right">
                                        <div class="level-item">
                                            <button class="button is-light" type="button" @click="openAssignment(item)"
                                                    :aria-label="'مشاهدهٔ ' + item.assignment.title">مشاهدهٔ تکلیف</button>
                                        </div>
                                    </div>
                                </div>
                            </article>
                        </template>
                        @template.homework.pagination()
                    </div>
                </div>

                <template x-if="selected">
                    <article class="box">
                        <div class="level homework-row">
                            <div class="level-left">
                                <div class="level-item">
                                    <div>
                                        <h2 class="title is-5 mb-2 homework-heading" tabindex="-1" x-ref="studentDetail"
                                            dir="auto" x-text="selected.assignment.title"></h2>
                                        <p class="homework-heading" dir="auto" x-text="selected.assignment.className"></p>
                                        <p class="is-size-7">
                                            <span>مهلت ارسال</span>
                                            <time :datetime="selected.assignment.dueAt" x-text="dateLabel(selected.assignment.dueAt)"></time>
                                        </p>
                                    </div>
                                </div>
                            </div>
                            <div class="level-right">
                                <div class="level-item">
                                    <button class="button is-light" type="button" @click="closeAssignment" :disabled="busy">فهرست تکالیف</button>
                                </div>
                            </div>
                        </div>
                        <p class="homework-text mb-5" dir="auto" x-text="selected.assignment.instructions"></p>

                        <form x-show="canEdit(selected)" @submit.prevent="submitAnswer" novalidate>
                            <div class="field">
                                <label class="label" for="myHomeworkAnswer">پاسخ شما</label>
                                <div class="control">
                                    <textarea class="textarea" id="myHomeworkAnswer" x-ref="answer" dir="auto" rows="5" required maxlength="10000"
                                              x-model="answer" :class="{ 'is-danger': answerError }"
                                              aria-describedby="myHomeworkAnswerError" :aria-invalid="Boolean(answerError)"></textarea>
                                </div>
                                <p class="help is-danger" id="myHomeworkAnswerError" x-show="answerError" x-text="answerError"></p>
                                <p class="help">می‌توانید پاسخ را تا پایان مهلت ارسال و پیش از دریافت بازخورد ویرایش کنید.</p>
                            </div>
                            <button class="button is-link" type="submit" :class="{ 'is-loading': busy }" :disabled="busy"
                                    x-text="selected.submission ? 'ذخیرهٔ تغییرات' : 'ارسال پاسخ'"></button>
                        </form>

                        <div x-show="!canEdit(selected)">
                            <p class="notification" x-show="!selected.submission?.returnedAt">مهلت ارسال پایان یافته است.</p>
                            <div x-show="selected.submission" class="mb-4">
                                <h3 class="title is-6">پاسخ ارسال‌شدهٔ شما</h3>
                                <p class="homework-text" dir="auto" x-text="selected.submission?.answer"></p>
                            </div>
                            <div x-show="selected.submission?.returnedAt">
                                <h3 class="title is-6">بازخورد معلم</h3>
                                <p class="homework-text" dir="auto" x-text="selected.submission?.feedback"></p>
                            </div>
                            <div class="field" x-show="answer.trim() && answer.trim() !== (selected.submission?.answer || '')">
                                <label class="label" for="unsavedHomeworkAnswer">متن ذخیره‌نشدهٔ شما</label>
                                <textarea class="textarea" id="unsavedHomeworkAnswer" dir="auto" rows="5" readonly :value="answer"></textarea>
                            </div>
                        </div>
                    </article>
                </template>
            </div>
            `)
    </div>
</section>
`)
