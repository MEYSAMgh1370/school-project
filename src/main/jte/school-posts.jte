@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "انتشار پیام‌های مدرسه",
        scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/school-api.js", "/js/school-posts.js"),
        styles = java.util.List.of("/css/school-posts.css"),
        content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="schoolPosts(true)"
      @school-changed.window="changeSchool($event.detail.id)" @visibilitychange.document="refreshStoriesOnResume()"
      @focus.window="refreshStoriesOnResume()" @pageshow.window="if ($event.persisted) refreshStoriesOnResume()">
    <div class="container school-posts-content">
        <div class="is-flex is-justify-content-space-between is-align-items-start is-flex-wrap-wrap is-gap-3">
            <div>
                @template.layout.page-header(title = "انتشار پیام‌های مدرسه")
                @template.school-posts.school-name(navbar = navbar)
            </div>
            <button class="button is-primary is-hidden-mobile" x-cloak x-show="canCompose" form="school-post-form"
                    type="submit" :class="{ 'is-loading': busy === 'publish' }" :disabled="busy !== null">
                انتشار
            </button>
        </div>
        @template.layout.school-scope(
            noSchoolMessage = "برای انتشار پیام، یک مدرسه انتخاب کنید.",
            content = @`
                <div class="mb-5" x-show="canCompose">
                    @template.school-posts.compose()
                </div>
                @template.school-posts.list(publisher = true)
            `)
    </div>
    <dialog class="box school-posts-confirm" x-ref="withdrawDialog" aria-labelledby="withdraw-title"
            @cancel="if (busy === 'withdraw') $event.preventDefault()" @close="if (!$event.target.open) pendingWithdrawal = null">
        <h2 class="title is-5" id="withdraw-title">برداشتن پیام</h2>
        <p>با برداشتن این پیام، اعضای مدرسه دیگر آن را نمی‌بینند.</p>
        <p class="school-posts-text has-text-weight-semibold mt-2" dir="auto" x-text="pendingWithdrawal?.title"></p>
        <div class="buttons mt-4">
            <button class="button is-light" type="button" x-ref="cancelWithdrawal" @click="$refs.withdrawDialog.close()"
                    :disabled="busy === 'withdraw'">انصراف</button>
            <button class="button is-danger" type="button" @click="withdrawPost()"
                    :class="{ 'is-loading': busy === 'withdraw' }" :disabled="busy === 'withdraw'">
                برداشتن پیام
            </button>
        </div>
    </dialog>
</main>
`)
