@param String postAuthenticationDestination

@template.layout.main(title = "ثبت‌نام", scripts = java.util.List.of("/js/register.js"), content = @`
<section class="hero is-fullheight" id="main-content" role="main" tabindex="-1">
    <div class="hero-body">
        <div class="container">
            <div class="columns is-centered">
                <div class="column is-4-desktop is-6-tablet">
                    <div class="box" x-data="registerPage()"
                         data-post-authentication-destination="${postAuthenticationDestination}">
                        @if(postAuthenticationDestination.equals("/schools/new"))
                            <h1 class="title is-4">ساخت حساب مدیر مدرسه</h1>
                            <p class="subtitle is-6">مرحلهٔ ۱ از ۲: ابتدا حساب کاربری خود را بسازید. در مرحلهٔ بعد مدرسه را ثبت می‌کنید.</p>
                        @else
                            <h1 class="title is-4">ثبت‌نام در رشدِاندیشه</h1>
                        @endif

                        <form @submit.prevent="submit">
                            <div class="field">
                                <label class="label" for="fullName">نام و نام خانوادگی</label>
                                <div class="control">
                                    <input class="input" id="fullName" type="text" x-model="fullName"
                                           autocomplete="name" required autofocus>
                                </div>
                            </div>

                            <div class="field">
                                <label class="label" for="email">ایمیل</label>
                                <div class="control">
                                    <input class="input" id="email" type="email" x-model="email"
                                           autocomplete="email" required dir="ltr">
                                </div>
                            </div>

                            <div class="field">
                                <label class="label" for="password">رمز عبور</label>
                                <div class="field has-addons mb-0">
                                    <div class="control is-expanded">
                                        <input class="input" id="password" :type="showPassword ? 'text' : 'password'"
                                               x-model="password" autocomplete="new-password" required minlength="8"
                                               :dir="showPassword ? 'ltr' : null" aria-describedby="password-help">
                                    </div>
                                    <div class="control">
                                        <button class="button" type="button" @click="showPassword = !showPassword"
                                                :aria-pressed="showPassword"
                                                x-text="showPassword ? 'پنهان' : 'نمایش'">نمایش</button>
                                    </div>
                                </div>
                                <p class="help" id="password-help">دست‌کم ۸ نویسه</p>
                            </div>

                            <div class="field">
                                <label class="label" for="passwordConfirm">تکرار رمز عبور</label>
                                <div class="control">
                                    <input class="input" id="passwordConfirm" :type="showPassword ? 'text' : 'password'"
                                           x-model="passwordConfirm" autocomplete="new-password" required
                                           :dir="showPassword ? 'ltr' : null"
                                           :aria-invalid="passwordsMismatch" aria-describedby="password-mismatch">
                                </div>
                                <p class="help is-danger" role="alert" id="password-mismatch" x-cloak x-show="passwordsMismatch"><span class="app-notice">@template.layout.icon(name = "alert", size = 16)<span>رمز عبور و تکرار آن یکسان نیستند.</span></span></p>
                            </div>

                            <div class="field">
                                <div class="control">
                                    <button class="button is-link is-fullwidth" type="submit" :disabled="submitting" :class="{ 'is-loading': submitting }">
                                        ثبت‌نام
                                    </button>
                                </div>
                            </div>
                        </form>

                        <div class="notification is-danger mt-4" role="alert"
                             x-cloak x-show="errorMessage"><span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span x-text="errorMessage"></span></span></div>

                        @if(!postAuthenticationDestination.equals("/schools/new"))
                            <p class="help has-text-centered mt-4">
                                اگر از مدرسه دعوت‌نامه دارید، نیازی به ثبت‌نام ندارید. از لینک دعوت یا
                                <a href="/activate">صفحهٔ فعال‌سازی</a> استفاده کنید.
                            </p>
                        @endif

                        <p class="has-text-centered mt-4">
                            @if(postAuthenticationDestination.equals("/schools/new"))
                                <a href="/login?next=/schools/new">حساب دارید؟ وارد شوید</a>
                            @else
                                <a href="/login">حساب دارید؟ وارد شوید</a>
                            @endif
                        </p>
                    </div>
                </div>
            </div>
        </div>
    </div>
</section>
`)
