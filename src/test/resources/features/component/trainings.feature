@component @trainings
Feature: Trainings and the workload events they publish
  As a trainee or trainer
  I want to record the trainings we do together
  So that they appear in our training history and in the trainer's workload

  Background:
    Given a registered trainee "Lia Stone"
    And a registered trainer "Kai Strong"

  @add-training @positive
  Scenario: A trainee adds a training with a trainer
    When "Lia Stone" adds the training "Morning yoga" with "Kai Strong" on 2026-12-20 lasting 60 minutes
    Then the response status is 200
    And the trainings of trainee "Lia Stone" are:
      | trainingName | trainingDate | trainingType | trainingDuration | trainerName |
      | Morning yoga | 2026-12-20   | YOGA         | 60               | Kai Strong  |
    And the trainings of trainer "Kai Strong" are:
      | trainingName | trainingDate | trainingType | trainingDuration | traineeName |
      | Morning yoga | 2026-12-20   | YOGA         | 60               | Lia Stone   |
    And an "ADD" workload event for "Kai Strong" is published with 60 minutes on 2026-12-20

  @add-training @positive
  Scenario: A trainer adds a training with a trainee
    When "Kai Strong" adds the training "Evening yoga" for "Lia Stone" on 2026-12-21 lasting 45 minutes
    Then the response status is 200
    And an "ADD" workload event for "Kai Strong" is published with 45 minutes on 2026-12-21

  @add-training @workload-event
  Scenario: The workload event carries the transaction id of the request
    When "Lia Stone" adds a training with "Kai Strong" in the transaction "component-tx-42"
    Then the response status is 200
    And the workload event for "Kai Strong" carries the transaction id "component-tx-42"

  @add-training @security
  Scenario: Nobody else can add a training for a trainee and a trainer
    Given a registered trainee "Ben Cole"
    When "Ben Cole" adds the training "Morning yoga" for "Lia Stone" with "Kai Strong"
    Then the response status is 403
    And no workload event is published for "Kai Strong"

  @add-training @negative
  Scenario Outline: Invalid training data is rejected (<field> is "<value>")
    When "Lia Stone" adds a training with "Kai Strong" where "<field>" is "<value>"
    Then the response status is 400
    And no workload event is published for "Kai Strong"

    Examples:
      | field            | value      |
      | trainingName     |            |
      | trainingName     | (missing)  |
      | trainingDate     | (missing)  |
      | trainingDate     | 2026-13-01 |
      | trainingDuration | 0          |
      | trainingDuration | -30        |
      | trainingDuration | (missing)  |

  @add-training @negative
  Scenario: A training with an unknown trainer is rejected
    When "Lia Stone" adds a training with the trainer username "Nobody.Here"
    Then the response status is 404

  @add-training @negative
  Scenario: A training with an inactive trainer is rejected
    Given "Kai Strong" has deactivated their account
    When "Lia Stone" adds the training "Morning yoga" with "Kai Strong" on 2026-12-20 lasting 60 minutes
    Then the response status is 409
    And no workload event is published for "Kai Strong"

  @delete-trainee @workload-event
  Scenario: Deleting a trainee removes their trainings from the trainer's workload
    Given "Lia Stone" has added these trainings with "Kai Strong":
      | trainingName | trainingDate | trainingDuration |
      | Yoga one     | 2026-12-20   | 60               |
      | Yoga two     | 2027-01-10   | 45               |
    When "Lia Stone" deletes the trainee profile of "Lia Stone"
    Then the response status is 200
    And these "DELETE" workload events for "Kai Strong" are published:
      | trainingDate | trainingDuration |
      | 2026-12-20   | 60               |
      | 2027-01-10   | 45               |
    And trainer "Kai Strong" has no trainings left

  @get-trainee-trainings @positive
  Scenario Outline: A trainee filters their trainings (<filter>)
    Given "Lia Stone" has added these trainings with "Kai Strong":
      | trainingName | trainingDate | trainingDuration |
      | Yoga Nov     | 2026-11-15   | 30               |
      | Yoga Dec     | 2026-12-15   | 45               |
      | Yoga Jan     | 2027-01-15   | 60               |
    When "Lia Stone" lists their trainings with "<filter>"
    Then the response status is 200
    And the listed trainings are "<trainings>"

    Examples:
      | filter                                    | trainings                  |
      |                                           | Yoga Nov, Yoga Dec, Yoga Jan |
      | periodFrom=2026-12-01&periodTo=2026-12-31 | Yoga Dec                   |
      | periodFrom=2026-12-01                     | Yoga Dec, Yoga Jan         |
      | trainerName=Kai Strong                    | Yoga Nov, Yoga Dec, Yoga Jan |
      | trainerName=Somebody Else                 |                            |
      | trainingType=LIFTING                      |                            |

  @get-trainer-trainings @positive
  Scenario: A trainer filters their trainings by trainee
    Given "Lia Stone" has added these trainings with "Kai Strong":
      | trainingName | trainingDate | trainingDuration |
      | Yoga Dec     | 2026-12-15   | 45               |
    When "Kai Strong" lists their trainings with "traineeName=Lia Stone"
    Then the response status is 200
    And the listed trainings are "Yoga Dec"

  @get-trainee-trainings @negative
  Scenario: A period with an unreadable date is rejected
    When "Lia Stone" lists their trainings with "periodFrom=yesterday"
    Then the response status is 400

  @get-trainer-trainings @security
  Scenario: A trainee cannot list a trainer's trainings
    When "Lia Stone" lists the trainings of trainer "Kai Strong"
    Then the response status is 403
