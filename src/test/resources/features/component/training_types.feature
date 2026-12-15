@component @training-types
Feature: Training types
  As a gym user
  I want to see the training types the gym offers
  So that I know which specializations exist

  @get-training-types @positive
  Scenario: A signed-in user sees every training type
    Given a registered trainee "Ann Lee"
    When "Ann Lee" requests the training types
    Then the response status is 200
    And the training types are:
      | id | trainingType |
      | 1  | YOGA         |
      | 2  | LIFTING      |
      | 3  | AEROBICA     |

  @get-training-types @security
  Scenario: Training types are not shown without signing in
    When an anonymous user requests the training types with no token
    Then the response status is 401
