package com.manacommunity.feedback.security;

import com.manacommunity.common.exception.UnauthorizedActionException;
import com.manacommunity.common.user.security.UserPrincipal;
import com.manacommunity.feedback.model.FeedbackSubmissionEntity;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;
import java.util.Set;

/**
 * Tenant and ownership checks for feedback and surveys.
 *
 * <p>This service stores community and user ids as strings; they hold the numeric platform ids.
 */
public final class FeedbackAccessGuard {

    private static final Set<String> MANAGER_ROLES = Set.of(
            "FACILITY_MANAGER", "COMMUNITY_ADMIN", "ADMIN", "SUPER_ADMIN");

    private FeedbackAccessGuard() {}

    public static String userId(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedActionException("Authentication required");
        }
        return String.valueOf(principal.getId());
    }

    /** The caller's community. Only SUPER_ADMIN may name a different one. */
    public static String resolveCommunityId(UserPrincipal principal, String requested) {
        userId(principal);
        boolean named = requested != null && !requested.isBlank();
        if (named && hasRole(principal, "SUPER_ADMIN")) {
            return requested;
        }
        if (principal.getCommunityId() == null) {
            throw new UnauthorizedActionException("Community context required");
        }
        String own = String.valueOf(principal.getCommunityId());
        if (named && !own.equals(requested)) {
            throw new UnauthorizedActionException("Access denied: cross-community request rejected");
        }
        return own;
    }

    public static void assertSameCommunity(UserPrincipal principal, String recordCommunityId) {
        if (!inSameCommunity(principal, recordCommunityId)) {
            throw new UnauthorizedActionException("Access denied: record belongs to another community");
        }
    }

    public static void assertManager(UserPrincipal principal) {
        if (!isManager(principal)) {
            throw new UnauthorizedActionException("Access denied: community admin role required");
        }
    }

    public static void assertCanRead(UserPrincipal principal, FeedbackSubmissionEntity feedback) {
        if (!canRead(principal, feedback)) {
            throw new UnauthorizedActionException("Access denied: feedback belongs to another user");
        }
    }

    public static List<FeedbackSubmissionEntity> readable(
            UserPrincipal principal, List<FeedbackSubmissionEntity> feedback) {
        return feedback.stream().filter(f -> canRead(principal, f)).toList();
    }

    /** Authors read their own feedback; managers read everything in their community. */
    private static boolean canRead(UserPrincipal principal, FeedbackSubmissionEntity feedback) {
        return inSameCommunity(principal, feedback.getCommunityId())
                && (isManager(principal) || userId(principal).equals(feedback.getUserId()));
    }

    private static boolean inSameCommunity(UserPrincipal principal, String recordCommunityId) {
        userId(principal);
        return hasRole(principal, "SUPER_ADMIN")
                || (principal.getCommunityId() != null
                    && String.valueOf(principal.getCommunityId()).equals(recordCommunityId));
    }

    private static boolean isManager(UserPrincipal principal) {
        return MANAGER_ROLES.stream().anyMatch(role -> hasRole(principal, role));
    }

    private static boolean hasRole(UserPrincipal principal, String role) {
        if (principal == null || principal.getAuthorities() == null) return false;
        for (GrantedAuthority authority : principal.getAuthorities()) {
            if (("ROLE_" + role).equalsIgnoreCase(authority.getAuthority())) return true;
        }
        return false;
    }
}
