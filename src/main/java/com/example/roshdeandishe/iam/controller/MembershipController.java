package com.example.roshdeandishe.iam.controller;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.MembershipInfo;
import com.example.roshdeandishe.iam.dto.request.CreateMembershipRequest;
import com.example.roshdeandishe.iam.dto.response.InviteTokenResponse;
import com.example.roshdeandishe.iam.dto.response.MemberInvitationResponse;
import com.example.roshdeandishe.iam.dto.response.MemberNameResponse;
import com.example.roshdeandishe.iam.dto.response.AddedMembershipResponse;
import com.example.roshdeandishe.iam.dto.response.MembershipResponse;
import com.example.roshdeandishe.iam.dto.request.SetActiveRequest;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/**
 * مدیریت عضویت‌های یک مدرسه‌ی مشخص - همان قابلیتی که "ادمین یک معلم جدید
 * را با نقش TEACHER اضافه می‌کند" یا "دسترسی یک دانش‌آموز خاص را غیرفعال
 * می‌کند" را پیاده می‌کند.
 * <p>
 * ⚠️ نکته‌ی مهم: {@code @RequiresPermission} بر اساس {@link TenantContext}
 * (که از هدر X-School-ID پر می‌شود) بررسی می‌کند، نه بر اساس {schoolId}
 * موجود در path. اگر این دو با هم مطابقت نداشته باشند (مثلاً کلاینت هدر
 * را برای مدرسه‌ی ۵ فرستاده اما در path مدرسه‌ی ۷ را صدا زده)، permission
 * check ممکن است با schoolId اشتباهی انجام شود در حالی که عملیات واقعی
 * روی schoolId دیگری اجرا می‌شود - یک مسیر امنیتی خطرناک. به همین دلیل هر
 * متد این کنترلر صریحاً این دو را با هم مقایسه می‌کند و در صورت
 * ناهم‌خوانی، درخواست را رد می‌کند.
 */
@RestController
@RequestMapping("/api/admin/schools/{schoolId}/memberships")
public class MembershipController {

    private final IamFacade iamFacade;

    public MembershipController(IamFacade iamFacade) {
        this.iamFacade = iamFacade;
    }

    @PostMapping
    @RequiresPermission("MEMBERSHIP_MANAGE")
    public AddedMembershipResponse createMembership(@PathVariable Long schoolId, @RequestBody CreateMembershipRequest request) {
        TenantContext.requireMatches(schoolId);

        // یک فراخوانی اتمیک به‌جای ساخت کاربر و سپس تخصیص نقش - وگرنه
        // کنترلر (که عمداً تراکنش ندارد) بین این دو گام commit می‌کند و
        // roleCodeِ ردشده یک کاربرِ بی‌عضویت جا می‌گذارد (issue #80)
        MembershipInfo info = iamFacade.addMember(
                request.email(), request.fullName(), schoolId, request.roleCode()
        );
        // کاربرِ از قبل فعال دعوت‌نامه نمی‌گیرد؛ پس باید خودش بفهمد که به مدرسه‌ای اضافه شده است.
        boolean notified = info.hasPassword() && iamFacade.notifyAddedToSchool(schoolId, info.membershipId());
        return AddedMembershipResponse.from(info, notified);
    }

    @PostMapping("/with-invite")
    @RequiresPermission("MEMBERSHIP_MANAGE")
    public MemberInvitationResponse addAndInvite(@PathVariable Long schoolId, @RequestBody CreateMembershipRequest request) {
        TenantContext.requireMatches(schoolId);
        var added = iamFacade.addMemberWithInvite(request.email(), request.fullName(), schoolId, request.roleCode());
        MembershipInfo info = added.membership();
        boolean notified = info.hasPassword() && iamFacade.notifyAddedToSchool(schoolId, info.membershipId());
        var invitation = added.invitation()
                .map(issued -> new InviteTokenResponse(issued.emailSent() ? null : issued.token(), true, issued.emailSent()))
                .orElseGet(() -> new InviteTokenResponse(null, false, false));
        return new MemberInvitationResponse(AddedMembershipResponse.from(info, notified), invitation);
    }

    @GetMapping
    @RequiresPermission("MEMBERSHIP_MANAGE")
    public List<MembershipResponse> listMemberships(@PathVariable Long schoolId) {
        TenantContext.requireMatches(schoolId);

        return iamFacade.findMembershipsBySchool(schoolId).stream()
                .map(info -> MembershipResponse.from(info.membershipId(), info))
                .toList();
    }

    @PatchMapping("/{membershipId}/active")
    @RequiresPermission("MEMBERSHIP_MANAGE")
    public void setMembershipActive(
            @PathVariable Long schoolId,
            @PathVariable Long membershipId,
            @RequestBody SetActiveRequest request
        ) {
        TenantContext.requireMatches(schoolId);
        iamFacade.setMembershipActive(schoolId, membershipId, request.active());
    }

    /**
     * نسخه‌ی محدودترِ {@link #listMemberships} (UX_ROADMAP.md §6.4) - فقط
     * userId/fullName را برای مجموعه‌ای مشخص از کاربران برمی‌گرداند (نه
     * ایمیل، نقش، وضعیت فعال‌سازی هر عضو که MEMBERSHIP_MANAGE افشا می‌کند).
     * برای نقش‌هایی ساخته شده که باید نام چند کاربرِ *از قبل شناخته‌شده* (مثلاً
     * دانش‌آموزهای یک فاکتور یا یک کلاس) را resolve کنند، بدون این‌که کل
     * فهرست عضویت‌های مدرسه در اختیارشان باشد - همان دلیلی که TEACHER/
     * FINANCE_ADMIN عمداً MEMBERSHIP_MANAGE ندارند (CLAUDE.md §4). فقط
     * عضویت‌های فعال را برمی‌گرداند - همان فیلتری که کلاینت‌ها (people.js و
     * غیره) روی فهرست کامل هم اعمال می‌کنند.
     */
    @GetMapping("/names")
    @RequiresPermission("MEMBER_NAMES_VIEW")
    public List<MemberNameResponse> listMemberNames(@PathVariable Long schoolId, @RequestParam List<Long> userIds) {
        TenantContext.requireMatches(schoolId);

        Set<Long> requested = Set.copyOf(userIds);
        return iamFacade.findMembershipsBySchool(schoolId).stream()
                .filter(info -> info.active() && requested.contains(info.userId().value()))
                .map(info -> new MemberNameResponse(info.userId().value(), info.fullName()))
                .distinct()
                .toList();
    }

    @PostMapping("/{membershipId}/invite-token")
    @RequiresPermission("MEMBERSHIP_MANAGE")
    public InviteTokenResponse issueInviteToken(@PathVariable Long schoolId, @PathVariable Long membershipId) {
        TenantContext.requireMatches(schoolId);

        return iamFacade.issueInviteToken(schoolId, membershipId)
                .map(issued -> new InviteTokenResponse(issued.token(), true, issued.emailSent()))
                .orElseGet(() -> new InviteTokenResponse(null, false, false));
    }
}
