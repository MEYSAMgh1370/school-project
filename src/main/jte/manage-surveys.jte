@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar

@template.layout.main(title = "مدیریت نظرسنجی‌ها",
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/school-api.js", "/js/surveys.js"),
    styles = java.util.List.of("/css/surveys.css"), content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="surveysPage(true)"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container survey-content">
        <div class="survey-header mb-4">
            @template.layout.page-header(title = "مدیریت نظرسنجی‌ها")
            <button class="button is-primary" type="button" id="survey-create" x-cloak
                    x-show="loaded && !blocked && !composing" @click="openDraft">ساخت نظرسنجی</button>
        </div>
        @template.layout.school-scope(noSchoolMessage = "برای مدیریت نظرسنجی‌ها، یک مدرسه انتخاب کنید.", content = @`
            <div x-cloak x-show="!blocked">
                <form class="box" x-show="composing" @submit.prevent="publish" novalidate>
                    <h2 class="title is-5">نظرسنجی تازه</h2>
                    <div class="field">
                        <label class="label" for="survey-question">پرسش</label>
                        <textarea id="survey-question" class="textarea" dir="auto" rows="2" maxlength="500"
                                  x-model="draft.question" :disabled="busy" :class="{ 'is-danger': fields.question }"
                                  :aria-invalid="Boolean(fields.question)" aria-describedby="survey-question-error"></textarea>
                        <p class="help is-danger" id="survey-question-error" x-show="fields.question" x-text="fields.question"></p>
                    </div>
                    <fieldset class="field">
                        <legend class="label">گزینه‌های پاسخ</legend>
                        <template x-for="(option, index) in draft.options" :key="index">
                            <div class="field">
                                <label class="label is-size-7" :for="'survey-option-' + index" x-text="'گزینهٔ ' + number(index + 1)"></label>
                                <div class="survey-option">
                                    <input type="text" class="input" dir="auto" maxlength="200" :id="'survey-option-' + index"
                                           x-model="draft.options[index]" :disabled="busy" :class="{ 'is-danger': fields.options }"
                                           :aria-invalid="Boolean(fields.options)" aria-describedby="survey-options-error">
                                    <button class="button is-light" type="button" x-show="draft.options.length > 2" :disabled="busy"
                                            :aria-label="'حذف گزینهٔ ' + number(index + 1)" @click="removeOption(index)">حذف گزینه</button>
                                </div>
                            </div>
                        </template>
                        <p class="help is-danger" id="survey-options-error" x-show="fields.options" x-text="fields.options"></p>
                        <button class="button is-light mt-2" type="button" x-show="draft.options.length < 12" :disabled="busy"
                                @click="addOption">افزودن گزینه</button>
                    </fieldset>
                    <fieldset class="field mt-4">
                        <legend class="label">مخاطبان</legend>
                        <div class="survey-choices">
                            <template x-for="(role, index) in roles" :key="role.code">
                                <label class="checkbox survey-choice" :for="'survey-role-' + index">
                                    <input type="checkbox" :id="'survey-role-' + index" :value="role.code" x-model="draft.roleCodes"
                                           :disabled="busy" :aria-invalid="Boolean(fields.roleCodes)" aria-describedby="survey-roles-error">
                                    <bdi x-text="role.displayName"></bdi>
                                </label>
                            </template>
                        </div>
                        <p class="help is-danger" id="survey-roles-error" x-show="fields.roleCodes" x-text="fields.roleCodes"></p>
                    </fieldset>
                    <div class="buttons">
                        <button class="button is-primary" type="submit" :disabled="busy" :class="{ 'is-loading': busy === 'publish' }">انتشار نظرسنجی</button>
                        <button class="button is-light" type="button" :disabled="busy" @click="cancelDraft">انصراف</button>
                    </div>
                </form>
                <div x-show="!composing">
                    <div class="field" x-show="loaded && items.length">
                        <label class="label" for="survey-search">جست‌وجو در نظرسنجی‌های این صفحه</label>
                        <input class="input" type="search" id="survey-search" dir="auto" x-model="query">
                    </div>
                    @template.surveys.list-status(emptyMessage = "هنوز نظرسنجی‌ای منتشر نشده است. برای شروع «ساخت نظرسنجی» را انتخاب کنید.")
                    <template x-for="item in filteredItems" :key="item.id">
                        <article class="box">
                            <div class="survey-header mb-2">
                                <h2 class="title is-6 mb-0" dir="auto" x-text="item.question"></h2>
                                <span class="tag is-light" x-text="item.closedAt ? 'بسته‌شده' : 'در حال رأی‌گیری'"></span>
                            </div>
                            <time class="is-size-7 has-text-grey" :datetime="item.publishedAt" x-text="dateLabel(item.publishedAt)"></time>
                            <div class="buttons mt-3">
                                <button class="button is-light" type="button" :id="'survey-toggle-' + item.id"
                                        :aria-expanded="selectedId === item.id" :aria-controls="'survey-detail-' + item.id"
                                        :disabled="busy" @click="selectSurvey(item)"
                                        x-text="selectedId === item.id ? 'بستن جزئیات' : 'مشاهدهٔ جزئیات'"></button>
                            </div>
                            <section :id="'survey-detail-' + item.id" x-show="selectedId === item.id">
                                <p role="status" x-show="loadingDetail">در حال بارگذاری نتایج و گزارش‌ها…</p>
                                <button class="button is-light" type="button" x-show="detailRetry && !loadingDetail"
                                        @click="loadDetail">تلاش دوباره</button>
                                <template x-if="detail && selectedId === item.id">
                                    <div>
                                        <p class="mb-3"><strong>مخاطبان</strong> <span x-text="audienceLabel(detail.roleCodes)"></span></p>
                                        <div class="survey-header mb-3">
                                            <h3 class="title is-6 mb-0">نتایج</h3>
                                            <button class="button is-light" type="button" :disabled="busy" @click="loadDetail">به‌روزرسانی نتایج و گزارش‌ها</button>
                                        </div>
                                        <p class="mb-3" x-text="number(results.totalVotes) + ' پاسخ ثبت‌شده'"></p>
                                        <template x-for="option in results.options" :key="option.id">
                                            <div class="mb-3">
                                                <div class="survey-header">
                                                    <bdi x-text="option.label"></bdi>
                                                    <bdi x-text="number(option.voteCount)"></bdi>
                                                </div>
                                                <progress class="progress is-primary" :aria-label="option.label"
                                                          :value="String(option.voteCount)" :max="Math.max(results.totalVotes, 1)"></progress>
                                            </div>
                                        </template>
                                        <div class="survey-section mt-4 pt-4">
                                            <h3 class="title is-6">گزارش‌های اعضا</h3>
                                            <p role="status" x-show="loadingReports">در حال بارگذاری گزارش‌ها…</p>
                                            <p class="has-text-grey" x-show="!reports.length && !loadingReports">گزارشی ثبت نشده است.</p>
                                            <template x-for="report in reports" :key="report.id">
                                                <div class="mb-3">
                                                    <time class="is-size-7 has-text-grey" :datetime="report.reportedAt" x-text="dateLabel(report.reportedAt)"></time>
                                                    <p class="survey-text" dir="auto" x-text="report.reason"></p>
                                                </div>
                                            </template>
                                            <div class="buttons mt-3" x-show="reportPage > 0 || hasMoreReports">
                                                <button class="button is-light" type="button" :disabled="loadingReports" x-show="reportPage > 0"
                                                        @click="loadReports(reportPage - 1)">گزارش‌های قبلی</button>
                                                <button class="button is-light" type="button" :disabled="loadingReports" x-show="hasMoreReports"
                                                        @click="loadReports(reportPage + 1)">گزارش‌های بعدی</button>
                                            </div>
                                        </div>
                                        <button class="button is-light mt-4" type="button" x-show="!detail.closedAt" :disabled="busy"
                                                :class="{ 'is-loading': busy === 'close' }" @click="askClosure">پایان رأی‌گیری</button>
                                    </div>
                                </template>
                            </section>
                        </article>
                    </template>
                    @template.surveys.pagination()
                </div>
                <dialog class="box survey-dialog" x-ref="closeSurvey" aria-labelledby="survey-close-heading"
                        @cancel.prevent="dismissClosure" @click.self="dismissClosure">
                    <h2 class="title is-5" id="survey-close-heading">پایان رأی‌گیری</h2>
                    <p class="survey-text mb-3" dir="auto" x-text="pendingClosure?.question"></p>
                    <p class="mb-4">پس از پایان رأی‌گیری، ثبت پاسخ بسته می‌شود. نتایج و گزارش‌ها در دسترس می‌مانند.</p>
                    <div class="buttons">
                        <button class="button is-light" type="button" autofocus @click="dismissClosure">انصراف</button>
                        <button class="button is-danger" type="button" @click="closeSurvey">تأیید پایان رأی‌گیری</button>
                    </div>
                </dialog>
            </div>
        `)
    </div>
</main>
`)
