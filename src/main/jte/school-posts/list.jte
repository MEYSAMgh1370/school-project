@param boolean publisher

<div x-show="hasLoaded && !blocked">
    @if(publisher)
        <h2 class="title is-5">پیام‌های منتشرشده</h2>
    @endif
    <div class="buttons mb-4" role="group" aria-label="نوع پیام‌های فهرست">
        <button class="button" type="button" :class="{ 'is-primary is-light': kind === 'ANNOUNCEMENT' }"
                :aria-pressed="kind === 'ANNOUNCEMENT'" :disabled="busy !== null" @click="selectKind('ANNOUNCEMENT')">
            اطلاعیه‌ها
        </button>
        <button class="button" type="button" :class="{ 'is-primary is-light': kind === 'STORY' }"
                :aria-pressed="kind === 'STORY'" :disabled="busy !== null" @click="selectKind('STORY')">
            استوری‌ها
        </button>
    </div>
    <form class="school-posts-search mb-4" role="search" @submit.prevent="search()">
        <label class="label" for="school-post-search">جست‌وجو در پیام‌ها</label>
        <div class="is-flex is-flex-wrap-wrap is-gap-2">
            <input class="input" type="search" id="school-post-search" name="q" x-ref="searchInput"
                   x-model="searchInput" maxlength="100" dir="auto">
            <button class="button is-light" type="submit" :disabled="busy !== null">جست‌وجو</button>
            <button class="button is-light" type="button" x-show="query" :disabled="busy !== null"
                    @click="clearSearch()">پاک‌کردن</button>
        </div>
    </form>
</div>

<p class="mb-4" x-show="loading" role="status">در حال بارگذاری پیام‌ها…</p>
<button class="button is-light mb-4" type="button" x-show="retryPage !== null"
        @click="load(retryPage, items.length > 0)">تلاش دوباره</button>
<div x-show="hasLoaded && !loading && !blocked && (retryPage === null || items.length > 0)">
    <p class="notification is-light" x-show="items.length === 0" role="status" x-text="emptyMessage"></p>
    @template.school-posts.stories()
    <ul x-show="items.length > 0 && (kind !== 'STORY' || ${publisher})" aria-label="پیام‌های مدرسه">
        <template x-for="post in items" :key="post.id">
            <li class="box mb-3">
                <button type="button" class="button is-light" x-show="post.hasVideo" @click="openStory(post)">پخش ویدیو</button>
                <details>
                    <summary class="school-posts-summary">
                        <span class="school-posts-text has-text-weight-bold" dir="auto" x-text="post.title"></span>
                    </summary>
                    <p class="school-posts-text school-posts-body mt-3" dir="auto" x-text="post.body"></p>
                </details>
                <div class="is-size-7 has-text-grey mt-2">
                    <p>زمان انتشار <time :datetime="post.publishedAt" x-text="dateLabel(post.publishedAt)"></time></p>
                    <p x-show="post.expiresAt">قابل مشاهده تا <time :datetime="post.expiresAt" x-text="dateLabel(post.expiresAt)"></time></p>
                    @if(publisher)
                        <p class="school-posts-text">گیرندگان <span dir="auto" x-text="audienceLabel(post)"></span></p>
                    @endif
                </div>
                @if(publisher)
                    <button class="button is-light mt-3" type="button" :disabled="busy !== null"
                            :aria-label="'برداشتن پیام «' + post.title + '»'" @click="askToWithdraw(post)">
                        برداشتن پیام
                    </button>
                @endif
            </li>
        </template>
    </ul>
    <nav class="pagination mt-4" aria-label="صفحه‌های پیام‌ها" x-show="page > 0 || hasNext">
        <button class="pagination-previous" type="button" :disabled="busy !== null || page === 0"
                @click="load(page - 1)">صفحهٔ قبل</button>
        <button class="pagination-next" type="button" :disabled="busy !== null || !hasNext"
                @click="load(page + 1)">صفحهٔ بعد</button>
    </nav>
</div>
