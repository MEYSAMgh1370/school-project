<nav class="pagination is-small" aria-label="صفحه‌های فهرست تکالیف" x-show="pageCount > 1">
    <button class="pagination-previous" type="button" @click="page--" :disabled="page === 1">قبلی</button>
    <button class="pagination-next" type="button" @click="page++" :disabled="page === pageCount">بعدی</button>
    <p class="pagination-list" role="status" x-text="Calendar.digits(page) + ' از ' + Calendar.digits(pageCount)"></p>
</nav>
