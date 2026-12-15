@component @auth
Feature: Signing in, signing out and changing the password
  As a registered gym user
  I want to sign in with my credentials, sign out and change my password
  So that only I can use my account

  Background:
    Given a registered trainee "Ann Lee"

  @login @positive
  Scenario: A user signs in with the generated credentials
    When "Ann Lee" logs in with their password
    Then the response status is 200
    And a "Bearer" token valid for 3600 seconds is returned
    And with the new token "Ann Lee" can read their own trainee profile

  @login @negative
  Scenario: A wrong password is rejected
    When "Ann Lee" logs in with the password "wrong-password"
    Then the response status is 401
    And the error message is "Invalid username or password."

  @login @negative
  Scenario: An unknown user cannot sign in
    When someone logs in as "Nobody.Here" with the password "whatever1"
    Then the response status is 401

  @login @negative
  Scenario Outline: Blank credentials are rejected
    When someone logs in as "<username>" with the password "<password>"
    Then the response status is 400

    Examples:
      | username | password |
      |          | secret12 |
      | Ann.Lee  |          |

  @login @security
  Scenario: Three wrong passwords in a row block the user
    Given "Ann Lee" has entered a wrong password 3 times
    When "Ann Lee" logs in with their password
    Then the response status is 429
    And the error message contains "5 minutes"

  @login @security @edge
  Scenario: Two wrong passwords do not block the user yet
    Given "Ann Lee" has entered a wrong password 2 times
    When "Ann Lee" logs in with their password
    Then the response status is 200

  @logout @positive
  Scenario: Signing out revokes the token
    When "Ann Lee" logs out
    Then the response status is 204
    And the old token of "Ann Lee" is rejected

  @logout @negative
  Scenario: Signing out requires a token
    When an anonymous user logs out
    Then the response status is 401

  @change-password @positive
  Scenario: A user changes their password
    When "Ann Lee" changes their password to "brandNew99"
    Then the response status is 200
    And "Ann Lee" can log in with the password "brandNew99"
    And "Ann Lee" can no longer log in with the old password

  @change-password @negative
  Scenario: The old password must be correct
    When "Ann Lee" changes their password to "brandNew99" giving the old password "wrong-password"
    Then the response status is 401

  @change-password @negative @edge
  Scenario: The new password must have at least 6 characters
    When "Ann Lee" changes their password to "abc12"
    Then the response status is 400

  @change-password @security
  Scenario: Changing a password requires a token
    When the password of "Ann Lee" is changed to "brandNew99" without a token
    Then the response status is 401

  @change-password @security
  Scenario: Nobody can change another user's password
    Given a registered trainee "Ben Cole"
    When "Ben Cole" changes the password of "Ann Lee" to "brandNew99"
    Then the response status is 403

  @security
  Scenario Outline: Protected endpoints reject requests without a valid token
    When an anonymous user requests the training types with <token>
    Then the response status is 401

    Examples:
      | token                           |
      | no token                        |
      | a malformed token               |
      | a token signed with another key |
