@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "اطلاعیه‌ها و استوری‌ها",
        scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/school-api.js", "/js/school-posts.js"),
        styles = java.util.List.of("/css/school-posts.css"),
        content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="schoolPosts(false)"
      @school-changed.window="changeSchool($event.detail.id)" @visibilitychange.document="refreshStoriesOnResume()"
      @focus.window="refreshStoriesOnResume()" @pageshow.window="if ($event.persisted) refreshStoriesOnResume()">
    <div class="container school-posts-content">
        @template.layout.page-header(title = "اطلاعیه‌ها و استوری‌ها")
        @template.school-posts.school-name(navbar = navbar)
        @template.layout.school-scope(
            noSchoolMessage = "برای دیدن اطلاعیه‌ها و استوری‌ها، یک مدرسه انتخاب کنید.",
            successNotice = false,
            content = @`
                @template.school-posts.list(publisher = false)
            `)
    </div>
</main>
`)
