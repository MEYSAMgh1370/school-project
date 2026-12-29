<form class="box" x-ref="editorForm" @submit.prevent="save" novalidate>
    <h2 class="title is-5" x-text="editor === 'draft' ? 'ایجاد پیش‌نویس' : 'اصلاح سابقه'"></h2>
    <div class="field" x-show="editor === 'draft'">
        <label class="label" for="disciplineStudent">دانش‌آموز</label>
        <div class="select is-fullwidth" :class="{ 'is-danger': errors.studentId }">
            <select id="disciplineStudent" x-ref="studentChoice" x-model="form.studentId" :disabled="busy"
                    :aria-invalid="Boolean(errors.studentId)" aria-describedby="disciplineStudentError">
                <option value="">انتخاب دانش‌آموز</option>
                <template x-for="student in students" :key="student.id">
                    <option :value="String(student.id)" x-text="choiceLabel(student)"></option>
                </template>
            </select>
        </div>
        <p class="help is-danger" id="disciplineStudentError" x-show="errors.studentId" x-text="errors.studentId"></p>
    </div>
    <div class="field">
        <label class="label" for="disciplineDate">تاریخ رویداد</label>
        <input id="disciplineDate" x-ref="incidentDate" type="text" dir="ltr" class="input discipline-date" maxlength="20"
               x-model="form.date" :disabled="busy" :class="{ 'is-danger': errors.date }"
               :aria-invalid="Boolean(errors.date)" aria-describedby="disciplineDateHint disciplineDateError">
        <p id="disciplineDateHint" class="help">نمونه <bdi x-text="DateInput.format(DateInput.today())"></bdi></p>
        <p id="disciplineDateError" class="help is-danger" x-show="errors.date" x-text="errors.date"></p>
    </div>
    <div class="field">
        <label class="label" for="disciplineTitle">عنوان</label>
        <input class="input" id="disciplineTitle" type="text" dir="auto" maxlength="160" x-model="form.title"
               :disabled="busy" :class="{ 'is-danger': errors.title }" :aria-invalid="Boolean(errors.title)"
               aria-describedby="disciplineTitleError">
        <p id="disciplineTitleError" class="help is-danger" x-show="errors.title" x-text="errors.title"></p>
    </div>
    <div class="field">
        <label class="label" for="disciplineDetails">شرح رویداد</label>
        <textarea class="textarea" id="disciplineDetails" dir="auto" rows="4" maxlength="4000" x-model="form.details"
                  :disabled="busy" :class="{ 'is-danger': errors.details }" :aria-invalid="Boolean(errors.details)"
                  aria-describedby="disciplineDetailsError"></textarea>
        <p id="disciplineDetailsError" class="help is-danger" x-show="errors.details" x-text="errors.details"></p>
    </div>
    <div class="field" x-show="editor === 'correction'">
        <label class="label" for="disciplineReason">دلیل اصلاح</label>
        <textarea class="textarea" id="disciplineReason" dir="auto" rows="3" maxlength="1000" x-model="form.reason"
                  :disabled="busy" :class="{ 'is-danger': errors.reason }" :aria-invalid="Boolean(errors.reason)"
                  aria-describedby="disciplineReasonError"></textarea>
        <p id="disciplineReasonError" class="help is-danger" x-show="errors.reason" x-text="errors.reason"></p>
    </div>
    <div class="buttons">
        <button class="button is-primary" type="submit" :class="{ 'is-loading': busy }" :disabled="busy || stale"
                x-text="editor === 'draft' ? 'ذخیرهٔ پیش‌نویس' : 'ثبت اصلاح'"></button>
        <button class="button is-light" type="button" :disabled="busy" @click="cancelEditor">انصراف</button>
    </div>
</form>
