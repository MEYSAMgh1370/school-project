package com.example.roshdeandishe.iam.shared.exception;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

@Component
public class IamProblemResolver {

    public ProblemDetail resolve(IamError error) {
        return switch (error) {
            case IamError.ModuleNotEntitled e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "module-not-entitled",
                    "ماژول فعال نیست", e.reason()
            );
            case IamError.ModuleNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.INTERNAL_SERVER_ERROR, "module-not-found",
                    "ماژول تعریف نشده است",
                    "ماژول «" + e.moduleCode() + "» در سامانه تعریف نشده است."
            );
            case IamError.PermissionDenied e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "permission-denied",
                    "دسترسی کافی نیست", e.reason()
            );
            case IamError.PermissionNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.INTERNAL_SERVER_ERROR, "permission-not-found",
                    "مجوز تعریف نشده است",
                    "مجوز «" + e.permissionCode() + "» در سامانه تعریف نشده است."
            );
            case IamError.MembershipNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.FORBIDDEN, "membership-not-found",
                    "عضویت یافت نشد",
                    "کاربر " + e.userId() + " عضویتی در مدرسه " + e.schoolId() + " ندارد."
            );
            case IamError.MembershipIdNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "membership-id-not-found",
                    "عضویت یافت نشد",
                    "عضویتی با شناسه " + e.membershipId() + " یافت نشد."
            );
            case IamError.RoleNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "role-not-found",
                    "نقش نامعتبر",
                    "نقشی با کد «" + e.roleCode() + "» در سامانه تعریف نشده است."
            );
            case IamError.ModuleScopeMismatch e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "module-scope-mismatch",
                    "نوع ماژول نامعتبر",
                    "ماژول «" + e.moduleCode() + "» از نوع " + e.actualScope() +
                    " است. این عملیات به ماژولی از نوع " + e.expectedScope() + " نیاز دارد."
            );
            case IamError.UserNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.UNAUTHORIZED, "user-not-found",
                    "کاربر یافت نشد",
                    "حساب کاربری مرتبط با این درخواست یافت نشد."
            );
            case IamError.InviteTokenNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "invite-token-not-found",
                    "لینک فعال‌سازی نامعتبر است",
                    "لینک فعال‌سازی حساب نامعتبر است."
            );
            case IamError.InviteTokenExpired e -> ProblemDetailFactory.problem(
                    HttpStatus.GONE, "invite-token-expired",
                    "اعتبار لینک فعال‌سازی تمام شده است",
                    "اعتبار لینک فعال‌سازی حساب تمام شده است. از مدیر مدرسه بخواهید دعوت‌نامهٔ جدیدی برایتان بفرستد."
            );
            case IamError.InviteTokenAlreadyRedeemed e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "invite-token-already-redeemed",
                    "از لینک فعال‌سازی قبلاً استفاده شده است",
                    "این لینک قبلاً برای فعال‌سازی حساب استفاده شده است."
            );
            case IamError.InvalidPassword e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-password",
                    "رمز عبور نامعتبر",
                    e.reason()
            );
            case IamError.InvalidRegistration e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-registration",
                    "اطلاعات ثبت‌نام نامعتبر",
                    e.reason()
            );
            case IamError.EmailAlreadyRegistered e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "email-already-registered",
                    "ایمیل قبلاً ثبت شده است",
                    "حسابی با ایمیل «" + e.email() + "» قبلاً ثبت شده است. اگر این حساب شماست، " +
                    "وارد شوید. اگر حساب را هنوز فعال نکرده‌اید، لینک فعال‌سازی در دعوت‌نامه را باز کنید."
            );
            case IamError.InvalidPhoneNumber e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-phone-number",
                    "شماره تلفن نامعتبر", e.reason()
            );
            case IamError.PhoneNumberAlreadyClaimed e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "phone-number-already-claimed",
                    "شماره تلفن قبلاً ثبت شده",
                    "شماره تلفن «" + e.phoneNumber() + "» قبلاً برای حساب دیگری ثبت شده است."
            );
            case IamError.InvalidCredentials e -> ProblemDetailFactory.problem(
                    HttpStatus.UNAUTHORIZED, "invalid-credentials",
                    "ورود ناموفق", e.reason()
            );
            case IamError.InvalidRoleDefinition e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-role-definition",
                    "تعریف نقش نامعتبر", e.reason()
            );
            case IamError.InvalidPermissionCode e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-permission-code",
                    "مجوز نامعتبر است",
                    "مجوز «" + e.permissionCode() + "» در سامانه تعریف نشده است."
            );
            case IamError.RoleCodeAlreadyExists e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "role-code-already-exists",
                    "کد نقش تکراری است",
                    "کد «" + e.code() + "» قبلاً برای یکی از نقش‌های سامانه یا این مدرسه ثبت شده است."
            );
            case IamError.PhoneNotRegistered e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "phone-not-registered",
                    "شماره تلفن ثبت نشده است",
                    "حسابی با شمارهٔ «" + e.phoneNumber() + "» ثبت نشده است. با حساب " +
                    "فعال خود وارد شوید و شماره را در بخش «شماره تلفن» پیشخوان ذخیره کنید."
            );
            case IamError.OtpIncorrect e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "otp-incorrect",
                    "کد تأیید نادرست",
                    "کد واردشده نادرست است."
            );
            case IamError.OtpExpired e -> ProblemDetailFactory.problem(
                    HttpStatus.GONE, "otp-expired",
                    "کد تأیید معتبر نیست",
                    "کد تأیید صادر نشده است یا اعتبار آن تمام شده است. «تغییر شماره یا درخواست کد جدید» را انتخاب کنید."
            );
            case IamError.OtpDeliveryUnavailable e -> ProblemDetailFactory.problem(
                    HttpStatus.SERVICE_UNAVAILABLE, "otp-delivery-unavailable",
                    "ارسال کد تأیید ممکن نیست",
                    "در حال حاضر سرویس ارسال پیامک در دسترس نیست. بعداً دوباره تلاش کنید."
            );
            case IamError.PasswordResetTokenInvalid e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "password-reset-token-invalid",
                    "لینک بازیابی نامعتبر است",
                    "لینک بازیابی رمز عبور نامعتبر است یا اعتبار آن تمام شده است. دوباره درخواست بازیابی رمز عبور بدهید."
            );
        };
    }
}
