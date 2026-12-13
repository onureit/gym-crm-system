# gym-crm-system

REST API for a gym CRM: trainee and trainer profiles, trainer assignments and trainings.
Spring Boot 3 + Hibernate 6 on PostgreSQL, with Actuator health checks and Prometheus metrics.

## Run locally

1. Start PostgreSQL with a database named `gym_crm` (the schema and training types are created on startup).
2. Create `.env` in the project root (read automatically by the `local` profile):
   ```
   DB_USER=your_user
   DB_PASSWORD=your_password
   ```
3. Start the API (port 8080, or set `SERVER_PORT`), either from VS Code (launch config
   "GymCrmApplication (local)") or with:
   ```
   mvn spring-boot:run
   ```
4. Open Swagger UI: http://localhost:8080/swagger-ui/index.html

## Environments

The environment is chosen with a Spring profile, e.g. `SPRING_PROFILES_ACTIVE=dev`. Without one, `local` is used.
Each profile has its own database settings in `src/main/resources/application-{profile}.yml`:

| Profile | Database | Credentials | Schema scripts on start | Swagger |
|---------|----------|-------------|-------------------------|---------|
| `local` | `localhost:5432/gym_crm`, pool 5 | `.env` (`DB_USER`, `DB_PASSWORD`) | yes | yes |
| `dev` | `DB_URL`, default `dev-db.gym.internal:5432/gym_crm_dev`, pool 10 | `DB_USERNAME`, `DB_PASSWORD` | yes | yes |
| `stg` | `DB_URL`, default `stg-db.gym.internal:5432/gym_crm_stg`, pool 20 | `DB_USERNAME`, `DB_PASSWORD` | no | yes |
| `prod` | `DB_URL` (required, no default), pool 30 | `DB_USERNAME`, `DB_PASSWORD` | no | no |

In every environment Hibernate only validates the mapping (`ddl-auto: validate`); the schema comes from `schem.sql`.

## Monitoring (Actuator)

- **Health:** http://localhost:8080/actuator/health. Besides Spring's own checks, it has three custom indicators:
  - `trainingTypes`: DOWN when the constant training types list is empty.
  - `databaseResponseTime`: DOWN when `SELECT 1` takes longer than `gym.health.database-max-response-time` (500 ms).
  - `memory`: DOWN when heap usage is above `gym.health.memory-max-heap-usage` (90%).
- **Prometheus:** http://localhost:8080/actuator/prometheus. Custom metrics:
  - `gym_registrations_total{role}`: trainees and trainers registered.
  - `gym_trainings_added_total{training_type}`: trainings added.
  - `gym_authentication_attempts_total{result}`: credential checks that succeeded or failed.
  - `gym_user_status_changes_total{status}`: users activated or deactivated.
- **Info:** http://localhost:8080/actuator/info shows the application name and the active environment.

## Test

```
mvn verify
```
Runs the unit and integration tests and fails if line coverage drops below 80%.
The coverage report is written to `target/site/jacoco/index.html`.

## Authentication

Every endpoint except registration and password change requires HTTP Basic credentials
(`Authorization: Basic base64(username:password)`). Users can only access their own
`{username}` resources. A deactivated user can only call the activation endpoint.

## Endpoints

| # | Method | Path | Success |
|---|--------|------|---------|
| 1 | POST | `/api/v1/trainees` | 201 + username/password |
| 2 | POST | `/api/v1/trainers` | 201 + username/password |
| 3 | GET | `/api/v1/auth/login` | 200 |
| 4 | PUT | `/api/v1/auth/password` | 200 |
| 5 | GET | `/api/v1/trainees/{username}` | 200 + profile |
| 6 | PUT | `/api/v1/trainees/{username}` | 200 + profile |
| 7 | DELETE | `/api/v1/trainees/{username}` | 200 |
| 8 | GET | `/api/v1/trainers/{username}` | 200 + profile |
| 9 | PUT | `/api/v1/trainers/{username}` | 200 + profile |
| 10 | GET | `/api/v1/trainees/{username}/unassigned-trainers` | 200 + active trainers |
| 11 | PUT | `/api/v1/trainees/{username}/trainers` | 200 + trainers |
| 12 | GET | `/api/v1/trainees/{username}/trainings?periodFrom&periodTo&trainerName&trainingType` | 200 + trainings |
| 13 | GET | `/api/v1/trainers/{username}/trainings?periodFrom&periodTo&traineeName` | 200 + trainings |
| 14 | POST | `/api/v1/trainings` | 200 |
| 15 | PATCH | `/api/v1/trainees/{username}/status` | 200 (409 if already in that state) |
| 16 | PATCH | `/api/v1/trainers/{username}/status` | 200 (409 if already in that state) |
| 17 | GET | `/api/v1/training-types` | 200 + types |

Errors return `{timestamp, status, error, message, path, transactionId}` with 400, 401, 403, 404,
405, 409, 415 or 500.

## Logging

- **Transaction level:** every request gets a `transactionId` (or reuses a valid incoming
  `X-Transaction-Id` header). It is on every log line of the request and is returned in the
  `X-Transaction-Id` response header, so it can be passed on to downstream services.
- **REST call level:** each call logs the endpoint, the request body and the response status and body.
  Errors are logged at WARN (4xx) or ERROR (5xx). Passwords are masked and the `Authorization`
  header is never logged.

Logs go to the console; outside `local` they are also written to `logs/gym-crm.log`.
