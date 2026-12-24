package com.manacommunity.feedback.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitSurveyResponseRequest {

    @NotBlank(message = "surveyId is required")
    private String surveyId;

    /** Set by the server from the signed-in user. */
    private String communityId;

    /** Set by the server from the signed-in user. */
    private String userId;

    @NotBlank(message = "answersJson is required")
    private String answersJson;
}
