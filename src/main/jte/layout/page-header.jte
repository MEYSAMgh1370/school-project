<%-- عنوان صفحه (DESIGN.md §۳: نقشِ «Page title» همیشه `title is-4` و
     فقط یکی در هر صفحه). زیرعنوان اختیاری است و اگر بیاید `subtitle is-6`
     می‌شود — همان چیزی که شش صفحه از قبل دستی می‌نوشتند. --%>
@param String title
@param String subtitle = null
@param String count = null
@param gg.jte.Content actions = null

<header class="app-page-heading">
    <div>
        <h1 class="title is-4">${title}
            @if(count != null)
                <span class="tag is-primary is-light">${count}</span>
            @endif
        </h1>
        @if(subtitle != null)
            <p class="subtitle is-6">${subtitle}</p>
        @endif
    </div>
    @if(actions != null)
        <div class="buttons">${actions}</div>
    @endif
</header>
