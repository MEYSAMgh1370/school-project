@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@for(var school : navbar.schools())
    <p class="has-text-grey school-posts-text mb-4" dir="auto" x-cloak x-show="schoolId === ${school.id()}">${school.name()}</p>
@endfor
