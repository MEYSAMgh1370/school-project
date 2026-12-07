@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "تکالیف کلاسی",
    scripts = java.util.List.of("/js/navbar.js", "/js/digits.js", "/js/list-search.js", "/js/jalali.js", "/js/calendar.js", "/js/date-input.js", "/js/school-api.js", "/js/homework.js"),
    styles = java.util.List.of("/css/homework.css"),
    content = @`
@template.layout.navbar(navbar = navbar)
<section id="main-content" class="section" role="main" tabindex="-1" x-data="homeworkPage()">
    <div class="container">
        <div class="level homework-row">
            <div class="level-left">
                <div class="level-item">
                    @template.layout.page-header(title = "تکالیف کلاسی")
                </div>
            </div>
            <div class="level-right" x-cloak x-show="loaded && !blocked && classes.length && !creating && !selected">
                <div class="level-item">
                    <button class="button is-link" type="button" x-ref="newDraft" @click="startDraft">ایجاد تکلیف</button>
                </div>
            </div>
        </div>

        @template.layout.school-scope(
            noSchoolMessage = "برای دیدن تکالیف، مدرسه را از نوار بالا انتخاب کنید.",
            content = @`
            <p role="status" x-show="loading">در حال بارگذاری تکالیف…</p>
            <button class="button is-light" type="button" x-show="retry" @click="load">تلاش دوباره</button>
            <div x-show="loaded && !blocked">
                <div x-show="!creating && !selected">
                    @template.layout.empty-state(
                        show = "classes.length === 0",
                        art = "people",
                        message = @`برای ایجاد تکلیف، از مدیر مدرسه بخواهید شما را به یک کلاس یا برنامهٔ کلاسی اضافه کند.`)
                    @template.layout.empty-state(
                        show = "classes.length > 0 && items.length === 0",
                        art = "calendar",
                        message = @`هنوز تکلیفی ندارید. برای شروع «ایجاد تکلیف» را بزنید.`)
                    <div x-show="items.length">
                        <h2 class="is-sr-only" tabindex="-1" x-ref="teacherList">فهرست تکالیف</h2>
                        <div class="field">
                            <label class="label" for="homeworkSearch">جست‌وجوی عنوان یا کلاس</label>
                            <div class="control">
                                <input class="input" id="homeworkSearch" type="search" x-model="query" @input="page = 1">
                            </div>
                        </div>
                        <p x-show="!filtered.length" role="status">تکلیفی با این عبارت پیدا نشد.</p>
                        <template x-for="assignment in visibleItems" :key="assignment.id">
                            <article class="box">
                                <div class="level homework-row">
                                    <div class="level-left">
                                        <div class="level-item">
                                            <div>
                                                <h2 class="title is-5 mb-2 homework-heading" dir="auto" x-text="assignment.title"></h2>
                                                <p class="homework-heading" dir="auto" x-text="assignment.className"></p>
                                                <p class="is-size-7 mb-2">
                                                    <span>مهلت ارسال</span>
                                                    <time :datetime="assignment.dueAt" x-text="dateLabel(assignment.dueAt)"></time>
                                                </p>
                                                <span class="tag is-light" x-text="assignmentStatus(assignment)"></span>
                                            </div>
                                        </div>
                                    </div>
                                    <div class="level-right">
                                        <div class="level-item">
                                            <button class="button is-light" type="button" @click="openAssignment(assignment)"
                                                    :aria-label="'مشاهدهٔ ' + assignment.title">مشاهدهٔ تکلیف</button>
                                        </div>
                                    </div>
                                </div>
                            </article>
                        </template>
                        @template.homework.pagination()
                    </div>
                </div>

                <template x-if="selected">
                    <div>
                        <article class="box">
                            <div class="level homework-row">
                                <div class="level-left">
                                    <div class="level-item">
                                        <div>
                                            <h2 class="title is-5 mb-2 homework-heading" tabindex="-1" x-ref="teacherDetail"
                                                dir="auto" x-text="selected.title"></h2>
                                            <p class="homework-heading" dir="auto" x-text="selected.className"></p>
                                            <p class="is-size-7">
                                                <span>مهلت ارسال</span>
                                                <time :datetime="selected.dueAt" x-text="dateLabel(selected.dueAt)"></time>
                                            </p>
                                        </div>
                                    </div>
                                </div>
                                <div class="level-right">
                                    <div class="level-item">
                                        <button class="button is-light" type="button" x-show="!revisionFrom" @click="closeAssignment" :disabled="busy">فهرست تکالیف</button>
                                    </div>
                                </div>
                            </div>
                            <p class="homework-text mb-4" x-show="!revisionFrom" dir="auto" x-text="selected.instructions"></p>
                            <p class="mb-3"><span class="tag is-light" x-text="assignmentStatus(selected)"></span></p>
                            <div x-show="!selected.publishedAt && !selected.reviewStatus">
                                <p class="mb-3" x-text="approvalRequired
                                    ? 'دانش‌آموزان پس از تأیید تکلیف می‌توانند آن را ببینند.'
                                    : 'دانش‌آموزان پس از انتشار می‌توانند تکلیف را ببینند.'"></p>
                                <button class="button is-link" type="button" x-show="approvalRequired" @click="sendForApproval()"
                                        :class="{ 'is-loading': busy }" :disabled="busy">ارسال برای بررسی</button>
                                <button class="button is-link" type="button" x-show="!approvalRequired" @click="publish"
                                        :class="{ 'is-loading': busy }" :disabled="busy">انتشار تکلیف</button>
                            </div>
                            <button class="button is-link" type="button" x-show="selected.reviewStatus === 'CHANGES_REQUESTED' && !revisionFrom"
                                    @click="startRevision" :disabled="busy || loadingApproval">اصلاح تکلیف</button>
                            <button class="button is-light" type="button" x-show="selected.reviewStatus === 'PENDING' && !loadingApproval && !approvalFailed"
                                    @click="loadApprovalHistory(true)" :disabled="busy">بررسی دوبارهٔ وضعیت</button>
                        </article>

                        <section class="box" x-show="selected.reviewId && !review" aria-labelledby="homeworkApprovalHistory">
                            <h2 id="homeworkApprovalHistory" class="title is-5">تاریخچهٔ بررسی</h2>
                            <p role="status" x-show="loadingApproval">در حال بارگذاری تاریخچه…</p>
                            <button class="button is-light" type="button" x-show="approvalFailed" @click="loadApprovalHistory(true)">تلاش دوباره</button>
                            <p x-show="!loadingApproval && !approvalFailed && !approvalHistory.length">هنوز تصمیمی برای این تکلیف ثبت نشده است.</p>
                            <ol>
                                <template x-for="round in approvalHistory" :key="round.id">
                                    <li class="mb-3">
                                        <p class="has-text-weight-semibold" x-text="approvalLabel(round.status)"></p>
                                        <p class="is-size-7">
                                            <bdi x-text="round.reviewerName"></bdi>
                                            <time :datetime="round.decidedAt" x-text="dateLabel(round.decidedAt)"></time>
                                        </p>
                                        <p class="homework-text mt-2" x-show="round.note" dir="auto" x-text="round.note"></p>
                                    </li>
                                </template>
                            </ol>
                        </section>

                        <section x-show="selected.publishedAt && !review" aria-labelledby="homeworkSubmissions">
                            <h2 id="homeworkSubmissions" class="title is-5" tabindex="-1" x-ref="submissionsHeading">پاسخ دانش‌آموزان</h2>
                            <p role="status" x-show="loadingSubmissions">در حال بارگذاری پاسخ‌ها…</p>
                            <button class="button is-light" type="button" x-show="submissionsFailed" @click="loadSubmissions">تلاش دوباره</button>
                            <p class="notification" x-show="!loadingSubmissions && !submissionsFailed && !submissions.length">هنوز دانش‌آموزی پاسخ نداده است.</p>
                            <template x-for="submission in submissions" :key="submission.id">
                                <article class="box">
                                    <div class="level homework-row">
                                        <div class="level-left">
                                            <div class="level-item">
                                                <div>
                                                    <h3 class="title is-6 mb-2 homework-heading" dir="auto" x-text="submission.studentName"></h3>
                                                    <time class="is-size-7" :datetime="submission.submittedAt" x-text="dateLabel(submission.submittedAt)"></time>
                                                    <span class="tag is-light" x-text="submission.returnedAt ? 'بازخورد ارسال شد' : 'در انتظار بازخورد'"></span>
                                                </div>
                                            </div>
                                        </div>
                                        <div class="level-right">
                                            <div class="level-item">
                                                <button class="button is-light" type="button" @click="openReview(submission)"
                                                        :aria-label="'پاسخ ' + submission.studentName">مشاهدهٔ پاسخ</button>
                                            </div>
                                        </div>
                                    </div>
                                </article>
                            </template>
                        </section>

                        <template x-if="review">
                            <article class="box">
                                <h2 class="title is-5 homework-heading" tabindex="-1" x-ref="reviewHeading" dir="auto" x-text="review.studentName"></h2>
                                <p class="homework-text mb-5" dir="auto" x-text="review.answer"></p>
                                <div x-show="review.returnedAt">
                                    <h3 class="title is-6">بازخورد ارسال‌شده</h3>
                                    <p class="homework-text mb-4" dir="auto" x-text="review.feedback"></p>
                                </div>
                                <form x-show="!review.returnedAt" @submit.prevent="returnFeedback" novalidate>
                                    <div class="field">
                                        <label class="label" for="homeworkFeedback">بازخورد</label>
                                        <div class="control">
                                            <textarea class="textarea" id="homeworkFeedback" x-ref="feedback" dir="auto" rows="4" required maxlength="10000"
                                                      x-model="feedback" :class="{ 'is-danger': feedbackError }"
                                                      aria-describedby="homeworkFeedbackError" :aria-invalid="Boolean(feedbackError)"></textarea>
                                        </div>
                                        <p class="help is-danger" id="homeworkFeedbackError" x-show="feedbackError" x-text="feedbackError"></p>
                                        <p class="help">دانش‌آموز پس از ارسال می‌تواند بازخورد را ببیند.</p>
                                    </div>
                                    <button class="button is-link mb-3" type="submit" :class="{ 'is-loading': busy }" :disabled="busy">ارسال بازخورد</button>
                                </form>
                                <button class="button is-light" type="button" @click="closeReview" :disabled="busy">فهرست پاسخ‌ها</button>
                            </article>
                        </template>
                    </div>
                </template>
                <form class="box" x-show="creating || revisionFrom" @submit.prevent="create" novalidate>
                    <h2 class="title is-5" x-text="revisionFrom ? 'اصلاح تکلیف' : 'پیش‌نویس تکلیف'"></h2>
                    <div class="field" x-show="!revisionFrom">
                        <label class="label" for="homeworkClass">کلاس</label>
                        <div class="control">
                            <div class="select is-fullwidth" :class="{ 'is-danger': draftErrors.classId }">
                                <select id="homeworkClass" x-ref="draftClass" x-model="draft.classId" required
                                        aria-describedby="homeworkClassError" :aria-invalid="Boolean(draftErrors.classId)">
                                    <option value="">کلاس را انتخاب کنید</option>
                                    <template x-for="schoolClass in classes" :key="schoolClass.id">
                                        <option :value="String(schoolClass.id)" x-text="schoolClass.name"></option>
                                    </template>
                                </select>
                            </div>
                        </div>
                        <p id="homeworkClassError" class="help is-danger" x-show="draftErrors.classId" x-text="draftErrors.classId"></p>
                    </div>
                    <div class="field">
                        <label class="label" for="homeworkTitle">عنوان</label>
                        <div class="control">
                            <input class="input" id="homeworkTitle" x-ref="draftTitle" dir="auto" type="text" x-model="draft.title"
                                   maxlength="160" required aria-describedby="homeworkTitleError"
                                   :class="{ 'is-danger': draftErrors.title }" :aria-invalid="Boolean(draftErrors.title)">
                        </div>
                        <p id="homeworkTitleError" class="help is-danger" x-show="draftErrors.title" x-text="draftErrors.title"></p>
                    </div>
                    <div class="field">
                        <label class="label" for="homeworkInstructions">شرح تکلیف</label>
                        <div class="control">
                            <textarea class="textarea" id="homeworkInstructions" x-ref="draftInstructions" dir="auto" rows="5"
                                      x-model="draft.instructions" maxlength="10000" required aria-describedby="homeworkInstructionsError"
                                      :class="{ 'is-danger': draftErrors.instructions }" :aria-invalid="Boolean(draftErrors.instructions)"></textarea>
                        </div>
                        <p id="homeworkInstructionsError" class="help is-danger" x-show="draftErrors.instructions" x-text="draftErrors.instructions"></p>
                    </div>
                    <fieldset class="mb-4">
                        <legend class="label">مهلت ارسال</legend>
                        <div class="columns mb-0">
                            <div class="column">
                                <div class="field">
                                    <label class="label" for="homeworkDate">تاریخ</label>
                                    <div class="control">
                                        <input class="input" id="homeworkDate" x-ref="draftDate" type="text" dir="ltr" inputmode="numeric"
                                               x-model="draft.date" :placeholder="dateExample()" required
                                               aria-describedby="homeworkDateError" :class="{ 'is-danger': draftErrors.date }"
                                               :aria-invalid="Boolean(draftErrors.date)">
                                    </div>
                                    <p id="homeworkDateError" class="help is-danger" x-show="draftErrors.date" x-text="draftErrors.date"></p>
                                </div>
                            </div>
                            <div class="column">
                                <div class="field">
                                    <label class="label" for="homeworkTime">ساعت</label>
                                    <div class="control">
                                        <input class="input" id="homeworkTime" x-ref="draftTime" type="text" dir="ltr" inputmode="text"
                                               x-model="draft.time" :placeholder="Calendar.digits('14:30')" maxlength="5" required
                                               aria-describedby="homeworkTimeError homeworkZone" :class="{ 'is-danger': draftErrors.time }"
                                               :aria-invalid="Boolean(draftErrors.time)">
                                    </div>
                                    <p id="homeworkTimeError" class="help is-danger" x-show="draftErrors.time" x-text="draftErrors.time"></p>
                                </div>
                            </div>
                        </div>
                        <p class="help" id="homeworkZone">منطقهٔ زمانی دستگاه شما: <bdi x-text="zoneLabel()"></bdi></p>
                    </fieldset>
                    <div class="buttons">
                        <button class="button is-link" type="submit" x-show="!revisionFrom || revisionFrom === selected.reviewId"
                                :class="{ 'is-loading': busy }" :disabled="busy" x-text="revisionFrom ? 'ارسال نسخهٔ اصلاح‌شده' : 'ایجاد پیش‌نویس'"></button>
                        <button class="button is-light" type="button" @click="revisionFrom ? leaveRevision() : leaveDraft()" :disabled="busy">بازگشت</button>
                    </div>
                </form>
            </div>
            `)
    </div>
</section>
`)
