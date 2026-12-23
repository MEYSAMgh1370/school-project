@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "صفحهٔ عمومی مدرسه",
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/modal-focus.js",
        "/js/school-api.js", "/js/school-portal.js"),
    styles = java.util.List.of("/css/school-portal.css"),
    content = @`
@template.layout.navbar(navbar = navbar)

<main class="section" id="main-content" tabindex="-1" x-data="schoolPortal()"
      @school-changed.window="load($event.detail.id)">
    <div class="container is-max-desktop">
        <div class="is-flex is-justify-content-space-between is-align-items-baseline is-flex-wrap-wrap is-gap-3 mb-4">
            <h1 class="title is-4 mb-0" x-ref="heading" tabindex="-1">صفحهٔ عمومی مدرسه</h1>
            <button type="button" class="button is-primary" x-cloak x-show="settings?.slug"
                    :class="{ 'is-loading': busy === 'publish' }" :disabled="Boolean(busy)"
                    @click="openDialog('publish', $el)">انتشار اطلاعات</button>
        </div>
        @template.layout.school-scope(
            noSchoolMessage = "برای مدیریت صفحهٔ عمومی، یک مدرسه را از فهرست بالا انتخاب کنید.",
            content = @`
                <p role="status" x-show="loading">در حال بارگیری اطلاعات…</p>
                <button class="button is-light mb-4" type="button" x-show="!loading && (!settings || stale) && error"
                        @click="openDialog('reload', $el)">بارگیری نسخهٔ ذخیره‌شده</button>
                <template x-if="settings">
                    <div>
                        <section class="box" aria-labelledby="publicPortalStatus">
                            <h2 class="title is-5 school-portal-text" id="publicPortalStatus" x-text="settings.schoolName"></h2>
                            <p x-text="publicationStatus"></p>
                            <p class="is-size-7 mt-2" x-show="settings.publishedAt">
                                تاریخ انتشار
                                <time :datetime="settings.publishedAt"
                                      x-text="settings.publishedAt ? window.Calendar.formatDate(settings.publishedAt) : ''"></time>
                            </p>
                            <p class="mt-2" x-show="!settings.slug">مدرسه برای انتشار اطلاعات به نشانی ورود نیاز دارد.</p>
                            <div class="buttons mt-3 mb-0" x-show="settings.slug">
                                <a class="button is-light" :href="'/s/' + settings.slug" target="_blank" rel="noopener">
                                    مشاهدهٔ صفحهٔ عمومی
                                </a>
                                <button class="button is-danger is-light" type="button" x-show="settings.published"
                                        :class="{ 'is-loading': busy === 'withdraw' }" :disabled="Boolean(busy)"
                                        @click="openDialog('withdraw', $el)">لغو انتشار اطلاعات</button>
                            </div>
                        </section>

                        <form class="box" @submit.prevent="saveDraft" novalidate>
                            <fieldset :disabled="Boolean(busy)">
                                <h2 class="title is-5">پیش‌نویس</h2>
                                <div class="field">
                                    <label class="label" for="portalIntroduction">معرفی مدرسه</label>
                                    <div class="control">
                                        <textarea class="textarea" id="portalIntroduction" rows="5" required maxlength="2000"
                                                  x-ref="introduction" x-model="form.introduction"
                                                  :class="{ 'is-danger': fieldErrors.introduction }"
                                                  :aria-invalid="Boolean(fieldErrors.introduction)"
                                                  aria-describedby="portalIntroductionError"></textarea>
                                    </div>
                                    <p class="help is-danger" id="portalIntroductionError" x-show="fieldErrors.introduction"
                                       x-text="fieldErrors.introduction"></p>
                                </div>
                                <div class="field">
                                    <label class="label" for="portalAddress">نشانی عمومی</label>
                                    <div class="control">
                                        <textarea class="textarea" id="portalAddress" rows="2" maxlength="300"
                                                  x-ref="address" x-model="form.address" :class="{ 'is-danger': fieldErrors.address }"
                                                  :aria-invalid="Boolean(fieldErrors.address)" aria-describedby="portalAddressError"></textarea>
                                    </div>
                                    <p class="help is-danger" id="portalAddressError" x-show="fieldErrors.address" x-text="fieldErrors.address"></p>
                                </div>
                                <div class="field">
                                    <label class="label" for="portalPhone">تلفن عمومی</label>
                                    <div class="control">
                                        <input class="input" id="portalPhone" dir="ltr" type="tel" maxlength="40"
                                               x-ref="phone" x-model="form.phone" :class="{ 'is-danger': fieldErrors.phone }"
                                               :aria-invalid="Boolean(fieldErrors.phone)" aria-describedby="portalPhoneError">
                                    </div>
                                    <p class="help is-danger" id="portalPhoneError" x-show="fieldErrors.phone" x-text="fieldErrors.phone"></p>
                                </div>
                                <div class="field">
                                    <label class="label" for="portalHours">ساعات پاسخ‌گویی</label>
                                    <div class="control">
                                        <input class="input" id="portalHours" type="text" maxlength="160"
                                               x-ref="officeHours" x-model="form.officeHours"
                                               :class="{ 'is-danger': fieldErrors.officeHours }" :aria-invalid="Boolean(fieldErrors.officeHours)"
                                               aria-describedby="portalHoursError">
                                    </div>
                                    <p class="help is-danger" id="portalHoursError" x-show="fieldErrors.officeHours" x-text="fieldErrors.officeHours"></p>
                                </div>
                                <button class="button is-light" type="submit" :class="{ 'is-loading': busy === 'save' }">
                                    ذخیرهٔ پیش‌نویس
                                </button>
                            </fieldset>
                        </form>
                    </div>
                </template>
            `)
    </div>

    <div class="modal is-active" role="dialog" aria-modal="true" aria-labelledby="portalDialogTitle" x-ref="modal"
         x-cloak x-show="dialog" @keydown.escape.stop="closeDialog()" @keydown.tab="window.ModalFocus.trap($event, $el)">
        <div class="modal-background" @click="closeDialog()"></div>
        <div class="modal-card">
            <header class="modal-card-head">
                <h2 class="modal-card-title title is-5" id="portalDialogTitle" x-text="dialogTitle"></h2>
            </header>
            <section class="modal-card-body"><p x-text="dialogMessage"></p></section>
            <footer class="modal-card-foot is-flex-wrap-wrap">
                <button class="button" type="button" :class="dialog === 'publish' ? 'is-primary' : 'is-danger'"
                        @click="confirmDialog()" x-text="dialogTitle"></button>
                <button class="button is-light" type="button" x-ref="cancel" @click="closeDialog()">انصراف</button>
            </footer>
        </div>
    </div>
</main>
`)
