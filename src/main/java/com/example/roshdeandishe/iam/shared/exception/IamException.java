package com.example.roshdeandishe.iam.shared.exception;

public final class IamException extends RuntimeException {

    private final IamError error;

    public IamException(IamError error) {
        super(describe(error));
        this.error = error;
    }

    public IamError error() {
        return error;
    }

    private static String describe(IamError error) {
        return switch (error) {
            case IamError.ModuleNotEntitled e ->
                    "ماژول «" + e.moduleCode() + "» برای دسترسی درخواستی فعال نیست: " + e.reason();
            case IamError.ModuleNotFound e ->
                    "ماژول «" + e.moduleCode() + "» در سامانه تعریف نشده است.";
            case IamError.PermissionDenied e ->
                    "کاربر مجوز «" + e.permissionCode() + "» را برای این درخواست ندارد: " + e.reason();
            case IamError.PermissionNotFound e ->
                    "مجوز «" + e.permissionCode() + "» در سامانه تعریف نشده است.";
            case IamError.MembershipNotFound e ->
                    "کاربر " + e.userId() + " عضویتی در مدرسه " + e.schoolId() + " ندارد.";
            case IamError.MembershipIdNotFound e ->
                    "عضویتی با شناسه " + e.membershipId() + " یافت نشد.";
            case IamError.RoleNotFound e ->
                    "نقشی با کد «" + e.roleCode() + "» در سامانه تعریف نشده است.";
            case IamError.ModuleScopeMismatch e ->
                    "ماژول «" + e.moduleCode() + "» از نوع " + e.actualScope() +
                    " است. این عملیات به ماژولی از نوع " + e.expectedScope() + " نیاز دارد.";
            case IamError.UserNotFound e ->
                    "کاربر یافت نشد" + (e.userId() != null ? " (شناسه: " + e.userId() + ")" : ".");
            case IamError.InviteTokenNotFound e ->
                    "لینک فعال‌سازی حساب نامعتبر است.";
            case IamError.InviteTokenExpired e ->
                    "اعتبار لینک فعال‌سازی حساب تمام شده است.";
            case IamError.InviteTokenAlreadyRedeemed e ->
                    "از این لینک قبلاً برای فعال‌سازی حساب استفاده شده است.";
            case IamError.InvalidPassword e ->
                    "رمز عبور نامعتبر است: " + e.reason();
            case IamError.InvalidRegistration e ->
                    "اطلاعات ثبت‌نام نامعتبر است: " + e.reason();
            case IamError.EmailAlreadyRegistered e ->
                    "حسابی با ایمیل «" + e.email() + "» قبلاً ثبت شده است.";
            case IamError.InvalidPhoneNumber e ->
                    "شماره تلفن نامعتبر است: " + e.reason();
            case IamError.PhoneNumberAlreadyClaimed e ->
                    "شماره تلفن «" + e.phoneNumber() + "» قبلاً برای حساب دیگری ثبت شده است.";
            case IamError.InvalidCredentials e ->
                    "ورود ناموفق: " + e.reason();
            case IamError.InvalidRoleDefinition e ->
                    "تعریف نقش نامعتبر است: " + e.reason();
            case IamError.InvalidPermissionCode e ->
                    "مجوز «" + e.permissionCode() + "» در سامانه تعریف نشده است.";
            case IamError.RoleCodeAlreadyExists e ->
                    "کد نقش «" + e.code() + "» تکراری است.";
            case IamError.PhoneNotRegistered e ->
                    "حسابی با شماره تلفن «" + e.phoneNumber() + "» ثبت نشده است.";
            case IamError.OtpIncorrect e ->
                    "کد تأیید شمارهٔ «" + e.phoneNumber() + "» نادرست است.";
            case IamError.OtpExpired e ->
                    "کد تأیید شمارهٔ «" + e.phoneNumber() + "» صادر نشده است یا اعتبار آن تمام شده است.";
            case IamError.OtpDeliveryUnavailable e ->
                    "در حال حاضر نمی‌توان کد تأیید را به شمارهٔ «" + e.phoneNumber() + "» فرستاد.";
            case IamError.PasswordResetTokenInvalid e ->
                    "لینک بازیابی رمز عبور نامعتبر است یا منقضی شده است.";
        };
    }
}
