@integration @cross-service-security
Feature: One sign-in for both services
  As a gym user
  I want my Gym CRM token to work in the trainer workload service, but only for my own data
  So that trainers see their workload and nobody else's

  Background:
    Given Gym CRM and the trainer workload service are running
    And trainee "Ivy Green" and trainer "Iris Bloom" are registered in Gym CRM
    And "Ivy Green" has added these trainings with "Iris Bloom" in Gym CRM:
      | trainingDate | trainingDuration |
      | 2026-12-20   | 60               |
    And the workload service soon shows 60 minutes for "Iris Bloom" in month 12 of 2026

  @positive
  Scenario: A trainer reads their workload with the token Gym CRM gave them at login
    Given "Iris Bloom" has logged in to Gym CRM
    When "Iris Bloom" requests the workload of "Iris Bloom" from the workload service
    Then the workload service answers with status 200

  @security @negative
  Scenario: A trainer cannot read another trainer's workload
    Given trainer "Otto Brand" is registered in Gym CRM
    When "Otto Brand" requests the workload of "Iris Bloom" from the workload service
    Then the workload service answers with status 403

  @security @negative
  Scenario: A trainee cannot read their trainer's workload
    When "Ivy Green" requests the workload of "Iris Bloom" from the workload service
    Then the workload service answers with status 403

  @security @negative
  Scenario Outline: The workload service rejects requests without a valid Gym CRM token
    When the workload of "Iris Bloom" is requested from the workload service with <token>
    Then the workload service answers with status 401

    Examples:
      | token                           |
      | no token                        |
      | a malformed token               |
      | a token signed with another key |
