@component @trainers
Feature: Trainer profiles
  As a trainer
  I want to register with my specialization and manage my profile
  So that trainees can choose me and book trainings with me

  @register-trainer @positive
  Scenario Outline: A new trainer registers with a specialization
    When a trainer registers with:
      | firstName        | Kai              |
      | lastName         | Strong           |
      | specializationId | <specialization> |
    Then the response status is 201
    And the registration returns a username starting with "Kai.Strong", a 10-character password and a token
    And the new trainer's profile shows the specialization "<type>"

    Examples:
      | specialization | type     |
      | 1              | YOGA     |
      | 2              | LIFTING  |
      | 3              | AEROBICA |

  @register-trainer @negative
  Scenario: A trainer cannot register with an unknown specialization
    When a trainer registers with:
      | firstName        | Kai    |
      | lastName         | Strong |
      | specializationId | 99     |
    Then the response status is 404

  @register-trainer @negative
  Scenario: A trainer must have a specialization
    When a trainer registers with:
      | firstName | Kai    |
      | lastName  | Strong |
    Then the response status is 400

  @register-trainer @negative
  Scenario: A trainee cannot register again as a trainer
    Given a registered trainee "Ben Cole"
    When a trainer registers with:
      | firstName        | Ben  |
      | lastName         | Cole |
      | specializationId | 1    |
    Then the response status is 409

  @get-trainer @positive
  Scenario: A trainer reads their profile with their trainees
    Given a registered trainer "Max Power"
    And a registered trainee "Ben Cole" who chose the trainer "Max Power"
    When "Max Power" reads the trainer profile of "Max Power"
    Then the response status is 200
    And the profile shows:
      | firstName                   | Max   |
      | lastName                    | Power |
      | isActive                    | true  |
      | specialization/trainingType | YOGA  |
    And the trainer profile lists the trainee "Ben Cole"

  @get-trainer @security
  Scenario: A trainer cannot read another trainer's profile
    Given a registered trainer "Max Power"
    And a registered trainer "Zoe Swift"
    When "Max Power" reads the trainer profile of "Zoe Swift"
    Then the response status is 403

  @update-trainer @positive
  Scenario: A trainer updates their name but cannot change the specialization
    Given a registered trainer "Max Power"
    When "Max Power" updates their trainer profile with:
      | firstName        | Maximilian |
      | lastName         | Power      |
      | specializationId | 2          |
      | isActive         | true       |
    Then the response status is 200
    And the profile shows:
      | firstName                   | Maximilian |
      | specialization/trainingType | YOGA       |

  @update-trainer @negative
  Scenario: A trainer profile update without a last name is rejected
    Given a registered trainer "Max Power"
    When "Max Power" updates their trainer profile with:
      | firstName | Max  |
      | isActive  | true |
    Then the response status is 400

  @trainer-status @security
  Scenario: A deactivated trainer cannot use the application
    Given a registered trainer "Max Power" who has deactivated their account
    When "Max Power" reads the trainer profile of "Max Power"
    Then the response status is 403

  @trainer-status @negative
  Scenario: Setting the status a trainer already has is rejected
    Given a registered trainer "Max Power"
    When "Max Power" sets their trainer status to "active"
    Then the response status is 409

  @trainer-status @positive
  Scenario: A deactivated trainer activates their account again
    Given a registered trainer "Max Power" who has deactivated their account
    When "Max Power" sets their trainer status to "active"
    Then the response status is 200
    And with their token "Max Power" can read their own trainer profile
