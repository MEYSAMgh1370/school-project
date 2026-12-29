@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar
@param boolean staff

@template.layout.main(title = staff ? "مدیریت درخواست‌های پشتیبانی" : "درخواست‌های پشتیبانی",
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/school-api.js", "/js/support-tickets.js"),
    styles = java.util.List.of("/css/support-tickets.css"), content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="supportTickets(${Boolean.toString(staff)})"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container support-tickets-content">
        <header class="support-ticket-line mb-4">
            @template.layout.page-header(title = staff ? "مدیریت درخواست‌های پشتیبانی" : "درخواست‌های پشتیبانی")
            @if(!staff)
                <button class="button is-primary" type="button" id="support-new-ticket" x-ref="newTicket" x-cloak
                        x-show="loaded && !blocked && !selected && !composing" :disabled="busy" @click="openComposer">ایجاد درخواست</button>
            @endif
        </header>
        @template.layout.school-scope(noSchoolMessage = "برای دیدن درخواست‌های پشتیبانی، یک مدرسه انتخاب کنید.", content = @`
            <div x-cloak x-show="!blocked">
                @if(!staff)
                    <template x-if="composing">
                        <form class="box" @submit.prevent="createTicket" novalidate>
                            <h2 class="title is-5">درخواست تازه</h2>
                            <div class="field">
                                <label class="label" for="support-subject">موضوع</label>
                                <input id="support-subject" class="input" type="text" dir="auto" maxlength="160" x-ref="subject"
                                       x-model="subject" :disabled="busy" :class="{ 'is-danger': fields.subject }"
                                       :aria-invalid="Boolean(fields.subject)" aria-describedby="support-subject-error">
                                <p id="support-subject-error" class="help is-danger" x-show="fields.subject" x-text="fields.subject"></p>
                            </div>
                            <div class="field">
                                <label class="label" for="support-body">متن درخواست</label>
                                <textarea id="support-body" class="textarea" dir="auto" maxlength="4000" rows="4" x-ref="body"
                                          x-model="body" :disabled="busy" :class="{ 'is-danger': fields.body }"
                                          :aria-invalid="Boolean(fields.body)" aria-describedby="support-body-error"></textarea>
                                <p id="support-body-error" class="help is-danger" x-show="fields.body" x-text="fields.body"></p>
                            </div>
                            <div class="buttons">
                                <button class="button is-primary" type="submit" :disabled="busy" :class="{ 'is-loading': busy }">ثبت درخواست</button>
                                <button class="button is-light" type="button" :disabled="busy" @click="cancelComposer">انصراف</button>
                            </div>
                        </form>
                    </template>
                @endif

                <section x-show="!selected && !composing" aria-label="فهرست درخواست‌های پشتیبانی">
                    <div class="support-ticket-filters mb-4" x-show="loaded">
                        <div class="field mb-0">
                            <label class="label" for="support-status-filter">وضعیت</label>
                            <div class="select is-fullwidth">
                                <select id="support-status-filter" x-model="statusFilter" :disabled="loading || busy" @change="loadList(0)">
                                    <option value="">همه</option>
                                    <option value="OPEN">باز</option>
                                    <option value="CLOSED">بسته‌شده</option>
                                </select>
                            </div>
                        </div>
                        <div class="field mb-0" x-show="tickets.length">
                            <label class="label" for="support-query">جست‌وجو در این صفحه</label>
                            <input id="support-query" class="input" type="search" dir="auto" x-model="query">
                        </div>
                    </div>
                    <p class="mb-4" role="status" x-show="loading">در حال بارگذاری درخواست‌ها…</p>
                    <button class="button is-light mb-4" type="button" x-show="listFailed && !loading"
                            @click="loadList(requestedPage)">تلاش دوباره</button>
                    <div class="notification" x-show="loaded && !loading && !listFailed && !visibleTickets.length">
                        <p x-show="tickets.length">درخواست مطابق جست‌وجو در این صفحه پیدا نشد.</p>
                        <p x-show="!tickets.length && statusFilter">درخواستی با این وضعیت در این صفحه وجود ندارد.</p>
                        @if(staff)
                            <p x-show="!tickets.length && !statusFilter">درخواست‌هایی که اعضای مدرسه ثبت می‌کنند، اینجا نمایش داده می‌شوند.</p>
                        @else
                            <p x-show="!tickets.length && !statusFilter">برای دریافت کمک از مدرسه، «ایجاد درخواست» را انتخاب کنید.</p>
                        @endif
                    </div>
                    <template x-for="ticket in visibleTickets" :key="ticket.id">
                        <article class="box">
                            <div class="support-ticket-line mb-2">
                                <h2 class="title is-6" dir="auto" x-text="ticket.subject"></h2>
                                <span class="tag is-light" x-text="ticket.status === 'CLOSED' ? 'بسته‌شده' : 'باز'"></span>
                            </div>
                            <div class="support-ticket-line is-size-7 has-text-grey">
                                @if(staff)
                                    <p>درخواست‌کننده <bdi x-text="ticket.requesterName || 'عضو مدرسه'"></bdi></p>
                                @endif
                                <p>آخرین فعالیت <time :datetime="ticket.updatedAt" x-text="timestamp(ticket.updatedAt)"></time></p>
                            </div>
                            <button class="button is-light mt-3" type="button" :id="'support-ticket-' + ticket.id" :disabled="loading || busy"
                                    :aria-label="'مشاهدهٔ گفتگو برای ' + ticket.subject"
                                    @click="openTicket(ticket.id)">مشاهدهٔ گفتگو</button>
                        </article>
                    </template>
                    <nav class="buttons mt-4" aria-label="صفحه‌بندی درخواست‌ها" x-show="loaded && (page > 0 || hasNext)">
                        <button class="button is-light" type="button" x-show="page > 0" :disabled="loading || busy"
                                @click="loadList(page - 1)">صفحهٔ قبل</button>
                        <span class="is-size-7 has-text-grey" role="status" x-text="'صفحهٔ ' + Calendar.digits(page + 1)"></span>
                        <button class="button is-light" type="button" x-show="hasNext" :disabled="loading || busy"
                                @click="loadList(page + 1)">صفحهٔ بعد</button>
                    </nav>
                </section>

                <template x-if="selected">
                    <section aria-label="گفتگوی پشتیبانی">
                        <button id="support-back" class="button is-light mb-4" type="button" :disabled="busy"
                                @click="backToList">بازگشت به فهرست</button>
                        <template x-if="selected.subject">
                            <div class="box">
                                <div class="support-ticket-line mb-2">
                                    <h2 class="title is-5" tabindex="-1" x-ref="threadHeading" dir="auto" x-text="selected.subject"></h2>
                                    <span class="tag is-light" x-text="selected.status === 'CLOSED' ? 'بسته‌شده' : 'باز'"></span>
                                </div>
                                @if(staff)
                                    <p class="is-size-7 has-text-grey mb-2">درخواست‌کننده <bdi x-text="selected.requesterName || 'عضو مدرسه'"></bdi></p>
                                @endif
                                <p class="is-size-7 has-text-grey">
                                    ثبت درخواست <time :datetime="selected.createdAt" x-text="timestamp(selected.createdAt)"></time>
                                </p>
                                <p class="is-size-7 has-text-grey mt-2" x-show="selected.status === 'CLOSED'">
                                    بسته‌شدن درخواست <time :datetime="selected.closedAt" x-text="timestamp(selected.closedAt)"></time>
                                </p>
                            </div>
                        </template>
                        <p class="mb-4" role="status" x-show="detailLoading">در حال بارگذاری گفتگو…</p>
                        <button class="button is-light mb-4" type="button" x-show="detailFailed && !detailLoading"
                                @click="loadThread(messagePage)">تلاش دوباره</button>
                        <div x-show="!detailFailed">
                            <nav class="buttons mb-4" aria-label="صفحه‌بندی پیام‌ها" x-show="messagePage > 0 || hasOlder">
                                <button class="button is-light" type="button" x-show="hasOlder" :disabled="detailLoading || busy"
                                        @click="loadThread(messagePage + 1)">پیام‌های قدیمی‌تر</button>
                                <button class="button is-light" type="button" x-show="messagePage > 0" :disabled="detailLoading || busy"
                                        @click="loadThread(messagePage - 1)">پیام‌های تازه‌تر</button>
                            </nav>
                            <ul class="support-ticket-messages mb-4" role="list" aria-label="پیام‌های گفتگو">
                                <template x-for="message in messages" :key="message.id">
                                    <li class="box support-ticket-message" :class="{ 'support-ticket-message-staff': message.authorType === 'SUPPORT' }">
                                        <div class="support-ticket-line mb-2">
                                            <strong x-text="message.authorType === 'SUPPORT' ? 'پشتیبانی مدرسه' : 'درخواست‌کننده'"></strong>
                                            <time class="is-size-7 has-text-grey" :datetime="message.createdAt" x-text="timestamp(message.createdAt)"></time>
                                        </div>
                                        <p class="support-ticket-message-text" dir="auto" x-text="message.body"></p>
                                    </li>
                                </template>
                            </ul>
                        </div>
                        <p class="notification" x-show="selected.status === 'CLOSED'">این درخواست بسته شده است. پیام‌های گفتگو همچنان در دسترس‌اند.</p>
                        <form class="box" x-show="selected.status === 'OPEN' && !detailFailed && !detailLoading"
                              @submit.prevent="sendReply" novalidate>
                            <div class="field">
                                <label class="label" for="support-reply">متن پاسخ</label>
                                <textarea id="support-reply" class="textarea" dir="auto" maxlength="4000" rows="3" x-ref="reply"
                                          x-model="replyBody" :disabled="busy" :class="{ 'is-danger': fields.reply }"
                                          :aria-invalid="Boolean(fields.reply)" aria-describedby="support-reply-error"></textarea>
                                <p id="support-reply-error" class="help is-danger" x-show="fields.reply" x-text="fields.reply"></p>
                            </div>
                            <div class="buttons">
                                <button class="button is-primary" type="submit" :disabled="busy" :class="{ 'is-loading': busy }">ارسال پاسخ</button>
                                @if(staff)
                                    <button id="support-close" class="button is-light" type="button" :disabled="busy"
                                            @click="askClose">بستن درخواست</button>
                                @endif
                            </div>
                        </form>
                    </section>
                </template>

                @if(staff)
                    <dialog class="box support-ticket-dialog" x-ref="closeDialog" aria-labelledby="support-close-heading"
                            @cancel.prevent="cancelClose" @click.self="cancelClose">
                        <h2 id="support-close-heading" class="title is-5">بستن درخواست</h2>
                        <p class="mb-4">با بستن درخواست، گفتگو برای هر دو طرف قابل مشاهده می‌ماند و امکان ارسال پاسخ پایان می‌یابد.</p>
                        <div class="buttons">
                            <button class="button is-light" type="button" autofocus :disabled="busy" @click="cancelClose">انصراف</button>
                            <button class="button is-danger" type="button" :disabled="busy" @click="closeTicket">تأیید بستن درخواست</button>
                        </div>
                    </dialog>
                @endif
            </div>
        `)
    </div>
</main>
`)
