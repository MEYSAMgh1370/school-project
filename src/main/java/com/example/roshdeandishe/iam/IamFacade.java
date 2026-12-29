package com.example.roshdeandishe.iam;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * تنها نقطه‌ی ورود عمومی به ماژول IAM.
 * <p>
 * این Facade دو لایه‌ی متفاوت از کنترل دسترسی را پوشش می‌دهد:
 * 1) checkAccess: آیا ماژول برای مدرسه/کاربر فعال است؟ (سطح اشتراک)
 * 2) checkPermission: آیا نقش فعال این کاربر در این مدرسه، اجازه‌ی این
 *    عمل خاص را دارد؟ (سطح نقش/مجوز - دقیق‌تر از سطح ۱)
 * <p>
 * متدهای مدیریت Membership (findMembershipsBySchool, setMembershipActive)
 * دقیقاً همان قابلیتی هستند که اجازه می‌دهند یک مدرسه دسترسی یک دانش‌آموز
 * خاص را غیرفعال کند، بدون اینکه روی بقیه‌ی Membershipهای او اثر بگذارد.
 */
public interface IamFacade {

    UserId currentUserId();

    AccessDecision checkAccess(UserId userId, ModuleCode module, AccessContext context);

    /**
     * بررسی دقیق سطح Permission - مرحله‌ی بعد از checkAccess. مثال:
     * مدرسه ماژول FINANCE را خریده (checkAccess=Granted)، اما این کاربر
     * خاص نقشی ندارد که Permission "FINANCE_MANAGE" را شامل شود
     * (checkPermission=Denied).
     */
    AccessDecision checkPermission(UserId userId, PermissionCode permission, AccessContext context);

    /**
     * آیا این کاربر مدیر پلتفرم است (ردیف در iam.platform_admins)؟ فقط برای نمایش (ناوبار) -
     * اجرای واقعی همیشه از {@link #checkPermission} با {@link AccessContext.PlatformContext}
     * می‌گذرد. مدیر پلتفرم بودن هیچ مجوز مدرسه‌ای نمی‌دهد.
     */
    boolean isPlatformAdmin(UserId userId);

    /** Checks the current account status. A missing account is inactive. */
    boolean isUserActive(UserId userId);

    Optional<UserProfile> findUser(UserId userId);

    Map<Long, String> findUserNames(Collection<Long> userIds);

    /**
     * ثبت یک کاربر جدید (idempotent بر اساس email) - گام اول هر فرآیند
     * "ادمین یک معلم/دانش‌آموز جدید را به مدرسه اضافه می‌کند": قبل از اینکه
     * بتوان Membership ساخت، باید یک UserEntity برای آن ایمیل وجود داشته
     * باشد. اگر کاربری با همین ایمیل از قبل وجود داشته باشد (مثلاً همان
     * فرد قبلاً در مدرسه‌ی دیگری ثبت‌نام کرده)، همان UserId موجود
     * بازگردانده می‌شود - نه خطا و نه ردیف تکراری.
     */
    UserId findOrCreateUser(String email, String fullName);

    /**
     * ثبت‌نام عمومی (self-service): برخلاف {@link #findOrCreateUser} که برای
     * جریان‌های ادمین‌محور است و کاربرِ بدون رمز می‌سازد، این متد کاربری
     * می‌سازد که از همان ابتدا رمز عبور دارد و می‌تواند وارد شود. کاربر
     * تازه‌ثبت‌نام‌شده هیچ Membershipای ندارد - می‌تواند بعداً مدرسه بسازد
     * (و SCHOOL_ADMIN شود) یا به یک مدرسه دعوت شود.
     * <p>
     * نکته‌ی امنیتی: اگر ایمیل از قبل وجود داشته باشد - حتی به‌صورت حسابِ
     * دعوت‌شده‌ی فعال‌نشده (passwordHash=null) - ثبت‌نام رد می‌شود. تصاحب
     * چنین حسابی فقط از مسیر توکن دعوتِ ایمیل‌شده مجاز است (که مالکیت
     * ایمیل را اثبات می‌کند)، وگرنه هر کسی با دانستن ایمیلِ یک
     * دانش‌آموز/معلم موجود می‌توانست حساب او را تصاحب کند.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.InvalidRegistration اگر ایمیل/نام معتبر نباشد،
     * IamError.InvalidPassword اگر رمز عبور کوتاه‌تر از حد مجاز باشد، یا
     * IamError.EmailAlreadyRegistered اگر ایمیل از قبل ثبت شده باشد
     */
    UserId registerUser(String email, String fullName, String password);

    /**
     * نقش(های) کاربر در یک مدرسه‌ی خاص، شامل وضعیت فعال/غیرفعال هر Membership.
     * اگر کاربر چند نقش در همان مدرسه داشته باشد، اولین مورد بازگردانده می‌شود.
     */
    Optional<MembershipInfo> findMembership(UserId userId, Long schoolId);

    /**
     * همه‌ی Membershipهای یک مدرسه (شامل غیرفعال‌ها) - برای پنل مدیریت
     * مدرسه، جایی که ادمین می‌خواهد لیست کامل اعضا و وضعیت دسترسی‌شان را ببیند.
     */
    List<MembershipInfo> findMembershipsBySchool(Long schoolId);

    /**
     * همه‌ی Membershipهای یک کاربر در همه‌ی مدرسه‌ها (شامل غیرفعال‌ها) -
     * همان endpointی که Open Question 2 در CLAUDE.md پیش‌بینی کرده بود
     * («list my memberships» برای پیشخوان/سوییچر). خودِ UX سوییچ بین
     * مدرسه‌ها هنوز Open Question است؛ این متد فقط داده‌ی لازم را می‌دهد.
     */
    List<MembershipInfo> findMembershipsByUser(UserId userId);

    /**
     * کدِ نقش‌های <b>فعالِ</b> این کاربر در این مدرسه. نگهبانِ endpointهای خودسرویس ({@code /api/me/**})
     * که مجوز ندارند و فقط با هویتِ کاربر کار می‌کنند: ثبت‌نام، لینکِ ولی و خانه‌های برنامه با
     * غیرفعال‌شدنِ عضویت پاک نمی‌شوند، پس هر endpoint باید نقشِ فعالِ مناسبِ خودش را بخواهد
     * (دانش‌آموز برای داده‌ی خودش، ولی برای فرزندان، معلم برای ساعت‌های تدریس).
     */
    java.util.Set<String> findActiveRoleCodes(UserId userId, Long schoolId);

    /**
     * تخصیص یک نقش به یک کاربر در یک مدرسه‌ی خاص - یعنی همان عملیات
     * "ادمین، فلان معلم را با نقش TEACHER به مدرسه اضافه می‌کند". اگر همین
     * (user, school, role) از قبل وجود داشته باشد، آن Membership موجود
     * دوباره فعال می‌شود (idempotent) به‌جای ساخت ردیف تکراری.
     * <p>
     * PLATFORM_ADMIN قابل تخصیص نیست و همان RoleNotFound را می‌گیرد که یک کد
     * ناموجود می‌گیرد - همان قراردادی که listRoles با فیلتر کردنش اجرا
     * می‌کند: این نقش نباید در هیچ UI ای ظاهر شود و پاسخ هم نباید وجودش را
     * لو بدهد.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException
     * با IamError.RoleNotFound اگر roleCode معتبر نباشد یا PLATFORM_ADMIN باشد
     */
    Long createMembership(UserId userId, Long schoolId, String roleCode);

    /**
     * افزودن یک عضو به مدرسه در یک تراکنش: پیدا/ساخت کاربر و سپس تخصیص نقش.
     * همان ترکیبی که پنل مدیریت لازم دارد، ولی به‌صورت اتمیک.
     * <p>
     * دلیل وجودش (issue #80): اگر caller این دو گام را جدا صدا بزند و خودش
     * تراکنش نداشته باشد، {@link #findOrCreateUser} تراکنش خودش را commit
     * می‌کند و بعد شکستِ {@link #createMembership} فقط گام دوم را rollback
     * می‌کند - یک ردیف کاربرِ بی‌عضویت جا می‌ماند که دیگر نه می‌تواند
     * ثبت‌نام کند (EmailAlreadyRegistered) و نه دعوت‌نامه بگیرد (دعوت
     * Membership لازم دارد). اینجا هر دو گام زیر یک تراکنش‌اند، پس ردشدن
     * roleCode کاربر تازه‌ساخته را هم برمی‌گرداند.
     * <p>
     * دقیقاً همان Membershipای برمی‌گردد که ساخته/فعال شد - نه «اولین
     * Membership این کاربر در این مدرسه» که {@link #findMembership} می‌دهد
     * و برای کاربرِ چندنقشی می‌تواند ردیف دیگری باشد.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException
     * با همان خطاهای {@link #createMembership} - از جمله IamError.RoleNotFound
     * اگر roleCode معتبر نباشد یا PLATFORM_ADMIN باشد
     */
    MembershipInfo addMember(String email, String fullName, Long schoolId, String roleCode);

    InvitedMember addMemberWithInvite(String email, String fullName, Long schoolId, String roleCode);

    record InvitedMember(MembershipInfo membership, Optional<InviteIssued> invitation) {}

    /**
     * فعال/غیرفعال کردن یک Membership خاص با شناسه‌ی آن، در محدوده‌ی همان
     * مدرسه. این دقیقاً همان
     * عملیاتی است که "مدرسه می‌خواهد دسترسی یک دانش‌آموز خاص را غیرفعال
     * کند" را پیاده می‌کند - فقط همین یک ردیف (User+School+Role) تغییر
     * می‌کند، نه کل حساب کاربری.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.MembershipIdNotFound اگر چنین Membershipای وجود نداشته باشد
     */
    void setMembershipActive(Long schoolId, Long membershipId, boolean active);

    /**
     * صدور یک توکن دعوت (فعال‌سازی حساب) برای کاربر پشت این Membership، در
     * محدوده‌ی همان مدرسه.
     * اگر کاربر از قبل passwordHash دارد (یعنی قبلاً فعال شده)، هیچ کاری
     * انجام نمی‌شود و Optional.empty() برگردانده می‌شود - این حالت خطا
     * نیست، بلکه یک no-op idempotent است. اگر یک توکن معتبر و redeem-نشده
     * از قبل برای این کاربر وجود داشته باشد، همان دوباره برگردانده می‌شود.
     * <p>
     * پس از صدور (یا استفاده‌ی مجدد از توکن موجود)، لینک فعال‌سازی به ایمیل
     * کاربر فرستاده می‌شود - یعنی صدور مجدد، همان «ارسال دوباره‌ی ایمیل
     * دعوت» است. ارسال best-effort است: اگر شکست بخورد، توکن همچنان
     * برگردانده می‌شود و {@code emailSent=false} به ادمین می‌گوید که باید
     * لینک را دستی تحویل دهد.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.MembershipIdNotFound اگر چنین Membershipای وجود نداشته باشد
     */
    Optional<InviteIssued> issueInviteToken(Long schoolId, Long membershipId);

    /**
     * تکمیل فرآیند فعال‌سازی حساب: توکن را معتبر می‌سنجد و در صورت موفقیت
     * passwordHash کاربر را با رمز عبور تازه تنظیم می‌کند. ایمیلِ حسابِ فعال‌شده را برمی‌گرداند
     * (صفحه‌ی فعال‌سازی با آن و همان رمز کاربر را وارد می‌کند؛ توکنِ دعوت اثباتِ مالکیتِ ایمیل است).
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.InviteTokenNotFound اگر توکن وجود نداشته باشد،
     * IamError.InviteTokenAlreadyRedeemed اگر قبلاً استفاده شده باشد،
     * IamError.InviteTokenExpired اگر منقضی شده باشد، یا
     * IamError.InvalidPassword اگر رمز عبور تازه معتبر نباشد
     */
    String redeemInviteToken(String token, String newPassword);

    /**
     * وضعیتِ یک توکنِ دعوت و، فقط برای توکنِ معتبر، این‌که به چه حسابی و در کدام مدرسه با چه نقشی دعوت شده‌ایم
     * (صفحه‌ی فعال‌سازی). هیچ‌وقت exception نمی‌دهد؛ توکنِ ناشناخته/مصرف‌شده/منقضی فقط وضعیتش را برمی‌گرداند و
     * هیچ داده‌ی حسابی را نه.
     */
    InviteLookup describeInvite(String token);

    /**
     * به کاربری که از قبل حساب فعال (دارای رمز) دارد خبر می‌دهد که به مدرسه‌ای اضافه شده؛ ایمیلِ best-effort.
     * برای کاربرِ بدونِ رمز (او دعوت‌نامه‌ی فعال‌سازی می‌گیرد) یا عضویتِ ناموجود {@code false} و بدونِ ارسال.
     *
     * @return true فقط اگر ایمیل تحویل SMTP شد
     */
    boolean notifyAddedToSchool(Long schoolId, Long membershipId);


    enum InviteState { VALID, USED, EXPIRED, UNKNOWN }

    /** @param schoolName تهی اگر نامِ مدرسه در دسترس نیست */
    record InviteMembershipInfo(String schoolName, String roleLabel) {
    }

    record InviteLookup(InviteState state, String email, String fullName, List<InviteMembershipInfo> memberships) {

        public static InviteLookup of(InviteState state) {
            return new InviteLookup(state, null, null, List.of());
        }

        public boolean valid() {
            return state == InviteState.VALID;
        }
    }


    /**
     * فعال یا غیرفعال کردن اشتراک یک مدرسه برای یک ماژول SCHOOL-scoped
     * (مثلاً ادمین پلتفرم، ماژول FINANCE را برای مدرسه‌ی X فعال می‌کند).
     * اگر ردیف Entitlement ای از قبل برای این (schoolId, moduleCode) وجود
     * داشته باشد، فقط active آن به‌روزرسانی می‌شود (idempotent).
     * <p>
     * توجه: این متد عمداً فقط برای ماژول‌های SCHOOL-scoped کار می‌کند.
     * تلاش برای استفاده از آن روی یک ماژول USER-scoped یا PLATFORM-scoped
     * با IamError.ModuleScopeMismatch رد می‌شود - آن دو نوع entitlement
     * مسیر متفاوتی دارند (فعلاً متد معادل برای UserEntitlement ساخته
     * نشده، چون هیچ جریان B2C ای هنوز آن را لازم ندارد).
     */
    void setSchoolEntitlement(Long schoolId, ModuleCode module, boolean active);

    /**
     * فعال‌کردنِ یک ماژول SCHOOL-scoped برای مدرسه <b>فقط اگر هیچ ردیف entitlementی ندارد</b>؛
     * ردیفِ موجود، حتی غیرفعال‌شده، دست نمی‌خورد (برخلاف {@link #setSchoolEntitlement} که
     * همیشه {@code active} را می‌نویسد). برای backfillِ مدرسه‌های موجود هنگام رایگان‌شدنِ یک
     * ماژولِ تازه (حضور و غیاب، openspec/changes/attendance.md تصمیم ۶): مدیری که عمداً ماژول
     * را خاموش کرده با ریستارتِ بعدی دوباره روشن نمی‌شود. idempotent؛ {@code true} یعنی ردیف
     * همین الان ساخته شد.
     */
    boolean ensureSchoolEntitlement(Long schoolId, ModuleCode module);

    /**
     * اعطای بسته‌ی رایگان ماژول‌ها به یک مدرسه‌ی تازه‌ساخته - تصمیم صریح
     * محصول (CLAUDE.md §11 Q10، حل‌شده 2026-07-20): ACADEMIC و FINANCE
     * (و از 2026-10-05 ATTENDANCE) رایگان‌اند و در همان لحظه‌ی ساخت خودسرویسی مدرسه فعال می‌شوند؛
     * CURRICULUM/STUDY_PLANNER/EXAM پولی‌اند و تا وقتی billing واقعی ساخته
     * نشده فقط از طریق همین facade (setSchoolEntitlement، بدون REST -
     * CLAUDE.md §10) قابل اعطا هستند.
     * <p>
     * فهرست ماژول‌های رایگان اینجا در iam نگه داشته می‌شود (مالک مفهوم
     * Entitlement)، نه در school - وقتی billing واقعی برسد فقط همین یک
     * نقطه باید عوض شود. idempotent (روی setSchoolEntitlement سوار است).
     */
    void grantFreeTierEntitlements(Long schoolId);

    /**
     * پیدا کردن کاربر بر اساس شماره تلفن - مسیر اصلی «اتصال دوباره»ی ربات
     * بله: کاربری که قبلاً شماره‌اش را (وقتی با سشن معتبر وارد بود) ثبت
     * کرده، دفعه‌ی بعد فقط با اشتراک‌گذاری مخاطب در بله شناسایی می‌شود.
     * ارقام فارسی/عربی و فاصله‌ی ابتدا/انتها در مرز IAM به فرم canonical
     * ASCII تبدیل می‌شوند و موبایلِ ایرانی (مثلاً 989… که بله می‌فرستد) به
     * 09XXXXXXXXX؛ همان قاعده‌ی {@link #setPhoneNumber}.
     */
    Optional<UserProfile> findUserByPhoneNumber(String phoneNumber);

    /**
     * ثبت/به‌روزرسانی شماره تلفن کاربر فعلی. عمداً هیچ مسیر ورود جدیدی باز
     * نمی‌کند - این متد فقط برای کاربری صدا زده می‌شود که از قبل با سشن
     * معتبر وارد شده (مثلاً از طریق {@code PUT /api/me/phone})؛ شماره تلفن
     * صرفاً یک کانال ارتباطی اضافه به همان حساب است، نه یک راه جدید برای
     * اثبات هویت. Idempotent برای همان کاربر است. قبل از اعتبارسنجی، بررسی
     * یکتایی و ذخیره، ارقام فارسی/عربی به ASCII تبدیل و فاصله‌ی دو سر حذف
     * می‌شود، و هر شکلِ موبایلِ ایرانی (09…، 9…، 989…، +989…، 00989…) به
     * 09XXXXXXXXX درمی‌آید؛ داده‌ی قدیمی با Flyway V3، V4 و V32 به همین فرم
     * منتقل شده است.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.InvalidPhoneNumber اگر فرمت شماره نامعتبر باشد، یا
     * IamError.PhoneNumberAlreadyClaimed اگر همین شماره قبلاً برای کاربر
     * دیگری ثبت شده باشد
     */
    void setPhoneNumber(UserId userId, String phoneNumber);

    /**
     * فهرست کامل Permissionهای ثابت سیستم - برای ساخت چک‌لیستِ صفحه‌ی
     * ساخت نقش سفارشی (یک مدرسه فقط می‌تواند از میان همین مجموعه انتخاب
     * کند، نه اینکه کد Permission تازه‌ای اختراع کند - وگرنه گرنت کردنش
     * عملاً هیچ @RequiresPermission ای را کنترل نمی‌کند).
     */
    List<PermissionInfo> listPermissions();

    /**
     * همه‌ی نقش‌های قابل‌مشاهده برای یک مدرسه: نقش‌های سیستمی (schoolId=null
     * در PermissionInfo، ثابت برای همه‌ی مدرسه‌ها) + نقش‌های سفارشیِ خودِ
     * همین مدرسه. PLATFORM_ADMIN عمداً حذف می‌شود - مسیر بررسی مجوز ندارد
     * (CLAUDE.md §7 مورد ۱) و نباید در هیچ UI ای ظاهر شود (همان قرارداد
     * web.RoleLabels).
     */
    List<RoleInfo> listRoles(Long schoolId);

    /**
     * Permissionهای هر یک از نقش‌های داده‌شده (سیستمی یا سفارشیِ همین مدرسه) با چند query ثابت
     * - برای ناوبار که روی هر صفحه می‌سازدش و نباید به‌ازای هر نقش/Permission query بزند
     * ({@link #listRoles} چنین می‌کند). کدِ ناشناخته و PLATFORM_ADMIN در نتیجه نیست.
     */
    java.util.Map<String, List<String>> findPermissionCodesByRole(Long schoolId,
                                                                  java.util.Collection<String> roleCodes);

    /**
     * عنوانِ نمایشیِ نقش‌های <b>سفارشیِ</b> همین مدرسه (کدِ نقش ← عنوان) با یک query - برای UIهایی که فقط
     * کدِ نقش را دارند (سوییچر نقشِ ناوبار). نقش‌های سیستمی در نتیجه نیستند (برچسب فارسی‌شان ثابت و
     * سمت وب است)؛ کدِ ناشناخته و PLATFORM_ADMIN هم نیست.
     */
    java.util.Map<String, String> findCustomRoleDisplayNames(Long schoolId, java.util.Collection<String> roleCodes);

    /**
     * ساخت یک نقش سفارشی برای یک مدرسه‌ی خاص - حل‌کننده‌ی Open Question 3
     * در CLAUDE.md، با سه تصمیم صریح (۲۰۲۶-۰۷-۱۳): (۱) نقش سفارشی فقط برای
     * همین مدرسه قابل‌مشاهده/تخصیص است، نه سراسری - دو مدرسه‌ی مختلف
     * می‌توانند بدون تداخل هر دو یک کدِ یکسان بسازند؛ (۲) permissionCodes
     * فقط می‌تواند از میان Permissionهای موجود سیستم انتخاب شود، نه کدهای
     * تازه‌اختراع‌شده؛ (۳) نقش‌های سیستمی (SCHOOL_ADMIN و بقیه) از این مسیر
     * قابل‌ویرایش نیستند - این متد فقط نقش تازه می‌سازد.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.InvalidRoleDefinition اگر code/displayName نامعتبر باشد یا
     * permissionCodes خالی باشد، IamError.RoleCodeAlreadyExists اگر code با
     * یک نقش سیستمی یا نقش سفارشیِ همین مدرسه تداخل داشته باشد، یا
     * IamError.InvalidPermissionCode اگر یکی از permissionCodes در سیستم
     * تعریف نشده باشد
     */
    RoleInfo createCustomRole(Long schoolId, String code, String displayName, List<String> permissionCodes);

    /**
     * درخواست یک کد تأیید پیامکی برای شماره‌ی از قبل ثبت‌شده - فاکتور دوم
     * ورود، نه یک مسیر ثبت‌نام جدید. عمداً هیچ کاربری با این متد ساخته
     * نمی‌شود؛ شماره تلفن فقط از طریق {@link #setPhoneNumber} (با سشن معتبر)
     * قابل ثبت است - همان مرز امنیتی‌ای که آن متد از قبل دارد.
     * شماره پیش از lookup با همان canonicalization نرمال می‌شود.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.PhoneNotRegistered اگر هیچ کاربری با این شماره ثبت نشده باشد
     */
    void requestOtp(String phoneNumber);

    /**
     * آیا همین حالا ارسال کد پیامکی ممکن است؟ صفحه‌ی ورود فقط در این صورت تبِ «کد پیامکی» را نشان می‌دهد.
     * {@link #requestOtp} در هر حال خودش fail-closed است؛ این فقط برای نمایش است، نه مرزِ امنیتی.
     */
    boolean isOtpDeliveryAvailable();

    /**
     * درخواست لینکِ بازیابی رمز با ایمیل (password-reset-by-email.md). <b>هرگز</b> نشان نمی‌دهد حسابی با این
     * ایمیل هست یا ایمیلی فرستاده شد: برای کاربرِ ناشناخته، بدونِ رمز، معلق، یا داخلِ مهلتِ بینِ دو درخواست
     * بی‌صدا برمی‌گردد و هرگز exception نمی‌دهد. فقط یک توکنِ قابل‌استفاده برای هر کاربر می‌ماند.
     */
    void requestPasswordReset(String email);

    /**
     * تعیین رمزِ تازه با توکنِ ایمیل‌شده. توکن یک‌بارمصرف است؛ پس از موفقیت همه‌ی توکن‌های بازیابیِ کاربر
     * باطل و نشست‌های وبِ او بسته می‌شود (کاربر خودکار وارد نمی‌شود). رمزِ کوتاه توکن را مصرف نمی‌کند.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.PasswordResetTokenInvalid (ناشناخته/استفاده‌شده/منقضی/جایگزین‌شده، همه یک خطا) یا
     * IamError.InvalidPassword
     */
    void confirmPasswordReset(String token, String newPassword);

    /**
     * آیا اپراتور اعلام کرده ایمیل واقعاً ارسال می‌شود ({@code roshdeandishe.mail.delivery-available})؟ صفحه‌ی
     * ورود فقط در این صورت لینکِ بازیابی را نشان می‌دهد؛ فقط برای نمایش است، نه مرزِ امنیتی.
     */
    boolean isPasswordResetAvailable();

    /**
     * اعتبارسنجی کد تأیید پیامکی. فقط آخرین کدِ مصرف‌نشده‌ی کاربر بررسی
     * می‌شود (رجوع به VerificationCodeRepository) - درخواست یک کد تازه،
     * کدهای قبلی را عملاً بی‌اثر می‌کند. این متد فقط دامنه را اعتبارسنجی و
     * کد را مصرف‌شده علامت می‌زند؛ برقراری Authentication/Session یا صدور
     * JWT برعهده‌ی caller است (همان تفکیکی که AuthController.login/authenticate
     * از قبل بین اعتبارسنجی credential و برقراری session دارد) - این Facade
     * از SecurityContext/HttpSession چیزی نمی‌داند.
     *
     * @throws com.example.roshdeandishe.iam.shared.exception.IamException با
     * IamError.PhoneNotRegistered اگر هیچ کاربری با این شماره ثبت نشده باشد،
     * IamError.OtpExpired اگر کد فعالی برای این کاربر وجود نداشته باشد یا
     * منقضی شده باشد، یا IamError.OtpIncorrect اگر کد وارد‌شده نادرست باشد
     */
    UserProfile verifyOtp(String phoneNumber, String code);

    record UserId(Long value) {
    }

    record ModuleCode(String value) {
    }

    record PermissionCode(String value) {
    }

    record UserProfile(UserId id, String email, String fullName, String phoneNumber) {
    }

    record MembershipInfo(
            Long membershipId,
            UserId userId,
            String email,
            String fullName,
            Long schoolId,
            String roleCode,
            boolean active,
            boolean hasPassword
    ) {
    }

    record InviteIssued(String token, boolean emailSent) {
    }

    record PermissionInfo(Long id, String code, String displayName) {
    }

    record RoleInfo(Long id, String code, String displayName, Long schoolId, List<String> permissionCodes) {
    }
}
