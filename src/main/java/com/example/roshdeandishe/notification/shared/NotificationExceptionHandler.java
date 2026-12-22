package com.example.roshdeandishe.notification.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * همان الگوی AttendanceExceptionHandler: {@code @Order(0)} و نام Bean صریح از طریق
 * {@code @Component("...")}. نگاشت خطا به ProblemDetail هم در همین کلاس است (متنِ فارسی).
 */
@RestControllerAdvice
@Component("notificationExceptionHandler")
@Order(0)
public class NotificationExceptionHandler {

    @ExceptionHandler(NotificationException.class)
    public ProblemDetail handleNotificationException(NotificationException ex) {
        return resolve(ex.error());
    }

    static ProblemDetail resolve(NotificationError error) {
        return switch (error) {
            case NotificationError.InvalidInboxPage e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-notification-page",
                    "صفحهٔ اعلان‌ها نامعتبر است", "شماره یا اندازهٔ صفحه را بررسی کنید."
            );
            case NotificationError.InboxItemNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "notification-not-found",
                    "اعلان در دسترس نیست", "فهرست اعلان‌ها را دوباره بارگذاری کنید."
            );
            case NotificationError.BotTokenInvalid e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "bale-bot-token-invalid",
                    "توکن ربات نامعتبر است",
                    "بله توکن واردشده را نپذیرفت. توکن را دوباره از BotFather کپی و در کادر «توکن ربات» وارد کنید."
            );
            case NotificationError.BotAlreadyRegistered e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "bale-bot-already-registered",
                    "این ربات قبلاً ثبت شده است",
                    "این ربات برای مدرسهٔ دیگری ثبت شده است. برای این مدرسه ربات جداگانه‌ای در بله بسازید."
            );
            case NotificationError.BaleUnavailable e -> ProblemDetailFactory.problem(
                    HttpStatus.SERVICE_UNAVAILABLE, "bale-unavailable",
                    "بله در دسترس نیست",
                    "ارتباط با بله برقرار نشد. کمی بعد دوباره تلاش کنید."
            );
            case NotificationError.BotEncryptionUnavailable e -> ProblemDetailFactory.problem(
                    HttpStatus.SERVICE_UNAVAILABLE, "bale-bot-encryption-unavailable",
                    "ثبت ربات در دسترس نیست",
                    "سامانه برای ثبت ربات آماده نیست. با پشتیبانی تماس بگیرید."
            );
            case NotificationError.TooManyAttempts e -> ProblemDetailFactory.problem(
                    HttpStatus.TOO_MANY_REQUESTS, "bale-bot-too-many-attempts",
                    "به حد مجاز تلاش برای ثبت ربات رسیده‌اید",
                    "در هر ساعت حداکثر ۱۰ بار می‌توانید برای ثبت ربات تلاش کنید. کمی بعد دوباره تلاش کنید."
            );
            case NotificationError.SchoolBotNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "school-bot-not-found",
                    "رباتی ثبت نشده است",
                    "برای مدرسهٔ " + e.schoolId() + " رباتی ثبت نشده است."
            );
        };
    }
}
