package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolPortalFacade;
import com.example.roshdeandishe.school.SchoolPortalFacade.PortalSettings;
import com.example.roshdeandishe.school.SchoolPortalFacade.Profile;
import com.example.roshdeandishe.school.dto.request.SaveSchoolPortalRequest;
import com.example.roshdeandishe.school.dto.request.SchoolPortalPublicationRequest;
import com.example.roshdeandishe.school.shared.SchoolPortalError;
import com.example.roshdeandishe.school.shared.SchoolPortalException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/public-portal")
@RequiresModule("SCHOOL_COMMUNICATIONS")
@RequiresPermission("SCHOOL_PORTAL_MANAGE")
public class SchoolPortalController {

    private final SchoolPortalFacade portal;
    private final IamFacade iam;

    public SchoolPortalController(SchoolPortalFacade portal, IamFacade iam) {
        this.portal = portal;
        this.iam = iam;
    }

    @GetMapping
    public PortalSettings settings(@PathVariable Long schoolId) {
        TenantContext.requireMatches(schoolId);
        return portal.settings(new SchoolId(schoolId), iam.currentUserId());
    }

    @PutMapping
    public PortalSettings saveDraft(@PathVariable Long schoolId, @RequestBody SaveSchoolPortalRequest request) {
        TenantContext.requireMatches(schoolId);
        return portal.saveDraft(new SchoolId(schoolId), iam.currentUserId(), revision(request.expectedRevision()),
                new Profile(request.introduction(), request.address(), request.phone(), request.officeHours()));
    }

    @PostMapping("/publication")
    public PortalSettings publish(@PathVariable Long schoolId, @RequestBody SchoolPortalPublicationRequest request) {
        TenantContext.requireMatches(schoolId);
        return portal.publish(new SchoolId(schoolId), iam.currentUserId(), revision(request.expectedRevision()));
    }

    @DeleteMapping("/publication")
    public PortalSettings withdraw(@PathVariable Long schoolId, @RequestBody SchoolPortalPublicationRequest request) {
        TenantContext.requireMatches(schoolId);
        return portal.withdraw(new SchoolId(schoolId), iam.currentUserId(), revision(request.expectedRevision()));
    }

    private static long revision(Long expectedRevision) {
        if (expectedRevision == null || expectedRevision < 0) {
            throw new SchoolPortalException(new SchoolPortalError.InvalidInput("expectedRevision",
                    "نسخهٔ فعلی اطلاعات صفحه را دوباره بارگیری کنید."));
        }
        return expectedRevision;
    }
}
