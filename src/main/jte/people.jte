@import com.example.roshdeandishe.web.model.NavbarModel

@param NavbarModel navbar

@template.layout.main(title = "اعضای مدرسه", scripts = java.util.List.of("/js/navbar.js", "/js/digits.js", "/js/list-search.js", "/js/modal-focus.js", "/js/people.js"), content = @`
@template.layout.navbar(navbar = navbar)

<section class="section" id="main-content" role="main" tabindex="-1" x-data="peoplePage()">
    <div class="container">
        <header class="app-page-heading people-heading">
            <div>
                <h1 class="title is-4">اعضا و کادر مدرسه <span class="tag is-primary is-light" x-cloak x-show="members.length" x-text="memberCount.toLocaleString(document.documentElement.lang) + ' عضو'"></span></h1>
                <p class="subtitle is-6">مدیریت همکاران، معلمان، اولیا و دانش‌آموزان در
                @for(var school : navbar.schools())
                    <span x-cloak x-show="schoolId === ${school.id()}">${school.name()}</span>
                @endfor</p>
            </div>
            <button type="button" class="button is-primary" x-cloak x-show="schoolId" aria-controls="invite-form"
                    x-ref="addTrigger" aria-haspopup="dialog" @click="openAdd()">
                @template.layout.icon(name = "people", size = 16)
                <span>افزودن عضو جدید</span>
            </button>
        </header>

        @template.layout.school-scope(
            noSchoolMessage = "برای مدیریت اعضا، یک مدرسه را از فهرست بالای صفحه انتخاب کنید.",
            content = @`

                <div class="box" x-show="invite && !invite.emailSent">
                    <p class="mb-2">
                        ارسال ایمیل دعوت برای <strong x-text="invite && invite.fullName"></strong> ناموفق بود.
                        این لینک فعال‌سازی را برای او بفرستید:
                    </p>
                    <div class="field has-addons">
                        <div class="control is-expanded">
                            <input class="input" type="text" dir="ltr" readonly x-ref="inviteLink" :value="invite && invite.link">
                        </div>
                        <div class="control">
                            <button class="button" type="button" @click="copyInviteLink">کپی</button>
                        </div>
                    </div>
                </div>

                <div class="modal" id="invite-form" role="dialog" aria-modal="true" aria-labelledby="invite-title"
                     x-cloak :class="{ 'is-active': adding }" @keydown.escape.stop="closeAdd()"
                     @keydown.tab="window.ModalFocus.trap($event, $el)">
                    <div class="modal-background" @click="closeAdd()"></div>
                    <div class="modal-content box">
                        <h2 class="title is-6" id="invite-title">افزودن عضو جدید</h2>
                        <p class="notification is-danger" role="alert" x-show="addError" x-text="addError"></p>
                        <form @submit.prevent="addMember">
                            <div class="invite-fields">
                                <div class="control is-expanded">
                                    <label class="label" for="memberEmail">ایمیل</label>
                                    <input class="input" id="memberEmail" :disabled="submitting" x-ref="inviteEmail" type="email" dir="ltr" x-model="form.email" required>
                                </div>
                                <div class="control is-expanded">
                                    <label class="label" for="memberFullName">نام و نام خانوادگی</label>
                                    <input class="input" id="memberFullName" :disabled="submitting" type="text" x-model="form.fullName" required>
                                </div>
                                <div class="control">
                                    <label class="label" for="memberRole">نقش</label>
                                    <div class="select">
                                        <select id="memberRole" :disabled="submitting" x-model="form.roleCode">
                                            <template x-for="code in roleCodes" :key="code">
                                                <option :value="code" x-text="labelFor(code)"></option>
                                            </template>
                                        </select>
                                    </div>
                                </div>
                                <div class="buttons">
                                    <button class="button" type="button" :disabled="submitting" @click="closeAdd()">انصراف</button>
                                    <button class="button is-link" type="submit" :disabled="submitting" :class="{ 'is-loading': submitting }">
                                        افزودن
                                    </button>
                                </div>
                            </div>
                        </form>
                    </div>
                </div>

                <p role="status" x-show="loading && !members.length">در حال دریافت فهرست اعضا…</p>
                <button class="button is-light" type="button" x-show="!loading && error && !members.length"
                        @click="load()">دریافت دوبارهٔ فهرست</button>
                <template x-if="members.length > 0">
                    <div>
                        <div class="box people-filters">
                            <label class="label is-sr-only" for="memberSearch">جست‌وجو در اعضا</label>
                            <div class="control">
                                <input class="input" id="memberSearch" type="search" x-model="filterText"
                                       placeholder="جست‌وجوی نام، ایمیل یا نقش">
                            </div>
                            <div class="buttons are-small mb-0" role="group" aria-label="فیلتر نقش">
                                <button type="button" class="button" :aria-pressed="!roleFilter" @click="roleFilter = ''">همه نقش‌ها</button>
                                <template x-for="code in filterRoleCodes" :key="code">
                                    <button type="button" class="button" :aria-pressed="roleFilter === code" @click="roleFilter = code" x-text="labelFor(code)"></button>
                                </template>
                            </div>
                        </div>

                        <div class="box people-list table-container" tabindex="0" role="region" aria-label="فهرست اعضا">
                            <table class="table is-fullwidth is-vcentered" aria-label="اعضا و کادر مدرسه">
                                <thead>
                                    <tr>
                                        <th scope="col">نام و نام خانوادگی</th>
                                        <th scope="col">نقش سازمانی</th>
                                        <th scope="col">اطلاعات تماس</th>
                                        <th scope="col">وضعیت حساب</th>
                                        <th scope="col">فعال‌سازی عضویت</th>
                                        <th scope="col">عملیات</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <template x-for="member in visibleMembers()" :key="member.membershipId">
                                        <tr>
                                            <th scope="row"><span class="app-avatar" aria-hidden="true" x-text="member.fullName.charAt(0)"></span>
                                                <span x-text="member.fullName"></span></th>
                                            <td><span class="tag is-light" x-text="labelFor(member.roleCode)"></span></td>
                                            <td><bdi dir="ltr" x-text="member.email"></bdi></td>
                                            <td><span class="tag" :class="member.hasPassword ? 'is-success is-light' : 'is-warning'"
                                                      x-text="member.hasPassword ? 'حساب فعال است' : 'در انتظار فعال‌سازی'"></span></td>
                                            <td>
                                                <button class="button is-light" type="button" role="switch" :aria-checked="member.active"
                                                        :aria-label="'عضویت ' + member.fullName + '، ' + labelFor(member.roleCode)"
                                                        :disabled="toggling" @click="member.active ? askDeactivate(member, $el) : toggleActive(member)"
                                                        x-text="member.active ? 'عضویت فعال' : 'عضویت غیرفعال'"></button>
                                            </td>
                                            <td><button class="button is-light" type="button" @click="sendInvite(member)">ارسال دعوت‌نامه</button></td>
                                        </tr>
                                    </template>
                                </tbody>
                            </table>
                        </div>
                        <div class="mt-3" x-show="remainingCount() > 0">
                            <button class="button is-light" type="button" @click="showMore">
                                نمایش بیشتر (<span x-text="remainingLabel()"></span> مورد دیگر)
                            </button>
                        </div>
                        <p class="has-text-grey mt-3" x-show="visibleMembers().length === 0">
                            عضوی با این جست‌وجو پیدا نشد.
                        </p>
                    </div>
                </template>

                @template.layout.empty-state(
                    show = "!loading && !error && members.length === 0",
                    art = "people",
                    message = @`هنوز عضوی در این مدرسه ثبت نشده است.`)

                <%-- ------------------------------------------------ تأیید غیرفعال کردن عضو --%>
                <div class="modal" role="dialog" aria-modal="true" aria-labelledby="peopleConfirmTitle"
                     tabindex="-1" x-ref="confirmModal" :class="{ 'is-active': confirm }" x-cloak
                     @keydown.tab="window.ModalFocus.trap($event, $el)" @keydown.escape.stop="closeConfirm">
                    <div class="modal-background" @click="closeConfirm"></div>
                    <div class="modal-card">
                        <header class="modal-card-head">
                            <p class="modal-card-title" id="peopleConfirmTitle">تأیید غیرفعال کردن عضو</p>
                            <button class="delete" type="button" aria-label="بستن" @click="closeConfirm"></button>
                        </header>
                        <section class="modal-card-body">
                            <div class="notification is-danger" role="alert"
                                 x-show="confirm && confirm.error"><span class="app-notice">@template.layout.icon(name = "alert", size = 20)<span x-text="confirm ? confirm.error : ''"></span></span></div>
                            <p class="has-text-weight-semibold">
                                عضویت <span x-text="confirm ? confirm.member.fullName : ''"></span> در این مدرسه غیرفعال شود؟
                            </p>
                            <p class="has-text-grey is-size-7">
                                این عضو دسترسی خود را به مدرسه با این نقش از دست می‌دهد. حساب و اطلاعاتش باقی می‌ماند و می‌توانید عضویت او را دوباره فعال کنید.
                            </p>
                        </section>
                        <footer class="modal-card-foot">
                            <button class="button is-danger" type="button" id="peopleConfirmDeactivate"
                                    :class="{ 'is-loading': toggling }" @click="deactivate">غیرفعال کردن</button>
                            <button class="button" type="button" @click="closeConfirm">انصراف</button>
                        </footer>
                    </div>
                </div>
            `)
    </div>
</section>
`)
