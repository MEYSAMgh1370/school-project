@param boolean staff

<div x-show="!blocked && !selected && !editor" x-cloak>
    <div class="discipline-toolbar mb-4" x-show="loaded">
        <div class="field mb-0" x-show="${staff ? "true" : "students.length > 1"}">
            <label class="label" for="disciplineStudentFilter">دانش‌آموز</label>
            <div class="select is-fullwidth">
                <select id="disciplineStudentFilter" x-model="studentFilter" @change="filterStudent">
                    <option value="">همهٔ دانش‌آموزان</option>
                    <template x-for="student in students" :key="student.id">
                        <option :value="String(student.id)" x-text="choiceLabel(student)"></option>
                    </template>
                </select>
            </div>
        </div>
        @if(staff)
            <div class="field mb-0">
                <label class="label" for="disciplineQuery">جست‌وجو در سوابق نمایش‌داده‌شده</label>
                <input class="input" id="disciplineQuery" type="search" dir="auto" x-model="query">
            </div>
        @endif
    </div>
    <p class="mb-4" role="status" x-show="loading">در حال بارگذاری سوابق…</p>
    <button class="button is-light mb-4" type="button" x-show="retry && !loading"
            @click="error = ''; load(!loaded, retryMore)">تلاش دوباره</button>
    <div class="notification" x-show="loaded && !loading && !retry && !visibleItems.length">
        <p x-show="items.length">سابقه‌ای با این جست‌وجو پیدا نشد.</p>
        @if(staff)
            <p x-show="!items.length">در این فهرست سابقه‌ای ثبت نشده است. برای افزودن سابقه، «ایجاد پیش‌نویس» را انتخاب کنید.</p>
        @else
            <p x-show="!items.length">اگر مدرسه سابقه‌ای را برای این دانش‌آموزان نهایی کند، اینجا نمایش داده می‌شود.</p>
        @endif
    </div>
    <template x-for="item in visibleItems" :key="item.id">
        <article class="box">
            <div class="discipline-header mb-2">
                <h2 class="title is-6 mb-0" dir="auto" x-text="item.title"></h2>
                @if(staff)
                    <span class="tag is-light" x-text="item.finalizedAt ? 'نهایی‌شده' : 'پیش‌نویس'"></span>
                @endif
            </div>
            <p class="is-size-7">
                <bdi x-text="studentName(item.studentId)"></bdi>
                <span aria-hidden="true"> · </span>
                <time :datetime="item.incidentDate" x-text="dateLabel(item.incidentDate)"></time>
            </p>
            @if(staff)
                <button class="button is-light mt-3" type="button" @click="openRecord(item)"
                        :aria-label="'باز کردن ' + item.title">باز کردن سابقه</button>
            @else
                <p class="discipline-text mt-3" dir="auto" x-text="item.details"></p>
            @endif
        </article>
    </template>
    <button class="button is-light" type="button" x-show="hasMore && !retry" :disabled="loading"
            :class="{ 'is-loading': loading }" @click="load(false, true)">سوابق قدیمی‌تر</button>
</div>
