# gym-crm-system

REST API for a gym CRM: trainee and trainer profiles, trainer assignments and trainings.
Spring Boot 3 + Hibernate 6 on PostgreSQL, secured with Spring Security and JWT, with Actuator health checks
and Prometheus metrics.

## Run locally

1. Start PostgreSQL with a database named `gym_crm` (the schema and training types are created on startup).
2. Create `.env` in the project root (read automatically by the `local` profile):
   ```
   DB_USER=your_user
   DB_PASSWORD=your_password
   JWT_SECRET=a_random_string_of_at_least_32_characters
   ```
3. Start the API (port 8080, or set `SERVER_PORT`), either from VS Code (launch config
   "GymCrmApplication (local)") or with:
   ```
   mvn spring-boot:run
   ```
4. Open Swagger UI: http://localhost:8080/swagger-ui/index.html

## Run with Docker

The application and PostgreSQL run in two containers defined in [docker-compose.yml](docker-compose.yml),
connected by the private network `gym-net`. The app reaches the database by its service name
(`jdbc:postgresql://db:5432/gym_crm`) and runs with the `docker` Spring profile.
Credentials are not in the Dockerfile or the image; Compose passes them to both containers at startup from `.env`.

| File | Purpose |
|------|---------|
| [Dockerfile](Dockerfile) | Multi-stage build: Maven packages the jar, `eclipse-temurin:21-jre-alpine` runs it as a non-root user. Has a `HEALTHCHECK` on `/actuator/health`. |
| [.dockerignore](.dockerignore) | Keeps `.env`, `target/`, `.git`, IDE files and docs out of the build context. |
| [docker-compose.yml](docker-compose.yml) | Services `db` (PostgreSQL 16, data in volume `gym-db-data`) and `app` (starts once `db` is healthy). |
| [application-docker.yml](src/main/resources/application-docker.yml) | Container profile: DB connection from `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; logs to standard output only. |
| [.env.example](.env.example) | Template for `.env` (`DB_USER`, `DB_PASSWORD`, `JWT_SECRET`). |

**Build and start**
```
cp .env.example .env              # once; then set your own password in .env
docker compose build              # build the image gym-crm:latest
docker compose up -d              # start db, then app (waits for db to be healthy)
```
Without Compose the image can also be built with `docker build -t gym-crm .`.

**Verify**
```
docker compose ps                                   # both containers "Up (healthy)"
curl http://localhost:8080/actuator/health          # "status":"UP", including db and the custom indicators
docker compose logs -f app                          # application logs (or: docker logs gym-crm-app)
docker exec -it gym-crm-app sh                      # optional shell inside the app container
```

**Store and retrieve data**
```
curl -X POST http://localhost:8080/api/v1/trainees -H "Content-Type: application/json" \
     -d '{"firstName":"Docker","lastName":"Demo","dateOfBirth":"1995-05-05","address":"Astana"}'
# -> {"username":"Docker.Demo","password":"<generated>","token":"<jwt>"}
curl -H "Authorization: Bearer <jwt>" http://localhost:8080/api/v1/trainees/Docker.Demo
```
To look at the rows directly:
`docker exec -it gym-crm-db sh -c 'psql -U "$POSTGRES_USER" -d gym_crm -c "select username from gym_crm.app_user"'`

**Stop and restart**
```
docker compose restart app        # restart the application; it reconnects to the database
docker compose restart db         # restart the database; the app's connection pool reconnects by itself
docker compose stop               # stop both containers (start again with: docker compose start)
docker compose down               # remove the containers and network; data stays in volume gym-db-data
docker compose down -v            # also delete the database volume (clean start)
```
After any restart, log in again (`POST /api/v1/auth/login`) and `GET /api/v1/trainees/Docker.Demo`
still returns the stored trainee.

## Environments

The environment is chosen with a Spring profile, e.g. `SPRING_PROFILES_ACTIVE=dev`. Without one, `local` is used.
Each profile has its own database settings in `src/main/resources/application-{profile}.yml`:

| Profile | Database | Credentials | Schema scripts on start | Swagger |
|---------|----------|-------------|-------------------------|---------|
| `local` | `localhost:5432/gym_crm`, pool 5 | `.env` (`DB_USER`, `DB_PASSWORD`) | yes | yes |
| `dev` | `DB_URL`, default `dev-db.gym.internal:5432/gym_crm_dev`, pool 10 | `DB_USERNAME`, `DB_PASSWORD` | yes | yes |
| `stg` | `DB_URL`, default `stg-db.gym.internal:5432/gym_crm_stg`, pool 20 | `DB_USERNAME`, `DB_PASSWORD` | no | yes |
| `prod` | `DB_URL` (required, no default), pool 30 | `DB_USERNAME`, `DB_PASSWORD` | no | no |
| `docker` | `DB_URL`, default `db:5432/gym_crm` (Compose service), pool 10 | `DB_USERNAME`, `DB_PASSWORD` from the container environment | yes | yes |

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

## Security

- **Authentication:** Spring Security protects every endpoint except trainee/trainer registration and login.
  Requests carry a JWT: `Authorization: Bearer <token>`.
- **Tokens:** registration and `POST /api/v1/auth/login` return a signed JWT (valid 1 hour, secret from
  `JWT_SECRET`). Login goes through the Spring Security `AuthenticationManager`.
- **Passwords:** stored as salted BCrypt hashes. The generated password is returned once, at registration.
- **Brute force protection:** 3 failed logins block the user for 5 minutes (`429 Too Many Requests`).
- **Logout:** `POST /api/v1/auth/logout` is handled by the Spring Security logout filter. It revokes the token
  and returns 204; later requests with that token get 401.
- **CORS:** allowed origins come from `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000`);
  methods GET, POST, PUT, PATCH, DELETE, OPTIONS; headers `Authorization`, `Content-Type`, `X-Transaction-Id`.
- **Authorization:** users can access only their own `{username}` resources and change only their own
  password. A deactivated user can only call the activation endpoint.

## Endpoints

| # | Method | Path | Success |
|---|--------|------|---------|
| 1 | POST | `/api/v1/trainees` | 201 + username/password/token |
| 2 | POST | `/api/v1/trainers` | 201 + username/password/token |
| 3 | POST | `/api/v1/auth/login` | 200 + token (429 if blocked) |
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
| 18 | POST | `/api/v1/auth/logout` | 204 |

Errors return `{timestamp, status, error, message, path, transactionId}` with 400, 401, 403, 404,
405, 409, 415, 429 or 500.

## Logging

- **Transaction level:** every request gets a `transactionId` (or reuses a valid incoming
  `X-Transaction-Id` header). It is on every log line of the request and is returned in the
  `X-Transaction-Id` response header, so it can be passed on to downstream services.
- **REST call level:** each call logs the endpoint, the request body and the response status and body.
  Errors are logged at WARN (4xx) or ERROR (5xx). Passwords and tokens are masked and the
  `Authorization` header is never logged.

Logs go to the console; outside `local` they are also written to `logs/gym-crm.log`.
