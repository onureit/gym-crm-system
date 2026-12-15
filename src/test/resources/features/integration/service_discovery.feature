@integration @discovery
Feature: Services find each other and report their health
  As the operator of the gym system
  I want both services registered in Eureka and reporting their dependencies as healthy
  So that I know the system is ready to use

  @positive
  Scenario: Both services are registered in Eureka
    When the Eureka registry is read
    Then it lists the application "GYM-CRM" as "UP"
    And it lists the application "TRAINER-WORKLOAD-SERVICE" as "UP"

  @positive
  Scenario Outline: Each service reports its dependencies as healthy (<service>)
    When the health of the <service> is read
    Then the health status is "UP"
    And the health component "<component>" is "UP"

    Examples:
      | service                  | component |
      | Gym CRM                  | db        |
      | trainer workload service | mongo     |
