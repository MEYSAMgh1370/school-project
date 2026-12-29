@import com.example.roshdeandishe.web.model.NavbarModel
@param NavbarModel navbar

@template.layout.main(title = "سوابق انضباطی من",
    scripts = java.util.List.of("/js/navbar.js", "/js/jalali.js", "/js/calendar.js", "/js/date-input.js", "/js/school-api.js", "/js/disciplinary-records.js"),
    styles = java.util.List.of("/css/disciplinary-records.css"),
    content = @`
@template.layout.navbar(navbar = navbar)
<main id="main-content" class="section" tabindex="-1" x-data="disciplinaryRecords(false)"
      @school-changed.window="changeSchool($event.detail.id)" @pageshow.window="restoreSchool($event)">
    <div class="container discipline-content">
        @template.layout.page-header(title = "سوابق انضباطی من")
        @template.layout.school-scope(noSchoolMessage = "برای دیدن سوابق انضباطی، یک مدرسه انتخاب کنید.", successNotice = false, content = @`
            @template.disciplinary-records.list(staff = false)
        `)
    </div>
</main>
`)
