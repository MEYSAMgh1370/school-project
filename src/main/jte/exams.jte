@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "آزمون‌ها", scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/member-names.js", "/js/course-picker.js", "/js/exams.js"), content = @`
@template.layout.navbar(navbar = navbar)

<section class="section" id="main-content" role="main" tabindex="-1" x-data="examsPage()">
    <div class="container">
        @template.layout.page-header(
            title = "آزمون‌ها")

        @template.layout.school-scope(
            noSchoolMessage = "برای مدیریت آزمون‌ها، یک مدرسه را از فهرست بالای صفحه انتخاب کنید.",
            content = @`

                @template.layout.course-picker()

                <template x-if="!blocked">
                    <div>
                        <div class="box">
                            <h2 class="title is-6">آزمون‌های تألیفی</h2>

                            @template.layout.empty-state(
                                show = "!loading && exams.length === 0",
                                art = "exam",
                                tone = "is-light",
                                message = @`هنوز آزمون تألیفی ثبت نشده است. از فرم «ساخت آزمون تألیفی جدید» شروع کنید.`)

                            <%-- فهرست ردیفی (DESIGN.md §5a): هر آزمون یک ردیف با عنوان، بازه‌ی زمانی و مدت، و دکمه‌ی
                                 مدیریت که پنل زیرِ همین فهرست را باز می‌کند. --%>
                            <div class="app-list" role="list" x-show="exams.length > 0">
                                <template x-for="exam in exams" :key="exam.id">
                                    <div class="app-exam-row" role="listitem">
                                        <span class="app-avatar" aria-hidden="true" x-text="exam.title.charAt(0)"></span>
                                        <div class="app-exam-row__main">
                                            <span class="app-exam-row__name" x-text="exam.title"></span>
                                            <span class="is-size-7 has-text-grey"
                                                  x-text="Calendar.formatDateTimeRange(exam.start, exam.end)"></span>
                                            <span class="is-size-7 has-text-grey"
                                                  x-text="'مدت ' + Calendar.digits(exam.durationMinutes) + ' دقیقه'"></span>
                                        </div>
                                        <button type="button" class="button is-light"
                                                :class="{ 'is-link': expandedExamId === exam.id }"
                                                :aria-expanded="expandedExamId === exam.id ? 'true' : 'false'"
                                                @click="toggleExam(exam.id)">
                                            مدیریت
                                        </button>
                                    </div>
                                </template>
                            </div>

                            <template x-for="exam in expandedExams()" :key="'panel-' + exam.id">
                                <div class="box">
                                    <h3 class="title is-6" x-text="'مدیریت آزمون: ' + exam.title"></h3>

                                        <div class="tabs">
                                        <ul>
                                            <li :class="{ 'is-active': examTab === 'sections' }">
                                                <a href="#" @click.prevent="examTab = 'sections'">بخش‌ها</a>
                                            </li>
                                            <li :class="{ 'is-active': examTab === 'assign' }">
                                                <a href="#" @click.prevent="examTab = 'assign'">شرکت‌کنندگان</a>
                                            </li>
                                            <li :class="{ 'is-active': examTab === 'results' }">
                                                <a href="#" @click.prevent="examTab = 'results'">نتایج</a>
                                            </li>
                                        </ul>
                                    </div>

                                    <div x-show="examTab === 'sections'">
                                        <div class="table-container" x-show="sections.length > 0">
                                        <table class="table is-fullwidth is-narrow">
                                            <thead>
                                            <tr><th scope="col">سرفصل</th><th scope="col">نام بخش</th><th scope="col">تعداد سؤال</th></tr>
                                            </thead>
                                            <tbody>
                                            <template x-for="section in sections" :key="section.id">
                                                <tr>
                                                    <td x-text="topicName(section.topicId)"></td>
                                                    <td x-text="section.name || '—'"></td>
                                                    <td dir="ltr" x-text="Calendar.digits(section.questionCount)"></td>
                                                </tr>
                                            </template>
                                            </tbody>
                                        </table>
                                        </div>
                                        <p class="has-text-grey mb-3" x-show="sections.length === 0">
                                            هنوز بخشی برای این آزمون ساخته نشده است.
                                        </p>

                                        <h4 class="title is-6">افزودن بخش با انتخاب دستی سؤال</h4>
                                        <form @submit.prevent="createManualSection(exam.id)">
                                            <div class="field is-grouped is-grouped-multiline">
                                                <div class="control is-expanded">
                                                    <div class="select is-fullwidth">
                                                        <select x-model="manualSectionForm.topicId" @change="onManualTopicChange"
                                                                aria-label="سرفصل بخش دستی" required>
                                                            <option value="">— سرفصل —</option>
                                                            <template x-for="node in flatTopics" :key="'ms-' + node.id">
                                                                <option :value="node.id" x-text="'—'.repeat(node.depth) + ' ' + node.name"></option>
                                                            </template>
                                                        </select>
                                                    </div>
                                                </div>
                                                <div class="control is-expanded">
                                                    <input class="input" type="text" placeholder="نام بخش (اختیاری)"
                                                           aria-label="نام بخش دستی"
                                                           x-model="manualSectionForm.name">
                                                </div>
                                            </div>
                                            <div class="box app-scrollbox-12"
                                                 x-show="manualSectionForm.topicId">
                                                <p class="has-text-grey" x-show="questionsForTopic.length === 0">
                                                    این سرفصل سؤالی ندارد.
                                                </p>
                                                <template x-for="question in questionsForTopic" :key="question.id">
                                                    <label class="checkbox is-block mb-2">
                                                        <input type="checkbox"
                                                               :checked="manualSectionForm.questionIds.includes(question.id)"
                                                               @change="toggleQuestionSelection(question.id)">
                                                        <span x-text="' ' + question.text"></span>
                                                    </label>
                                                </template>
                                            </div>
                                            <div class="field">
                                                <button class="button is-link" type="submit"
                                                        :disabled="submittingManualSection"
                                                        :class="{ 'is-loading': submittingManualSection }">
                                                    افزودن بخش
                                                </button>
                                            </div>
                                        </form>

                                        <hr>

                                        <h4 class="title is-6">افزودن بخش با انتخاب خودکار سؤال</h4>
                                        <form @submit.prevent="createAutoSection(exam.id)">
                                            <div class="field is-grouped is-grouped-multiline">
                                                <div class="control is-expanded">
                                                    <div class="select is-fullwidth">
                                                        <select x-model="autoSectionForm.topicId" aria-label="سرفصل بخش خودکار" required>
                                                            <option value="">— سرفصل (شامل زیرسرفصل‌ها) —</option>
                                                            <template x-for="node in flatTopics" :key="'as-' + node.id">
                                                                <option :value="node.id" x-text="'—'.repeat(node.depth) + ' ' + node.name"></option>
                                                            </template>
                                                        </select>
                                                    </div>
                                                </div>
                                                <div class="control">
                                                        <input class="input app-input-w-12" type="text" placeholder="نام بخش (اختیاری)"
                                                               aria-label="نام بخش خودکار"
                                                               x-model="autoSectionForm.name">
                                                </div>
                                                <div class="control">
                                                        <input class="input app-input-w-8" dir="ltr" type="number" min="1" placeholder="تعداد سؤال"
                                                               aria-label="تعداد سؤال بخش خودکار"
                                                               x-model="autoSectionForm.count">
                                                </div>
                                                <div class="control app-control-align-center">
                                                    <label class="checkbox">
                                                        <input type="checkbox" x-model="autoSectionForm.lazy">
                                                        اگر تعداد سؤال کافی نیست، همهٔ سؤال‌های موجود انتخاب شوند
                                                    </label>
                                                </div>
                                                <div class="control">
                                                    <button class="button is-link" type="submit"
                                                            :class="{ 'is-loading': submittingAutoSection }">
                                                        افزودن بخش
                                                    </button>
                                                </div>
                                            </div>
                                        </form>
                                    </div>

                                    <div x-show="examTab === 'assign'">
                                        <div class="table-container" x-show="assignedStudentIds.length > 0">
                                        <table class="table is-fullwidth is-narrow">
                                            <tbody>
                                            <template x-for="studentId in assignedStudentIds" :key="studentId">
                                                <tr><td x-text="studentLabel(studentId)"></td></tr>
                                            </template>
                                            </tbody>
                                        </table>
                                        </div>
                                        <p class="has-text-grey mb-3" x-show="assignedStudentIds.length === 0">
                                            هنوز دانش‌آموزی به این آزمون اضافه نشده است.
                                        </p>
                                        <div class="field has-addons">
                                            <div class="control is-expanded">
                                                <div class="select is-fullwidth">
                                                    <select x-model="assignStudentIdInput" aria-label="دانش‌آموز برای افزودن به آزمون">
                                                        <option value="">دانش‌آموز را انتخاب کنید</option>
                                                        <template x-for="student in students" :key="'as-opt-' + student.studentId">
                                                            <option :value="student.studentId" x-text="studentLabel(student.studentId)"></option>
                                                        </template>
                                                    </select>
                                                </div>
                                            </div>
                                            <div class="control">
                                                <button class="button is-link" type="button"
                                                        :disabled="submittingAssignment"
                                                        :class="{ 'is-loading': submittingAssignment }"
                                                        @click="assignStudent(exam.id)">
                                                    افزودن دانش‌آموز
                                                </button>
                                            </div>
                                        </div>
                                    </div>

                                    <div x-show="examTab === 'results'">
                                        <div class="table-container" x-show="attemptedStudents.length > 0">
                                        <table class="table is-fullwidth is-narrow">
                                            <thead><tr><th scope="col">دانش‌آموز</th><th scope="col">زمان شروع</th><th scope="col"><span class="is-sr-only">عملیات</span></th></tr></thead>
                                            <tbody>
                                            <template x-for="attempt in attemptedStudents" :key="attempt.studentId">
                                                <tr>
                                                    <td x-text="studentLabel(attempt.studentId)"></td>
                                                    <td dir="ltr" x-text="Calendar.formatDate(attempt.startedAt) + ' ' + new Date(attempt.startedAt).toLocaleTimeString('fa-IR', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })"></td>
                                                    <td>
                                                        <button type="button" class="button is-small"
                                                                :class="{ 'is-link': expandedResultStudentId === attempt.studentId }"
                                                                @click="toggleResult(exam.id, attempt.studentId)">
                                                            مشاهدهٔ نتیجه
                                                        </button>
                                                    </td>
                                                </tr>
                                            </template>
                                            </tbody>
                                        </table>
                                        </div>
                                        <p class="has-text-grey" x-show="attemptedStudents.length === 0">
                                            هنوز هیچ دانش‌آموزی این آزمون را شروع نکرده است.
                                        </p>

                                        <template x-if="studentResult">
                                            <div class="box">
                                                <p class="mb-3">
                                                    نمرهٔ کل:
                                                    <strong dir="ltr" x-text="Calendar.digits(studentResult.overallScore)"></strong>
                                                </p>
                                                <div class="table-container">
                                                <table class="table is-fullwidth is-narrow">
                                                    <thead>
                                                    <tr>
                                                        <th scope="col">بخش</th><th scope="col">درست</th><th scope="col">غلط</th><th scope="col">بی‌پاسخ</th><th scope="col">نمره</th>
                                                    </tr>
                                                    </thead>
                                                    <tbody>
                                                    <template x-for="section in studentResult.sections" :key="section.sectionId">
                                                        <tr>
                                                            <td x-text="section.name || topicName(section.topicId)"></td>
                                                            <td dir="ltr" x-text="Calendar.digits(section.correctCount)"></td>
                                                            <td dir="ltr" x-text="Calendar.digits(section.incorrectCount)"></td>
                                                            <td dir="ltr" x-text="Calendar.digits(section.unansweredCount)"></td>
                                                            <td dir="ltr" x-text="Calendar.digits(section.score)"></td>
                                                        </tr>
                                                    </template>
                                                    </tbody>
                                                </table>
                                                </div>
                                            </div>
                                        </template>
                                    </div>
                                </div>
                            </template>

                            <hr>
                            <h3 class="title is-6">ساخت آزمون تألیفی جدید</h3>
                            <form @submit.prevent="createExam">
                                <div class="field is-grouped is-grouped-multiline">
                                    <div class="control is-expanded">
                                        <label class="label" for="examTitle">عنوان</label>
                                        <input class="input" id="examTitle" type="text" x-model="examForm.title" required>
                                    </div>
                                    <div class="control">
                                        <label class="label" for="examStart">شروع</label>
                                        <input class="input" dir="ltr" id="examStart" type="datetime-local" x-model="examForm.start" required>
                                    </div>
                                    <div class="control">
                                        <label class="label" for="examEnd">پایان</label>
                                        <input class="input" dir="ltr" id="examEnd" type="datetime-local" x-model="examForm.end" required>
                                    </div>
                                    <div class="control">
                                        <label class="label" for="examDuration">مدت (دقیقه)</label>
                                            <input class="input app-input-w-8" dir="ltr" id="examDuration" type="number" min="1"
                                                   x-model="examForm.durationMinutes" required>
                                    </div>
                                    <div class="control app-control-align-end">
                                        <button class="button is-link" type="submit" :class="{ 'is-loading': submittingExam }">
                                            ساخت آزمون
                                        </button>
                                    </div>
                                </div>
                            </form>
                        </div>

                        <div class="box">
                            <h2 class="title is-6">ساخت خودکار آزمون هفتگی</h2>
                            <p class="has-text-grey mb-3">
                                برای هفتهٔ انتخاب‌شده، یک آزمون بر اساس سرفصل‌هایی بسازید که دانش‌آموز به‌تازگی مطالعه کرده است.
                            </p>
                            <div class="field is-grouped is-grouped-multiline">
                                <div class="control is-expanded">
                                    <label class="label" for="weeklyStudent">دانش‌آموز</label>
                                    <div class="select is-fullwidth">
                                        <select id="weeklyStudent" x-model="weeklyForm.studentId">
                                            <option value="">— انتخاب کنید —</option>
                                            <template x-for="student in students" :key="'wk-' + student.studentId">
                                                <option :value="student.studentId" x-text="studentLabel(student.studentId)"></option>
                                            </template>
                                        </select>
                                    </div>
                                </div>
                                <div class="control">
                                    <label class="label" for="weeklyDate">یک روز از هفته‌ی مورد نظر</label>
                                    <input class="input" dir="ltr" id="weeklyDate" type="date" x-model="weeklyForm.date">
                                </div>
                                <div class="control app-control-align-end">
                                    <button class="button is-link" type="button"
                                            :disabled="generatingWeekly"
                                            :class="{ 'is-loading': generatingWeekly }" @click="generateWeekly">
                                        ساخت آزمون هفتگی
                                    </button>
                                </div>
                            </div>

                            <template x-if="weeklyResult">
                                <div class="box">
                                    <p class="mb-2">آزمون هفتگی برای هفته‌ی <span dir="ltr" x-text="Calendar.formatDate(weeklyResult.weekStart)"></span> ساخته شد:</p>
                                    <div class="table-container">
                                    <table class="table is-fullwidth is-narrow">
                                        <thead><tr><th scope="col">سرفصل</th><th scope="col">تعداد سؤال</th></tr></thead>
                                        <tbody>
                                        <template x-for="section in weeklyResult.sections" :key="section.id">
                                            <tr>
                                                <td x-text="topicName(section.topicId)"></td>
                                                <td dir="ltr" x-text="Calendar.digits(section.questionCount)"></td>
                                            </tr>
                                        </template>
                                        </tbody>
                                    </table>
                                    </div>
                                </div>
                            </template>
                        </div>
                    </div>
                </template>
            `)
    </div>
</section>
`)
