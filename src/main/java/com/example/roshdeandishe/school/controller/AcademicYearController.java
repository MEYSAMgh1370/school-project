package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.platform.TenantContext;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.AcademicYearId;
import com.example.roshdeandishe.school.SchoolFacade.AcademicYearInfo;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.dto.response.AcademicYearResponse;
import com.example.roshdeandishe.school.dto.response.AcademicYearSettingsResponse;
import com.example.roshdeandishe.school.dto.response.MyAcademicYearResponse;
import com.example.roshdeandishe.school.dto.request.SetAcademicYearRequest;
import com.example.roshdeandishe.school.dto.request.SetAutoPromotionRequest;
import com.example.roshdeandishe.school.shared.SchoolError;
import com.example.roshdeandishe.school.shared.SchoolException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * سال تحصیلی جاریِ مدرسه (openspec/changes/academic-year.md، فاز ۰).
 * <p>
 * دو دید، طبق تصمیم محصول: <b>هر عضو فعالِ مدرسه فقط سال جاری را می‌بیند</b>
 * (GET /api/me/..، بدون مجوزِ جداگانه، schoolId از path)؛ <b>مدیر</b> (مجوز
 * ACADEMIC_YEAR_MANAGE) فهرستِ همه‌ی سال‌ها را هم می‌بیند و سال جاری را از میان
 * آن‌ها انتخاب می‌کند (GET/PUT /api/admin/schools/{id}/academic-year). فهرست
 * سراسری است و خودِ برنامه هر سال آن را می‌سازد (AcademicYearProvisioner)؛ سال
 * تاریخ ندارد و شروع/پایانش همین انتخابِ مدیر است. هیچ داده‌ای با این انتخاب حذف یا
 * تغییر نمی‌کند.
 */
@RestController
public class AcademicYearController {

    private final SchoolFacade schoolFacade;
    private final IamFacade iamFacade;

    public AcademicYearController(SchoolFacade schoolFacade, IamFacade iamFacade) {
        this.schoolFacade = schoolFacade;
        this.iamFacade = iamFacade;
    }

    @GetMapping("/api/me/schools/{schoolId}/academic-year")
    public MyAcademicYearResponse myAcademicYear(@PathVariable Long schoolId) {
        // فقط عضو فعالِ همین مدرسه؛ بیگانه نباید بتواند تنظیمات مدرسه‌ی دیگری را
        // بخواند. findMembership فقط «اولین» عضویتِ کاربر در مدرسه را می‌دهد و هر
        // نقش عضویتِ جدا و مستقلاً قابل فعال/غیرفعال است - پس همه‌ی عضویت‌ها
        // بررسی می‌شوند: اگر هر کدام فعال باشد، کاربر عضو فعال است.
        IamFacade.UserId callerId = iamFacade.currentUserId();
        boolean activeMember = iamFacade.findMembershipsByUser(callerId).stream()
                .anyMatch(membership -> schoolId.equals(membership.schoolId()) && membership.active());
        if (!activeMember) {
            throw new IamException(new IamError.MembershipNotFound(callerId.value(), schoolId));
        }
        return new MyAcademicYearResponse(current(schoolId));
    }

    @GetMapping("/api/admin/schools/{schoolId}/academic-year")
    @RequiresPermission("ACADEMIC_YEAR_MANAGE")
    public AcademicYearSettingsResponse settings(@PathVariable Long schoolId) {
        TenantContext.requireMatches(schoolId);
        return settingsFor(schoolId);
    }

    @PutMapping("/api/admin/schools/{schoolId}/academic-year")
    @RequiresPermission("ACADEMIC_YEAR_MANAGE")
    public AcademicYearSettingsResponse setCurrentAcademicYear(
            @PathVariable Long schoolId, @RequestBody SetAcademicYearRequest request) {
        TenantContext.requireMatches(schoolId);
        if (request == null || request.academicYearId() == null) {
            throw new SchoolException(new SchoolError.AcademicYearNotFound(null));
        }
        AcademicYearId expected = request.expectedCurrentAcademicYearId() == null
                ? null : new AcademicYearId(request.expectedCurrentAcademicYearId());
        schoolFacade.setCurrentAcademicYear(
                new SchoolId(schoolId), new AcademicYearId(request.academicYearId()), expected);
        return settingsFor(schoolId);
    }

    /**
     * ارتقای خودکار روشن/خاموش (academic-year.md فاز ۳). فقط بر تعویض‌های بعدیِ سال اثر دارد؛ چیزی را
     * همین حالا ارتقا نمی‌دهد.
     */
    @PutMapping("/api/admin/schools/{schoolId}/academic-year/auto-promotion")
    @RequiresPermission("ACADEMIC_YEAR_MANAGE")
    public AcademicYearSettingsResponse setAutoPromotion(
            @PathVariable Long schoolId, @RequestBody SetAutoPromotionRequest request) {
        TenantContext.requireMatches(schoolId);
        if (request == null || request.enabled() == null) {
            throw new SchoolException(new SchoolError.InvalidSetting("مشخص کنید ارتقای خودکار دانش‌آموزان فعال باشد یا غیرفعال."));
        }
        schoolFacade.setAutoPromotion(new SchoolId(schoolId), request.enabled());
        return settingsFor(schoolId);
    }

    private AcademicYearResponse current(Long schoolId) {
        return schoolFacade.findCurrentAcademicYear(new SchoolId(schoolId))
                .map(AcademicYearController::toResponse)
                .orElse(null);
    }

    private AcademicYearSettingsResponse settingsFor(Long schoolId) {
        List<AcademicYearResponse> years = schoolFacade.listAcademicYears().stream()
                .map(AcademicYearController::toResponse)
                .toList();
        return new AcademicYearSettingsResponse(current(schoolId), years,
                schoolFacade.isAutoPromotion(new SchoolId(schoolId)));
    }

    private static AcademicYearResponse toResponse(AcademicYearInfo info) {
        return new AcademicYearResponse(info.id().value(), info.code(), info.startDate(), info.endDate());
    }
}
