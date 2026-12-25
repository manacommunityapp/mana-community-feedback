package com.manacommunity.feedback.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.manacommunity.common.user.security.UserPrincipal;
import com.manacommunity.feedback.security.FeedbackAccessGuard;
import com.manacommunity.common.dto.ApiResponse;
import com.manacommunity.feedback.dto.FeedbackAnalyticsSummary;
import com.manacommunity.feedback.model.enums.FeedbackModuleType;
import com.manacommunity.feedback.service.FeedbackAnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/feedback/analytics")
@RequiredArgsConstructor
public class FeedbackAnalyticsController {

    private final FeedbackAnalyticsService analyticsService;

    @GetMapping("/community/{communityId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COMMUNITY_ADMIN','FACILITY_MANAGER')")
    public ResponseEntity<ApiResponse<FeedbackAnalyticsSummary>> getCommunityAnalytics(
            @PathVariable String communityId,
            @RequestParam(required = false) FeedbackModuleType module,
            @AuthenticationPrincipal UserPrincipal principal) {
        FeedbackAccessGuard.assertManager(principal);
        FeedbackAccessGuard.resolveCommunityId(principal, communityId);
        log.info("[API] Feedback analytics for community={} module={}", communityId, module);
        FeedbackAnalyticsSummary summary = analyticsService.getAnalytics(communityId, module);
        return ResponseEntity.ok(ApiResponse.success("Analytics retrieved successfully", summary));
    }
}
