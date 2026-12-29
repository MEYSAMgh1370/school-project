<nav class="buttons mt-4" aria-label="صفحه‌بندی نظرسنجی‌ها" x-show="loaded && (page > 0 || hasNext)">
    <button class="button is-light" type="button" :disabled="loading || busy" x-show="page > 0"
            @click="loadPage(page - 1)">صفحهٔ قبل</button>
    <span class="is-size-7 has-text-grey" role="status" x-text="'صفحهٔ ' + number(page + 1)"></span>
    <button class="button is-light" type="button" :disabled="loading || busy" x-show="hasNext"
            @click="loadPage(page + 1)">صفحهٔ بعد</button>
</nav>
