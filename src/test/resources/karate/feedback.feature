Feature: Feedback & Surveys microservice API and analytics RBAC

  Background:
    * url baseUrl

  Scenario: Unauthenticated calls fail and analytics guards residents while surveys respond
    * configure headers = null
    Given path '/api/feedback/analytics/community', communityId
    When method GET
    Then match [401, 403] contains responseStatus

    Given path '/api/feedback/analytics/community', communityId
    And header Authorization = 'Bearer ' + residentToken
    When method GET
    Then status 403

    Given path '/api/feedback/analytics/community', communityId
    And header Authorization = 'Bearer ' + adminToken
    When method GET
    Then status 200

    Given path '/api/feedback/surveys/community', communityId, 'active'
    And header Authorization = 'Bearer ' + residentToken
    When method GET
    Then match [200, 403] contains responseStatus
