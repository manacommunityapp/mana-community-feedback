package com.manacommunity.feedback.security;

import com.manacommunity.common.model.Community;
import com.manacommunity.common.security.JwtTokenProvider;
import com.manacommunity.common.user.model.AppUser;
import com.manacommunity.common.user.repository.AppUserRepository;
import com.manacommunity.feedback.model.FeedbackSubmissionEntity;
import com.manacommunity.feedback.model.SurveyFormEntity;
import com.manacommunity.feedback.model.enums.FeedbackModuleType;
import com.manacommunity.feedback.model.enums.FeedbackType;
import com.manacommunity.feedback.model.enums.SentimentType;
import com.manacommunity.feedback.repository.FeedbackSubmissionRepository;
import com.manacommunity.feedback.repository.SurveyFormRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sends real JWTs through the real security chain. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class FeedbackTenantIsolationTest {

    @Autowired MockMvc mvc;
    @Autowired JwtTokenProvider tokens;
    @Autowired AppUserRepository users;
    @Autowired FeedbackSubmissionRepository feedback;
    @Autowired SurveyFormRepository surveys;
    @Autowired EntityManager em;

    private String own;
    private String other;
    private AppUser resident;
    private AppUser neighbour;
    private AppUser admin;

    @BeforeEach
    void seed() {
        Community a = Community.builder().name("Own").type("APARTMENT").active(true).build();
        Community b = Community.builder().name("Other").type("APARTMENT").active(true).build();
        em.persist(a);
        em.persist(b);
        own = String.valueOf(a.getId());
        other = String.valueOf(b.getId());
        resident = user("resident", "MEMBER", a);
        neighbour = user("neighbour", "MEMBER", a);
        admin = user("admin", "ADMIN", a);
    }

    @Test
    void anonymousCallersAreRejected() throws Exception {
        call(HttpMethod.GET, "/api/feedback/submissions/community/" + own, null, null, 401);
        call(HttpMethod.GET, "/api/feedback/analytics/community/" + own, null, null, 401);
        call(HttpMethod.GET, "/api/feedback/surveys/x/responses", null, null, 401);
        call(HttpMethod.POST, "/api/feedback/submissions", null, "{\"moduleType\":\"FOOD\",\"rating\":5}", 401);
    }

    @Test
    void submittedIdentityComesFromTheTokenNotTheBody() throws Exception {
        call(HttpMethod.POST, "/api/feedback/submissions", resident,
                "{\"userId\":\"" + admin.getId() + "\",\"moduleType\":\"FOOD\",\"rating\":5}", 201)
                .andExpect(jsonPath("$.data.userId").value(String.valueOf(resident.getId())))
                .andExpect(jsonPath("$.data.communityId").value(own));
        call(HttpMethod.POST, "/api/feedback/submissions", resident,
                "{\"communityId\":\"" + other + "\",\"moduleType\":\"FOOD\",\"rating\":5}", 403);
    }

    @Test
    void feedbackIsReadableOnlyByAuthorAndOwnCommunityManagers() throws Exception {
        String mine = feedback(own, String.valueOf(resident.getId()));
        String foreign = feedback(other, "999");

        call(HttpMethod.GET, "/api/feedback/submissions/" + mine, resident, null, 200);
        call(HttpMethod.GET, "/api/feedback/submissions/" + mine, admin, null, 200);
        call(HttpMethod.GET, "/api/feedback/submissions/" + mine, neighbour, null, 403);
        call(HttpMethod.GET, "/api/feedback/submissions/" + foreign, admin, null, 403);
        call(HttpMethod.PUT, "/api/feedback/submissions/" + foreign + "/status", admin, "{\"status\":\"RESOLVED\"}", 403);
        call(HttpMethod.PUT, "/api/feedback/submissions/" + mine + "/status", resident, "{\"status\":\"RESOLVED\"}", 403);
        call(HttpMethod.PUT, "/api/feedback/submissions/" + mine + "/status", admin, "{\"status\":\"RESOLVED\"}", 200);

        // Both rows share reference "ref": each caller sees only what they may read.
        call(HttpMethod.GET, "/api/feedback/submissions/reference/ref", admin, null, 200)
                .andExpect(jsonPath("$.data.length()").value(1));
        call(HttpMethod.GET, "/api/feedback/submissions/reference/ref", neighbour, null, 200)
                .andExpect(jsonPath("$.data.length()").value(0));
        call(HttpMethod.GET, "/api/feedback/submissions/user/999", admin, null, 200)
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void communityViewsNeedAManagerOfThatCommunity() throws Exception {
        for (String path : new String[]{"/api/feedback/submissions/community/", "/api/feedback/analytics/community/"}) {
            call(HttpMethod.GET, path + own, admin, null, 200);
            call(HttpMethod.GET, path + own, resident, null, 403);
            call(HttpMethod.GET, path + other, admin, null, 403);
        }
    }

    @Test
    void surveysAreScopedToTheirCommunity() throws Exception {
        String mine = survey(own);
        String foreign = survey(other);
        String answer = "{\"surveyId\":\"%s\",\"userId\":\"1\",\"answersJson\":\"{}\"}";

        call(HttpMethod.POST, "/api/feedback/surveys", resident, "{\"title\":\"t\"}", 403);
        call(HttpMethod.POST, "/api/feedback/surveys", admin, "{\"title\":\"t\"}", 201)
                .andExpect(jsonPath("$.data.communityId").value(own));
        call(HttpMethod.GET, "/api/feedback/surveys/" + foreign, resident, null, 403);
        call(HttpMethod.GET, "/api/feedback/surveys/community/" + other + "/active", resident, null, 403);
        call(HttpMethod.POST, "/api/feedback/surveys/responses", resident, answer.formatted(foreign), 403);
        call(HttpMethod.POST, "/api/feedback/surveys/responses", resident, answer.formatted(mine), 201)
                .andExpect(jsonPath("$.data.userId").value(String.valueOf(resident.getId())));
        call(HttpMethod.GET, "/api/feedback/surveys/" + mine + "/responses", resident, null, 403);
        call(HttpMethod.GET, "/api/feedback/surveys/" + mine + "/responses", admin, null, 200);
        call(HttpMethod.GET, "/api/feedback/surveys/" + foreign + "/responses", admin, null, 403);
    }

    private ResultActions call(HttpMethod method, String path, AppUser as, String body, int expected) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, path);
        if (as != null) builder.header("Authorization", "Bearer " + tokens.generateToken(as));
        if (body != null) builder.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(builder).andExpect(status().is(expected));
    }

    private AppUser user(String name, String role, Community community) {
        return users.save(AppUser.builder().email(name + "@fb.test").fullName(name).passwordHash("x")
                .role(role).isActive(true).gender("OTHER").phone("9" + Math.abs(name.hashCode())).dateOfBirth(java.time.LocalDate.of(1990, 1, 1)).community(community).build());
    }

    private String feedback(String communityId, String userId) {
        return feedback.save(FeedbackSubmissionEntity.builder().id(UUID.randomUUID().toString())
                .communityId(communityId).userId(userId).moduleType(FeedbackModuleType.FOOD).referenceId("ref")
                .feedbackType(FeedbackType.CSAT_1_5).rating(4).sentiment(SentimentType.POSITIVE).build()).getId();
    }

    private String survey(String communityId) {
        return surveys.save(SurveyFormEntity.builder().id(UUID.randomUUID().toString())
                .communityId(communityId).title("s").active(true).build()).getId();
    }
}
