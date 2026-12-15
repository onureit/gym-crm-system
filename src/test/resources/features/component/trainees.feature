@component @trainees
Feature: Trainee profiles
  As a trainee
  I want to register, keep my profile up to date and choose my trainers
  So that I can train at the gym

  @register-trainee @positive
  Scenario: A new trainee registers
    When a trainee registers with:
      | firstName   | Tom            |
      | lastName    | Hardy          |
      | dateOfBirth | 1995-04-15     |
      | address     | 10 Main Street |
    Then the response status is 201
    And the registration returns a username starting with "Tom.Hardy", a 10-character password and a token

  @register-trainee @edge
  Scenario: A trainee with the same name as another one gets a different username
    Given a registered trainee "Tom Hardy"
    When a trainee registers with:
      | firstName | Tom   |
      | lastName  | Hardy |
    Then the response status is 201
    And the new username differs from the username of "Tom Hardy"

  @register-trainee @negative
  Scenario Outline: Invalid trainee data is rejected (<case>)
    When a trainee registers with:
      | firstName   | <firstName>   |
      | lastName    | <lastName>    |
      | dateOfBirth | <dateOfBirth> |
    Then the response status is 400

    Examples:
      | case                  | firstName | lastName | dateOfBirth |
      | no first name         |           | Hardy    | 1995-04-15  |
      | no last name          | Tom       |          | 1995-04-15  |
      | birth date in future  | Tom       | Hardy    | 2999-01-01  |
      | unreadable birth date | Tom       | Hardy    | 15.04.1995  |

  @register-trainee @negative
  Scenario: A trainer cannot register again as a trainee
    Given a registered trainer "Nora Fit"
    When a trainee registers with:
      | firstName | Nora |
      | lastName  | Fit  |
    Then the response status is 409

  @get-trainee @positive
  Scenario: A trainee reads their own profile
    Given a registered trainee "Tom Hardy" born on 1995-04-15
    When "Tom Hardy" reads the trainee profile of "Tom Hardy"
    Then the response status is 200
    And the profile shows:
      | firstName   | Tom        |
      | lastName    | Hardy      |
      | dateOfBirth | 1995-04-15 |
      | isActive    | true       |

  @get-trainee @security
  Scenario: A trainee cannot read another trainee's profile
    Given a registered trainee "Tom Hardy"
    And a registered trainee "Ben Cole"
    When "Tom Hardy" reads the trainee profile of "Ben Cole"
    Then the response status is 403

  @update-trainee @positive
  Scenario: A trainee updates their profile
    Given a registered trainee "Tom Hardy"
    When "Tom Hardy" updates their trainee profile with:
      | firstName | Thomas     |
      | lastName  | Hardy      |
      | address   | 5 Oak Road |
      | isActive  | true       |
    Then the response status is 200
    And the profile shows:
      | firstName | Thomas     |
      | lastName  | Hardy      |
      | address   | 5 Oak Road |

  @update-trainee @negative
  Scenario: A profile update without the active flag is rejected
    Given a registered trainee "Tom Hardy"
    When "Tom Hardy" updates their trainee profile with:
      | firstName | Thomas |
      | lastName  | Hardy  |
    Then the response status is 400

  @trainee-status @security
  Scenario: A deactivated trainee cannot use the application
    Given a registered trainee "Tom Hardy" who has deactivated their account
    When "Tom Hardy" reads the trainee profile of "Tom Hardy"
    Then the response status is 403

  @trainee-status @negative
  Scenario: Setting the status a trainee already has is rejected
    Given a registered trainee "Tom Hardy" who has deactivated their account
    When "Tom Hardy" sets their trainee status to "inactive"
    Then the response status is 409

  @trainee-status @positive
  Scenario: A deactivated trainee activates their account again
    Given a registered trainee "Tom Hardy" who has deactivated their account
    When "Tom Hardy" sets their trainee status to "active"
    Then the response status is 200
    And with their token "Tom Hardy" can read their own trainee profile

  @delete-trainee @positive
  Scenario: A trainee deletes their profile
    Given a registered trainee "Tom Hardy"
    When "Tom Hardy" deletes the trainee profile of "Tom Hardy"
    Then the response status is 200
    And "Tom Hardy" can no longer log in

  @delete-trainee @security
  Scenario: A trainee cannot delete another trainee
    Given a registered trainee "Tom Hardy"
    And a registered trainee "Ben Cole"
    When "Tom Hardy" deletes the trainee profile of "Ben Cole"
    Then the response status is 403

  @assign-trainers @positive
  Scenario: A trainee chooses their trainers
    Given a registered trainee "Tom Hardy"
    And a registered trainer "Max Power"
    When "Tom Hardy" chooses the trainer "Max Power"
    Then the response status is 200
    And the trainee profile of "Tom Hardy" lists the trainer "Max Power"
    And "Max Power" is not among the unassigned trainers of "Tom Hardy"

  @assign-trainers @negative
  Scenario: An unknown trainer cannot be chosen
    Given a registered trainee "Tom Hardy"
    When "Tom Hardy" chooses the trainer with username "Nobody.Here"
    Then the response status is 404

  @assign-trainers @negative
  Scenario: An inactive trainer cannot be chosen
    Given a registered trainee "Tom Hardy"
    And a registered trainer "Zoe Swift" who has deactivated their account
    When "Tom Hardy" chooses the trainer "Zoe Swift"
    Then the response status is 409

  @unassigned-trainers @positive
  Scenario: Only active trainers a trainee has not chosen are offered
    Given a registered trainee "Tom Hardy"
    And a registered trainer "Max Power"
    And a registered trainer "Zoe Swift" who has deactivated their account
    When "Tom Hardy" requests the unassigned trainers
    Then the response status is 200
    And "Max Power" is among the unassigned trainers
    And "Zoe Swift" is not among the unassigned trainers
