@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "اعلان‌ها",
        scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/school-api.js", "/js/notifications.js"),
        content = @`
@template.layout.navbar(navbar = navbar)

<main id="main-content" class="section" tabindex="-1" x-data="notificationsPage"
      @inbox-updated.window="refreshInbox($event.detail)"
      @school-changed.window="changeSchool($event.detail.id)">
    <div class="container">
        @template.layout.page-header(title = "اعلان‌ها")

        <div x-cloak>
            @for(var school : navbar.schools())
                <p class="subtitle is-6" x-show="schoolId === ${school.id()}">${school.name()}</p>
            @endfor
            <p class="mb-4" x-show="eventKey">
                <a :href="schoolHref('/notifications')">بازگشت به اعلان‌ها</a>
            </p>
            <p class="notification is-light" x-show="!schoolId">برای دیدن اعلان‌ها، یک مدرسه انتخاب کنید.</p>
            <p class="mb-4" x-show="loading" role="status">در حال بارگذاری اعلان‌ها…</p>
            <div class="notification is-danger" x-show="error" role="alert">
                <p x-text="error"></p>
                <button class="button is-light mt-3" type="button" x-show="eventKey || retryPage !== null"
                        @click="eventKey ? loadEvent() : load(retryPage)">تلاش دوباره</button>
            </div>
            <p class="notification is-light" x-show="eventUnavailable" role="status">این اعلان در دسترس نیست.</p>
            <template x-if="event">
                <section class="box" aria-labelledby="notification-event-title">
                    <p class="tag is-light mb-2" x-text="typeLabel(event.type)"></p>
                    <h2 class="title is-5 mb-3" id="notification-event-title" x-text="event.title"></h2>
                    <p><span x-text="event.type === 'TRANSPORT' ? 'تاریخ سفر' : 'تاریخ رویداد'"></span>
                        <time :datetime="event.dueDate" x-text="formatDate(event.dueDate)"></time></p>
                </section>
            </template>
            <p class="notification is-success is-light" x-show="notice" x-text="notice" role="status"></p>
            <p class="notification is-light" x-show="schoolId && !eventKey && !loading && !error && items.length === 0">
                اعلان فعالی برای این مدرسه ندارید.
            </p>

            <ul aria-label="فهرست اعلان‌ها" x-show="items.length > 0">
                <template x-for="item in items" :key="item.key">
                    <li class="box mb-3">
                        <div class="is-flex is-flex-wrap-wrap is-align-items-center is-gap-2 mb-2">
                            <span class="tag is-light" x-text="typeLabel(item.type)"></span>
                            <span class="tag is-primary is-light" x-show="!item.read">خوانده‌نشده</span>
                            <span class="tag is-warning is-light" x-show="item.overdue">سررسید گذشته</span>
                        </div>
                        <p class="has-text-weight-semibold" x-text="item.title"></p>
                        <time class="is-size-7" :datetime="item.dueDate" x-text="formatDate(item.dueDate)"></time>
                        <div class="buttons mt-3">
                            <a class="button is-link is-light" :href="schoolHref(item.href)">مشاهده</a>
                            <button type="button" class="button is-light" x-show="!item.read"
                                    :aria-disabled="busyKey !== null || loading"
                                    :class="{ 'is-loading': busyKey === item.key }"
                                    @click="markRead(item, $el)">علامت‌گذاری به‌عنوان خوانده‌شده</button>
                        </div>
                    </li>
                </template>
            </ul>

            <nav class="pagination mt-4" aria-label="صفحه‌های اعلان‌ها" x-show="page > 0 || hasNext()">
                <button class="pagination-previous" type="button" :disabled="loading || busyKey !== null || page === 0"
                        @click="load(page - 1)">صفحه قبل</button>
                <button class="pagination-next" type="button" :disabled="loading || busyKey !== null || !hasNext()"
                        @click="load(page + 1)">صفحه بعد</button>
            </nav>
        </div>
    </div>
</main>
`)
