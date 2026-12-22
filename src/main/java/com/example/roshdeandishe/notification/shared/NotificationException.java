package com.example.roshdeandishe.notification.shared;

public final class NotificationException extends RuntimeException {

    private final NotificationError error;

    public NotificationException(NotificationError error) {
        super(describe(error));
        this.error = error;
    }

    public NotificationError error() {
        return error;
    }

    private static String describe(NotificationError error) {
        return switch (error) {
            case NotificationError.InvalidInboxPage e -> "صفحهٔ اعلان‌ها نامعتبر است.";
            case NotificationError.InboxItemNotFound e -> "اعلان در دسترس نیست.";
            case NotificationError.BotTokenInvalid e -> "توکن ربات نامعتبر است.";
            case NotificationError.BotAlreadyRegistered e -> "این ربات برای مدرسهٔ دیگری ثبت شده است.";
            case NotificationError.BaleUnavailable e -> "ارتباط با بله برقرار نشد.";
            case NotificationError.BotEncryptionUnavailable e -> "در حال حاضر امکان ثبت ربات وجود ندارد.";
            case NotificationError.TooManyAttempts e -> "تعداد تلاش‌ها بیش از حد مجاز است.";
            case NotificationError.SchoolBotNotFound e -> "برای مدرسهٔ " + e.schoolId() + " رباتی ثبت نشده است.";
        };
    }
}
