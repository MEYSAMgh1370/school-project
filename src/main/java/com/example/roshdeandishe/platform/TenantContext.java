package com.example.roshdeandishe.platform;

/**
 * نگهدارنده‌ی Context چندمستأجری (Multi-Tenancy) در سطح Thread جاری.
 * <p>
 * مقدار {@code schoolId} توسط {@code TenantResolverFilter} از هدر {@code X-School-ID}
 * استخراج و در ابتدای پردازش هر Request مقداردهی می‌شود، و در پایان Request
 * (در یک finally block) حتماً باید پاک شود تا نشتی بین Threadهای استخر شده
 * (Thread Pool Leak) رخ ندهد.
 * <p>
 * در پردازش‌های Async (مثلاً Event Listenerهای {@code @Async}) باید مقدار
 * {@code schoolId} از payload رویداد بازخوانی و دوباره با {@link #set(Long)}
 * در Thread جدید قرار داده شود، چون ThreadLocal بین Threadها به اشتراک گذاشته نمی‌شود.
 */
public final class TenantContext {

    private static final ThreadLocal<Long> CURRENT_SCHOOL_ID = new ThreadLocal<>();

    private TenantContext() {
        // Utility class - جلوگیری از instantiate شدن
    }

    /**
     * مقداردهی شناسه مدرسه برای Thread جاری.
     */
    public static void set(Long schoolId) {
        CURRENT_SCHOOL_ID.set(schoolId);
    }

    /**
     * بازگرداندن شناسه مدرسه فعلی.
     *
     * @throws IllegalStateException اگر هیچ tenant context‌ای مقداردهی نشده باشد
     */
    public static Long get() {
        Long schoolId = CURRENT_SCHOOL_ID.get();
        if (schoolId == null) {
            throw new IllegalStateException(
                    "شناسهٔ مدرسه برای این درخواست در دسترس نیست. هدر X-School-ID ارسال نشده یا " +
                    "شناسهٔ مدرسه به پردازش پس‌زمینه منتقل نشده است."
            );
        }
        return schoolId;
    }

    /**
     * نسخه‌ی امن که در صورت نبود context، خطا نمی‌دهد و null برمی‌گرداند.
     * مناسب برای لاگ‌گیری یا کدهایی که Tenant اختیاری است.
     */
    public static Long getOrNull() {
        return CURRENT_SCHOOL_ID.get();
    }

    public static boolean isSet() {
        return CURRENT_SCHOOL_ID.get() != null;
    }

    /**
     * پاک‌سازی Context. حتماً باید در finally block فیلتر یا انتهای پردازش Async صدا زده شود.
     */
    public static void clear() {
        CURRENT_SCHOOL_ID.remove();
    }

    /**
     * محافظ ناهم‌خوانی هدر/مسیر: schoolId هدر X-School-ID (که permission
     * check بر اساس آن انجام می‌شود) باید با schoolId مسیر URL (که عملیات
     * واقعی روی آن اجرا می‌شود) یکی باشد - وگرنه permission روی یک مدرسه
     * چک می‌شود و mutation روی مدرسه‌ی دیگری اجرا می‌شود (یک کلاس باگ
     * امنیتی واقعی، نه فرضی). قبلاً این چک در سه کنترلر تکرار شده بود؛
     * طبق قاعده‌ی CLAUDE.md §5 با آمدن کنترلر چهارم (finance) به اینجا
     * منتقل شد.
     *
     * @throws IllegalStateException اگر هدر با مسیر مطابقت نداشته باشد
     */
    public static void requireMatches(Long schoolIdFromPath) {
        Long schoolIdFromHeader = get();
        if (!schoolIdFromHeader.equals(schoolIdFromPath)) {
            throw new IllegalStateException(
                    "شناسهٔ مدرسه در هدر X-School-ID (" + schoolIdFromHeader + ") با شناسهٔ مدرسه در نشانی درخواست (" +
                    schoolIdFromPath + ") مطابقت ندارد."
            );
        }
    }
}
