package com.example.roshdeandishe.finance.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * نگاشت FinanceError به ProblemDetail - وقتی هزینه‌ها اضافه شدند تعداد
 * caseها از حد «چند مورد ساده» گذشت و طبق CLAUDE.md §6 (الگوی
 * IamProblemResolver) به یک @Component مستقلِ قابل unit-test بدون MVC
 * جدا شد؛ FinanceExceptionHandler حالا فقط routing است.
 * پسوندهای type به همان قرارداد kebab-case قبلی می‌مانند تا
 * classifyError سمت کلاینت (finance.js/expenses.js) بدون تغییر کار کند.
 */
@Component
public class FinanceProblemResolver {

    public ProblemDetail resolve(FinanceError error) {
        return switch (error) {
            case FinanceError.TuitionFeeNotSet e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "tuition-fee-not-set",
                    "شهریه تعریف نشده است",
                    "برای مدرسه‌ای با شناسهٔ " + e.schoolId() + " هنوز شهریه‌ای تعریف نشده است."
            );
            case FinanceError.InvalidAcademicYear e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-academic-year",
                    "سال تحصیلی نامعتبر است",
                    "سال تحصیلی «" + e.academicYear() + "» در فهرست سال‌ها نیست."
            );
            case FinanceError.UnattributedInvoicesExist e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "unattributed-invoices-exist",
                    "فاکتور بدون سال تحصیلی وجود دارد",
                    "پیش از صدور فاکتور، از بخش «سال تحصیلی» در «تنظیمات مدرسه» سال فاکتورهای قبلی را مشخص کنید تا فاکتور تکراری صادر نشود."
            );
            case FinanceError.AttributionConflict e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "attribution-conflict",
                    "ثبت اطلاعات مالی در این سال تحصیلی ممکن نیست",
                    e.reason()
            );
            case FinanceError.InvalidTuitionFee e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-tuition-fee",
                    "مبلغ شهریه نامعتبر است",
                    e.reason()
            );
            case FinanceError.InvoiceNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "invoice-not-found",
                    "فاکتور یافت نشد",
                    "فاکتوری با شناسه " + e.invoiceId() + " در این مدرسه وجود ندارد."
            );
            case FinanceError.InvalidPaymentAmount e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-payment-amount",
                    "مبلغ پرداخت نامعتبر است",
                    e.reason()
            );
            case FinanceError.PaymentExceedsBalance e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "payment-exceeds-balance",
                    "پرداخت از ماندهٔ فاکتور بیشتر است",
                    "ماندهٔ قابل پرداخت فاکتور " + e.invoiceId() + " برابر " + e.remaining() + " است."
            );
            case FinanceError.InvalidDiscount e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-discount",
                    "تخفیف نامعتبر است",
                    e.reason()
            );
            case FinanceError.DiscountExceedsBalance e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "discount-exceeds-balance",
                    "تخفیف از ماندهٔ فاکتور بیشتر است",
                    "حداکثر تخفیف قابل ثبت برای فاکتور " + e.invoiceId() + " برابر " + e.maxDiscount()
                            + " است؛ نمی‌توان برای مبلغ پرداخت‌شده تخفیف ثبت کرد."
            );
            case FinanceError.InvalidAuditFilter e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-audit-filter",
                    "فیلتر گزارش تغییرات نامعتبر است",
                    e.reason()
            );
            case FinanceError.InvalidFilter e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-filter",
                    "فیلتر فهرست نامعتبر است",
                    e.reason()
            );
            case FinanceError.InvalidSetting e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-setting",
                    "مقدار تنظیم نامعتبر است",
                    e.reason()
            );
            case FinanceError.InstallmentsNotEnabled e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "installments-not-enabled",
                    "تقسیط شهریه برای مدرسه فعال نیست",
                    "در بخش «مالی» صفحهٔ «تنظیمات مدرسه»، گزینهٔ تقسیط شهریه را فعال کنید."
            );
            case FinanceError.InvalidInstallments e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-installments",
                    "اقساط نامعتبر است",
                    e.reason()
            );
            case FinanceError.InstallmentsSumMismatch e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "installments-sum-mismatch",
                    "جمع مبلغ اقساط با ماندهٔ فاکتور برابر نیست",
                    "جمع مبلغ اقساط پرداخت‌نشده باید دقیقاً برابر " + e.expected() + " باشد."
            );
            case FinanceError.ExpenseNotFound e ->ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "expense-not-found",
                    "هزینه یافت نشد",
                    "هزینه‌ای با شناسه " + e.expenseId() + " در این مدرسه وجود ندارد."
            );
            case FinanceError.ExpenseCategoryNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "expense-category-not-found",
                    "دستهٔ هزینه یافت نشد",
                    "دسته‌ای با شناسه " + e.categoryId() + " در این مدرسه وجود ندارد."
            );
            case FinanceError.VendorNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "vendor-not-found",
                    "طرف حساب یافت نشد",
                    "طرف حسابی با شناسه " + e.vendorId() + " در این مدرسه وجود ندارد."
            );
            case FinanceError.InvalidExpense e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-expense",
                    "اطلاعات هزینه نامعتبر است",
                    e.reason()
            );
            case FinanceError.ExpenseNotEditable e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "expense-not-editable",
                    "هزینه قابل ویرایش نیست",
                    "هزینهٔ " + e.expenseId() + " در وضعیت " + e.status() +
                            " است. فقط هزینه‌ای که در وضعیت پیش‌نویس (DRAFT) باشد قابل ویرایش است."
            );
            case FinanceError.InvalidExpenseStatusTransition e -> ProblemDetailFactory.problem(
                    HttpStatus.CONFLICT, "invalid-expense-status-transition",
                    "تغییر وضعیت هزینه مجاز نیست",
                    "هزینهٔ " + e.expenseId() + " را نمی‌توان از وضعیت " + e.from() + " به " + e.to() + " تغییر داد."
            );
            case FinanceError.AttachmentNotFound e -> ProblemDetailFactory.problem(
                    HttpStatus.NOT_FOUND, "attachment-not-found",
                    "پیوست یافت نشد",
                    "پیوستی با شناسه " + e.attachmentId() + " برای این هزینه وجود ندارد."
            );
            case FinanceError.InvalidAttachment e -> ProblemDetailFactory.problem(
                    HttpStatus.BAD_REQUEST, "invalid-attachment",
                    "فایل پیوست نامعتبر است",
                    e.reason()
            );
        };
    }
}
