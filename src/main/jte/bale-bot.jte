@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

<%-- «بات بله‌ی مدرسه» (openspec/changes/bale-school-bots.md، بخش Pages). هدف: مدیر مدرسه بات اختصاصی مدرسه را
     در بله ثبت می‌کند تا اولیا و کارکنان با بات هم‌نام مدرسه حرف بزنند. اقدامِ اصلی «ثبت بات» در inline-end هدر
     است و دکمه‌ی submit فرمِ توکن است (form="baleBotForm"). حالت‌ها: بدون بات (سه گام + فرم)، فعال (نام، لینک،
     اعضای متصل، آخرین دریافت، «تعویض توکن»، «حذف بات» با modal)، غیرفعال (هشدار + فرم) و خطا (ناحیه‌ی مشترک
     school-scope). توکن فقط در ورودیِ password است و هرگز به صفحه برنمی‌گردد. سوییچ API کسب‌وکار در PR 1 نیست.
     API: GET/PUT/DELETE /api/admin/schools/{id}/bale-bot (مجوز BALE_BOT_MANAGE، بدون ماژول). --%>
@template.layout.main(title = "ربات بلهٔ مدرسه",
        scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/school-api.js", "/js/modal-focus.js", "/js/bale-bot-logic.js", "/js/bale-bot.js"),
        content = @`
@template.layout.navbar(navbar = navbar)

<section class="section" id="main-content" role="main" tabindex="-1" x-data="baleBotPage()">
    <div class="container">
        <div class="level is-mobile">
            <div class="level-left">
                <div>
                    @template.layout.page-header(
                        title = "ربات بلهٔ مدرسه",
                        subtitle = "ثبت ربات اختصاصی اختیاری است. با ثبت آن، اعضا از رباتی با نام و تصویر مدرسه در بله استفاده می‌کنند.")
                </div>
            </div>
            <div class="level-right" x-cloak x-show="schoolId && showForm">
                <button class="button is-link" type="submit" form="baleBotForm" id="baleBotRegister"
                        :class="{ 'is-loading': saving }">ثبت ربات</button>
            </div>
        </div>

        @template.layout.school-scope(
            noSchoolMessage = "برای مدیریت ربات بله، یک مدرسه را از فهرست بالای صفحه انتخاب کنید.",
            content = @`

                <p role="status" x-show="loading && !loaded">در حال بارگذاری...</p>

                <div x-show="!blocked">
                    <%-- ------------------------------------------------ بدون بات --%>
                    <div class="box" id="baleBotNone" x-cloak x-show="loaded && state === 'none'">
                        <h2 class="title is-5">راه‌اندازی ربات اختصاصی مدرسه</h2>
                        <p class="has-text-grey mb-3">تا پیش از ثبت ربات اختصاصی، مدرسه از ربات عمومی رشداندیشه در بله استفاده می‌کند.</p>
                        <ol class="mb-2">
                            <li>در بله با <span dir="ltr">@botfather</span> گفت‌وگو کنید و رباتی با نام و تصویر مدرسه بسازید.</li>
                            <li>توکنی را که BotFather به شما می‌دهد کپی کنید.</li>
                            <li>توکن را در کادر زیر وارد کنید و «ثبت ربات» را بزنید.</li>
                        </ol>
                    </div>

                    <%-- ------------------------------------------------ غیرفعال --%>
                    <div class="notification is-warning" role="alert" id="baleBotDisabled" x-cloak x-show="loaded && state === 'disabled'">
                        <span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span>توکن ربات دیگر معتبر نیست. تا زمان ثبت توکن معتبر، اعضا از ربات عمومی رشداندیشه استفاده می‌کنند. توکن جدید را از BotFather بگیرید و در کادر زیر وارد کنید.</span></span>
                    </div>
                    <div class="buttons" x-cloak x-show="loaded && state === 'disabled'">
                        <button class="button is-light" type="button" id="baleBotDeleteDisabled" @click="askRemove()">حذف ربات</button>
                    </div>

                    <%-- ------------------------------------------------ فعال --%>
                    <div class="box" id="baleBotActive" x-cloak x-show="loaded && state === 'active'">
                        <template x-if="bot">
                            <div>
                                <h2 class="title is-5">
                                    <span dir="ltr" x-text="'@' + bot.username"></span>
                                    <span class="tag is-light">فعال</span>
                                </h2>
                                <dl>
                                    <div class="py-1">
                                        <dt class="has-text-grey">لینک ربات</dt>
                                        <dd><a dir="ltr" target="_blank" rel="noopener noreferrer" :href="bot.link" x-text="bot.link.replace('https://', '')"></a></dd>
                                        <dd class="help">این لینک را برای اعضای مدرسه بفرستید.</dd>
                                    </div>
                                    <div class="py-1">
                                        <dt class="has-text-grey">اعضای متصل به ربات</dt>
                                        <dd x-text="membersText()"></dd>
                                    </div>
                                    <div class="py-1">
                                        <dt class="has-text-grey">آخرین پیام دریافتی از ربات</dt>
                                        <dd x-text="lastUpdateText()"></dd>
                                    </div>
                                </dl>
                                <div class="buttons mt-4">
                                    <button class="button is-light" type="button" id="baleBotReplace" @click="startReplace()">تعویض توکن</button>
                                    <button class="button is-light" type="button" id="baleBotDelete" @click="askRemove()">حذف ربات</button>
                                </div>
                            </div>
                        </template>
                    </div>

                    <%-- ------------------------------------------------ فرم توکن (بدون بات، غیرفعال یا تعویض) --%>
                    <form class="box" id="baleBotForm" novalidate autocomplete="off" x-cloak x-show="showForm" @submit.prevent="submit()">
                        <div class="notification is-warning" role="alert" id="baleBotRelinkWarning" x-show="state === 'none'">
                            <span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span>پس از ثبت ربات، اعضا باید آن را در بله باز کنند و شمارهٔ همراهشان را به اشتراک بگذارند. اعلان غیبت، فاکتور و یادآوری پس از اتصال برایشان ارسال می‌شود.</span></span>
                        </div>
                        <div class="notification is-warning" role="alert" id="baleBotReplaceWarning" x-show="replacing">
                            <span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span>ثبت دوبارهٔ توکن همین ربات، اتصال اعضا را حفظ می‌کند. اگر ربات دیگری ثبت کنید، اعضا باید آن را در بله باز کنند و شمارهٔ همراهشان را به اشتراک بگذارند تا دوباره پیام‌های مدرسه را دریافت کنند.</span></span>
                        </div>
                        <div class="field">
                            <label class="label" for="baleBotToken">توکن ربات</label>
                            <div class="control">
                                <input class="input" dir="ltr" id="baleBotToken" type="password" autocomplete="off"
                                       autocapitalize="off" spellcheck="false" x-model="token"
                                       :class="{ 'is-danger': tokenError }" :aria-invalid="tokenError ? 'true' : 'false'"
                                       aria-describedby="baleBotTokenHelp">
                            </div>
                            <p class="help is-danger" role="alert" id="baleBotTokenError" x-show="tokenError"><span class="app-notice">@template.layout.icon(name = "alert", size = 16)<span x-text="tokenError"></span></span></p>
                            <p class="help" id="baleBotTokenHelp">پس از ثبت، توکن نمایش داده نمی‌شود.</p>
                        </div>
                        <div class="field" x-show="replacing">
                            <button class="button is-light" type="button" id="baleBotCancelReplace" @click="cancelReplace()">انصراف</button>
                        </div>
                    </form>
                </div>

                <%-- ------------------------------------------------ تأیید حذف --%>
                <div class="modal" role="dialog" aria-modal="true" aria-labelledby="baleBotDeleteTitle"
                     tabindex="-1" x-ref="confirmModal" :class="{ 'is-active': confirming }" x-cloak
                     @keydown.tab="window.ModalFocus.trap($event, $el)" @keydown.escape.stop="closeConfirm">
                    <div class="modal-background" @click="closeConfirm"></div>
                    <div class="modal-card">
                        <header class="modal-card-head">
                            <p class="modal-card-title" id="baleBotDeleteTitle">حذف ربات مدرسه</p>
                            <button class="delete" type="button" aria-label="بستن" @click="closeConfirm"></button>
                        </header>
                        <section class="modal-card-body">
                            <div class="notification is-danger" role="alert" x-show="confirmError"><span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span x-text="confirmError"></span></span></div>
                            <p class="has-text-weight-semibold">آیا از حذف ربات مدرسه مطمئن هستید؟</p>
                            <ul class="mt-2">
                                <li>اتصال اعضا به ربات مدرسه قطع می‌شود و پیام‌های مدرسه دوباره از ربات عمومی رشداندیشه ارسال می‌شود.</li>
                                <li>اعضایی که به ربات عمومی متصل‌اند همچنان پیام می‌گیرند. سایر اعضا باید ربات عمومی را در بله باز کنند و شمارهٔ همراهشان را به اشتراک بگذارند.</li>
                                <li>برای ثبت دوبارهٔ ربات باید توکن را دوباره وارد کنید.</li>
                            </ul>
                        </section>
                        <footer class="modal-card-foot">
                            <button class="button is-danger" type="button" id="baleBotConfirmDelete"
                                    :class="{ 'is-loading': saving }" @click="runRemove()">حذف قطعی</button>
                            <button class="button" type="button" @click="closeConfirm()">انصراف</button>
                        </footer>
                    </div>
                </div>
            `)
    </div>
</section>
`)
