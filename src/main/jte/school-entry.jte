@import com.example.roshdeandishe.web.model.SchoolEntryModel

@param SchoolEntryModel model

@template.layout.main(title = model.found() ? model.schoolName() : "مدرسه یافت نشد",
    styles = java.util.List.of("/css/school-portal.css"),
    content = @`
<main id="main-content" tabindex="-1">
    @if(model.found())
        <header class="hero is-primary">
            <div class="hero-body">
                <div class="container is-max-desktop">
                    <h1 class="title is-4 school-portal-text">${model.schoolName()}</h1>
                    <div class="buttons mb-0">
                        @if(model.authenticated())
                            <a class="button is-white" href="/dashboard"
                               onclick="localStorage.setItem('selectedSchoolId', '${model.schoolId()}')">ادامه به پیشخوان</a>
                        @else
                            <a class="button is-white" href="/login"
                               onclick="localStorage.setItem('selectedSchoolId', '${model.schoolId()}')">ورود</a>
                            <a class="button is-ghost has-text-white" href="/activate"
                               onclick="localStorage.setItem('selectedSchoolId', '${model.schoolId()}')">فعال‌سازی حساب با کد دعوت</a>
                        @endif
                    </div>
                </div>
            </div>
        </header>

        @if(model.profile() != null)
            <div class="section">
                <div class="container is-max-desktop">
                    <section class="box" aria-labelledby="schoolIntroduction">
                        <h2 class="title is-5" id="schoolIntroduction">معرفی مدرسه</h2>
                        <p class="school-portal-text" dir="auto">${model.profile().introduction()}</p>
                    </section>
                    @if(model.profile().address() != null || model.profile().phone() != null || model.profile().officeHours() != null)
                        <section class="box" aria-labelledby="schoolContact">
                            <h2 class="title is-5" id="schoolContact">تماس با مدرسه</h2>
                            <dl class="columns is-multiline">
                                @if(model.profile().address() != null)
                                    <div class="column is-one-third">
                                        <dt class="has-text-weight-semibold">نشانی</dt>
                                        <dd class="school-portal-text" dir="auto">${model.profile().address()}</dd>
                                    </div>
                                @endif
                                @if(model.profile().phone() != null)
                                    <div class="column is-one-third">
                                        <dt class="has-text-weight-semibold">تلفن</dt>
                                        <dd class="school-portal-text"><bdi dir="ltr">${model.profile().phone()}</bdi></dd>
                                    </div>
                                @endif
                                @if(model.profile().officeHours() != null)
                                    <div class="column is-one-third">
                                        <dt class="has-text-weight-semibold">ساعات پاسخ‌گویی</dt>
                                        <dd class="school-portal-text" dir="auto">${model.profile().officeHours()}</dd>
                                    </div>
                                @endif
                            </dl>
                        </section>
                    @endif
                </div>
            </div>
        @endif
        <footer class="section">
            <div class="container is-max-desktop">
                <a href="/">رشدِاندیشه</a>
            </div>
        </footer>
    @else
        <div class="section">
            <div class="container is-max-desktop">
                <h1 class="title is-4">مدرسه‌ای با این نشانی یافت نشد</h1>
                <p class="mb-4">نشانی را بررسی کنید یا از مدیر مدرسه نشانی درست را بخواهید.</p>
                <a class="button is-primary" href="/">صفحهٔ اصلی رشدِاندیشه</a>
            </div>
        </div>
    @endif
</main>
`)
