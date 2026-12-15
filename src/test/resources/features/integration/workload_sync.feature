@integration @workload-sync
Feature: Gym CRM keeps the trainer workload service up to date
  As a trainer
  I want every training recorded in Gym CRM to show up in my monthly workload
  So that my workload is correct without anybody entering it twice

  Background:
    Given Gym CRM and the trainer workload service are running
    And trainee "Ivy Green" and trainer "Iris Bloom" are registered in Gym CRM

  @positive
  Scenario: A training added in Gym CRM is added to the trainer's workload
    When "Ivy Green" adds a 60-minute training with "Iris Bloom" on 2026-12-20 in Gym CRM
    Then Gym CRM accepts the request with status 200
    And the workload service soon shows 60 minutes for "Iris Bloom" in month 12 of 2026

  @positive
  Scenario: Trainings in several months are summed per month
    When "Ivy Green" adds these trainings with "Iris Bloom" in Gym CRM:
      | trainingDate | trainingDuration |
      | 2026-12-20   | 60               |
      | 2026-12-28   | 45               |
      | 2027-01-05   | 30               |
    Then the workload service soon shows for "Iris Bloom":
      | year | month | minutes |
      | 2026 | 12    | 105     |
      | 2027 | 1     | 30      |

  @positive
  Scenario: Deleting a trainee removes their trainings from the trainer's workload
    Given "Ivy Green" has added these trainings with "Iris Bloom" in Gym CRM:
      | trainingDate | trainingDuration |
      | 2026-12-20   | 60               |
      | 2027-01-05   | 30               |
    When "Ivy Green" deletes their profile in Gym CRM
    Then Gym CRM accepts the request with status 200
    And the workload service soon shows no minutes for "Iris Bloom"

  @positive
  Scenario: A changed trainer name reaches the workload service with the next training
    Given "Iris Bloom" has changed their last name to "Rose" in Gym CRM
    When "Ivy Green" adds a 30-minute training with "Iris Bloom" on 2026-12-20 in Gym CRM
    Then the workload service soon shows 30 minutes for "Iris Bloom" in month 12 of 2026
    And the workload service shows the name "Iris Rose" for "Iris Bloom"

  @negative
  Scenario Outline: A training Gym CRM rejects never reaches the workload (<case>)
    When "Ivy Green" adds a <minutes>-minute training with "Iris Bloom" on 2026-12-20 in Gym CRM
    Then Gym CRM rejects the request with status 400
    When "Ivy Green" adds a 30-minute training with "Iris Bloom" on 2026-12-20 in Gym CRM
    Then the workload service soon shows 30 minutes for "Iris Bloom" in month 12 of 2026

    Examples:
      | case             | minutes |
      | zero minutes     | 0       |
      | negative minutes | -15     |

  @negative
  Scenario: A training with a deactivated trainer never reaches the workload
    Given "Iris Bloom" has deactivated their account in Gym CRM
    When "Ivy Green" adds a 60-minute training with "Iris Bloom" on 2026-12-20 in Gym CRM
    Then Gym CRM rejects the request with status 409
    And the workload service has no workload for "Iris Bloom"
