@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar

@template.layout.main(title = "نظرسنجی‌ها",
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/school-api.js", "/js/surveys.js"),
    styles = java.util.List.of("/css/surveys.css"), content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="surveysPage(false)"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container survey-content">
        @template.layout.page-header(title = "نظرسنجی‌ها")
        @template.layout.school-scope(noSchoolMessage = "برای دیدن نظرسنجی‌ها، یک مدرسه انتخاب کنید.", content = @`
            <div x-cloak x-show="!blocked">
                @template.surveys.list-status(emptyMessage = "وقتی مدرسه نظرسنجی‌ای برای نقش شما منتشر کند، اینجا نمایش داده می‌شود.")
                <template x-for="item in items" :key="item.id">
                    <article class="box">
                        <div class="survey-header mb-2">
                            <h2 class="title is-6 mb-0" dir="auto" x-text="item.question"></h2>
                            <span class="tag is-light" x-text="item.voted ? 'پاسخ ثبت شده' : item.closedAt ? 'بسته‌شده' : 'در حال رأی‌گیری'"></span>
                        </div>
                        <time class="is-size-7 has-text-grey" :datetime="item.publishedAt" x-text="dateLabel(item.publishedAt)"></time>
                        <div class="buttons mt-3">
                            <button class="button is-light" type="button" :id="'survey-toggle-' + item.id"
                                    :aria-expanded="selectedId === item.id" :aria-controls="'survey-ballot-' + item.id"
                                    :disabled="busy" @click="selectSurvey(item)"
                                    x-text="selectedId === item.id ? 'بستن نظرسنجی' : 'باز کردن نظرسنجی'"></button>
                        </div>
                        <section :id="'survey-ballot-' + item.id" x-show="selectedId === item.id">
                            <p class="mb-3" x-show="item.voted">پاسخ شما ثبت شده است.</p>
                            <p class="mb-3" x-show="item.closedAt">رأی‌گیری پایان یافته است.</p>
                            <template x-if="!item.voted && !item.closedAt && selectedId === item.id && !reporting">
                                <form class="survey-section pt-4 mb-4" @submit.prevent="vote(item)" novalidate>
                                    <fieldset class="field">
                                        <legend class="label">یک گزینه را انتخاب کنید</legend>
                                        <div class="survey-choices">
                                            <template x-for="option in item.options" :key="option.id">
                                                <label class="radio survey-choice" :for="'ballot-' + item.id + '-' + option.id">
                                                    <input type="radio" :id="'ballot-' + item.id + '-' + option.id" :name="'ballot-' + item.id"
                                                           :value="option.id" x-model.number="optionId" @change="clearOptionError" :disabled="busy"
                                                           :aria-invalid="Boolean(optionError)" :aria-describedby="'ballot-error-' + item.id">
                                                    <bdi x-text="option.label"></bdi>
                                                </label>
                                            </template>
                                        </div>
                                        <p class="help is-danger" :id="'ballot-error-' + item.id" x-show="optionError" x-text="optionError"></p>
                                    </fieldset>
                                    <p class="mb-3" x-show="optionId !== null"><strong>پاسخ انتخاب‌شده</strong> <bdi x-text="chosenLabel(item)"></bdi></p>
                                    <button class="button is-primary" type="submit" :disabled="busy"
                                            :class="{ 'is-loading': busy === 'vote' }">ثبت پاسخ</button>
                                </form>
                            </template>
                            <button class="button is-light" type="button" :id="'report-toggle-' + item.id"
                                    :aria-expanded="reporting" :aria-controls="'report-form-' + item.id"
                                    x-show="!reporting && !reportedIds.includes(item.id)" :disabled="busy" @click="openReport(item)">گزارش نظرسنجی</button>
                            <p class="is-size-7 has-text-grey" x-show="reportedIds.includes(item.id)">گزارش شما ثبت شده است.</p>
                            <template x-if="selectedId === item.id && reporting">
                                <form class="survey-section pt-4" :id="'report-form-' + item.id" @submit.prevent="report(item)" novalidate>
                                    <div class="field">
                                        <label class="label" :for="'survey-report-' + item.id">دلیل گزارش</label>
                                        <textarea class="textarea" dir="auto" rows="3" maxlength="1000" :id="'survey-report-' + item.id"
                                                  x-model="reportReason" :disabled="busy" :class="{ 'is-danger': reportError }"
                                                  :aria-invalid="Boolean(reportError)" :aria-describedby="'survey-report-error-' + item.id"></textarea>
                                        <p class="help is-danger" :id="'survey-report-error-' + item.id" x-show="reportError" x-text="reportError"></p>
                                    </div>
                                    <div class="buttons">
                                        <button class="button is-primary" type="submit" :disabled="busy"
                                                :class="{ 'is-loading': busy === 'report' }">ثبت گزارش</button>
                                        <button class="button is-light" type="button" :disabled="busy" @click="cancelReport(item)">انصراف</button>
                                    </div>
                                </form>
                            </template>
                        </section>
                    </article>
                </template>
                @template.surveys.pagination()
            </div>
        `)
    </div>
</main>
`)
