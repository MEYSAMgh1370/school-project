@param String emptyMessage

<p class="mb-4" role="status" x-show="loading">در حال بارگذاری نظرسنجی‌ها…</p>
<button class="button is-light mb-4" type="button" x-show="retryPage !== null && !loading"
        @click="loadPage(retryPage)">تلاش دوباره</button>
<div class="notification" x-show="loaded && !loading && retryPage === null && !filteredItems.length">
    <p x-show="items.length">نظرسنجی‌ای با این جست‌وجو پیدا نشد.</p>
    <p x-show="!items.length">${emptyMessage}</p>
</div>
