# gym-crm-system

REST API for a gym CRM: trainee and trainer profiles, trainer assignments and trainings.
A separate Trainer Workload microservice keeps the monthly training minutes of every trainer; Gym CRM sends it
training changes asynchronously through an Apache Kafka topic. Both services register in a Eureka Discovery Server.
Spring Boot 3 + Hibernate 6 on PostgreSQL, secured with Spring Security and JWT, with Actuator health checks
and Prometheus metrics.

## Repositories

Each service lives in its own repository:

| Repository | Content |
|------------|---------|
| [gym-crm-system](https://github.com/onureit/gym-crm-system) | Gym CRM API and `compose.yml` for the whole environment |
| [trainer-workload-service](https://github.com/onureit/trainer-workload-service) | Trainer Workload microservice |
| [eureka-server](https://github.com/onureit/eureka-server) | Eureka Discovery Server |

`compose.yml` builds the other two services from sibling folders, so clone the three repositories side by side:

```
Epam_lab/
├── gym-crm-system/
├── trainer-workload-service/
└── eureka-server/
```

## Run locally

1. Start PostgreSQL with a database named `gym_crm` (the schema and training types are created on startup).
2. Create `.env` in the project root (read automatically by the `local` profile):
   ```
   DB_USER=your_user
   DB_PASSWORD=your_password
   JWT_SECRET=a_random_string_of_at_least_32_characters
   MONGO_USER=your_mongo_user
   MONGO_PASSWORD=your_mongo_password
   ```
   and start Kafka on `localhost:9092`, e.g. `docker compose up -d kafka` (the workload service also needs
   `docker compose up -d mongo`).
3. Start the API (port 8080, or set `SERVER_PORT`), either from VS Code (launch config
   "GymCrmApplication (local)") or with:
   ```
   mvn spring-boot:run
   ```
4. Open Swagger UI: http://localhost:8080/swagger-ui/index.html

## Run with Docker

The containers defined in [compose.yml](compose.yml) run on the private network `gym-net`:
PostgreSQL (`db`), MongoDB (`mongo`), Kafka (`kafka`), Eureka (`eureka`), the Trainer Workload service (`workload`) and Gym CRM (`app`). The app reaches the database by its service name
(`jdbc:postgresql://db:5432/gym_crm`) and runs with the `docker` Spring profile.
Credentials are not in the Dockerfile or the image; Compose passes them to both containers at startup from `.env`.

| File | Purpose |
|------|---------|
| [Dockerfile](Dockerfile) | Multi-stage build: Maven packages the jar, `eclipse-temurin:21-jre-alpine` runs it as a non-root user. Has a `HEALTHCHECK` on `/actuator/health`. |
| [.dockerignore](.dockerignore) | Keeps `.env`, `target/`, `.git`, IDE files and docs out of the build context. |
| [compose.yml](compose.yml) | `db` (PostgreSQL 16, volume `gym-db-data`), `mongo` (MongoDB 7, volume `gym-mongo-data`, port 27017, root user from `MONGO_USER` / `MONGO_PASSWORD`), `kafka` (Apache Kafka 3.8 in KRaft mode, single node, port 9092 for the host, `kafka:9092` inside the network), `eureka` (port 8761), `workload` (ports 8081-8083, can be scaled) and `app` (port 8080). Every Spring Boot service has a health check on `/actuator/health`; `workload` and `app` start only after `eureka` and `kafka` are healthy, `workload` also waits for `mongo` and `app` for `db`. |
| `../eureka-server/Dockerfile` | Image `gym-eureka` with the Eureka Discovery Server ([eureka-server](https://github.com/onureit/eureka-server) repository). |
| `../trainer-workload-service/Dockerfile` | Image `gym-trainer-workload` with the Trainer Workload service ([trainer-workload-service](https://github.com/onureit/trainer-workload-service) repository). |
| [application-docker.yml](src/main/resources/application-docker.yml) | Container profile: DB connection from `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; Kafka at `kafka:9092`; logs to standard output only. |
| [.env.example](.env.example) | Template for `.env` (`DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `MONGO_USER`, `MONGO_PASSWORD`). |

**Build and start**
```
cp .env.example .env              # once; then set your own password in .env
docker compose build              # build gym-crm, gym-trainer-workload and gym-eureka images
docker compose up -d              # db, mongo, kafka and eureka first, then workload and app once they are healthy
docker compose up -d --scale workload=2   # optional: a second workload instance in the consumer group
```
Without Compose the image can also be built with `docker build -t gym-crm .`.

**Verify**
```
docker compose ps                                   # all containers "Up (healthy)"
docker exec gym-crm-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
    --describe --group trainer-workload-service      # partitions, offsets and lag of the workload consumers
curl http://localhost:8761/eureka/apps             # GYM-CRM and TRAINER-WORKLOAD-SERVICE are registered
docker compose logs -f workload                     # workload service logs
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
docker compose down               # remove the containers and network; data stays in the volumes
docker compose down -v            # also delete the database volume (clean start)
```
After any restart, log in again (`POST /api/v1/auth/login`) and `GET /api/v1/trainees/Docker.Demo`
still returns the stored trainee.

## Trainer Workload microservice

Source in the [trainer-workload-service](https://github.com/onureit/trainer-workload-service) repository, Swagger at http://localhost:8081/swagger-ui/index.html.
Data is kept in MongoDB, one document per trainer: username, first and last name, status, years → months →
total training minutes. Details (schema, indexes, validation, logging) are in that repository's README.

| Method | Path | Who | Result |
|--------|------|-----|--------|
| GET | `/api/v1/workloads/{username}` | the trainer or a service | 200 + years and months, 404 if nothing recorded |
| GET | `/api/v1/workloads/{username}/years/{year}/months/{month}` | the trainer or a service | 200 + minutes of that month |
| GET | `/api/v1/workloads?firstName=&lastName=` | a service | 200 + workloads of the trainers with that name |

- **Messaging:** Gym CRM no longer calls the service over REST. After a training is added (`ADD`) and, because
  trainings are deleted only together with their trainee, for every training of a deleted trainee (`DELETE`), it
  publishes a record to the Kafka topic `trainer-workload` (`WORKLOAD_TOPIC`) once the database transaction
  commits. Value: trainer username, first/last name, `isActive`, `trainingDate`, `trainingDuration`, `actionType`.
- **Spring Kafka:** Gym CRM sends with `KafkaTemplate` (`acks=all`, idempotent producer); the workload service
  consumes with `@KafkaListener` in the consumer group `trainer-workload-service`. Both services declare the topic
  (`NewTopic`), so it is created with the right partition count whichever starts first.
- **JSON:** `JsonSerializer` / `JsonDeserializer` with the type id `trainerWorkload` in the `__TypeId__` header, so
  neither side depends on the other one's class names. Dates are ISO strings.
- **Scaling and ordering:** records are keyed by trainer username, so one trainer's changes always go to the same
  partition and are processed in order. The topic has 3 partitions (6 in `prod`); consumer threads per instance are
  set by `spring.kafka.listener.concurrency`, and more instances join the same group
  (`docker compose up -d --scale workload=2`). Kafka spreads the partitions over all consumers.
- **Error handling:** if Kafka is unreachable, the Gym CRM request still succeeds and the failure is logged at ERROR
  (sending waits at most 5 s). In the workload service a failed record is retried with exponential back-off
  (3 retries from 1 s, 5 from 2 s in `prod`), then logged and skipped so the partition is not blocked. Records that
  cannot be read (broken JSON) are skipped without retries, and records with a required field missing are logged at
  WARN and discarded.
- **Security:** `stg` and `prod` connect over `SASL_SSL` with `KAFKA_USERNAME` / `KAFKA_PASSWORD`. A trainer can
  read only their own workload with their Gym CRM token.
- **Tracing:** Gym CRM puts its `X-Transaction-Id` in the `transactionId` record header, so one id appears in the
  logs of both services.

Build and test each service separately: `mvn verify` in `gym-crm-system/`, in `../trainer-workload-service/`
and in `../eureka-server/`.

## Environments

The environment is chosen with a Spring profile, e.g. `SPRING_PROFILES_ACTIVE=dev`. Without one, `local` is used.
Each profile has its own database and Kafka settings in `src/main/resources/application-{profile}.yml`:

| Profile | Database | Credentials | Kafka | Schema scripts on start | Swagger |
|---------|----------|-------------|-----------------|-------------------------|---------|
| `local` | `localhost:5432/gym_crm`, pool 5 | `.env` (`DB_USER`, `DB_PASSWORD`) | `localhost:9092` | yes | yes |
| `dev` | `DB_URL`, default `dev-db.gym.internal:5432/gym_crm_dev`, pool 10 | `DB_USERNAME`, `DB_PASSWORD` | `KAFKA_BOOTSTRAP_SERVERS`, default `dev-kafka.gym.internal:9092` | yes | yes |
| `stg` | `DB_URL`, default `stg-db.gym.internal:5432/gym_crm_stg`, pool 20 | `DB_USERNAME`, `DB_PASSWORD` | `KAFKA_BOOTSTRAP_SERVERS`, default 3 brokers `stg-kafka-1..3`, `SASL_SSL`, topic replicated 3 times | no | yes |
| `prod` | `DB_URL` (required, no default), pool 30 | `DB_USERNAME`, `DB_PASSWORD` | `KAFKA_BOOTSTRAP_SERVERS` (required), `SASL_SSL`, 6 partitions replicated 3 times | no | no |
| `docker` | `DB_URL`, default `db:5432/gym_crm` (Compose service), pool 10 | `DB_USERNAME`, `DB_PASSWORD` from the container environment | `kafka:9092` (Compose service) | yes | yes |

Kafka credentials (`stg`, `prod`) come from `KAFKA_USERNAME` and `KAFKA_PASSWORD`. Tests use an embedded Kafka broker.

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

Three layers, all runnable from the command line:

| Layer | What runs | Where | Command |
|-------|-----------|-------|---------|
| Unit | Services, DAOs, security, filters, mappers (JUnit, Mockito) | `src/test/java/kz/olzhas/**` | `mvn verify` |
| Component (Cucumber) | Gym CRM as a whole over real HTTP: H2 database, embedded Kafka broker standing in for the workload service | [features/component](src/test/resources/features/component), glue in `kz.olzhas.component` | `mvn verify` (or only them: `mvn test -Dtest=ComponentTest`) |
| Integration (Cucumber) | Gym CRM + Kafka + trainer workload service + MongoDB + Eureka from [compose.yml](compose.yml), as black boxes over HTTP | [features/integration](src/test/resources/features/integration), glue in `kz.olzhas.integration` | `mvn verify -Pintegration` |

`mvn verify` fails if line coverage drops below 80% (report: `target/site/jacoco/index.html`).
Cucumber reports: `target/cucumber/component.html` and `target/cucumber/integration.html`.

**Selecting tests.** Every feature file is tagged with its resource and every scenario with its endpoint and kind,
so any set can be run with a tag expression:

```
mvn test -Dtest=ComponentTest -Dcucumber.filter.tags="@add-training"                 # one endpoint
mvn test -Dtest=ComponentTest -Dcucumber.filter.tags="@trainings"                    # one resource
mvn test -Dtest=ComponentTest -Dcucumber.filter.tags="@security or @negative"        # all security and negative scenarios
mvn test -Dtest=ComponentTest                                                        # all component scenarios
mvn verify -Pintegration -Dcucumber.filter.tags="@workload-sync"                     # one integration feature
```

| Tag | Scenarios |
|-----|-----------|
| `@auth`: `@login`, `@logout`, `@change-password` | `POST /auth/login`, `POST /auth/logout`, `PUT /auth/password` |
| `@trainees`: `@register-trainee`, `@get-trainee`, `@update-trainee`, `@trainee-status`, `@delete-trainee`, `@assign-trainers`, `@unassigned-trainers` | trainee endpoints |
| `@trainers`: `@register-trainer`, `@get-trainer`, `@update-trainer`, `@trainer-status` | trainer endpoints |
| `@trainings`: `@add-training`, `@get-trainee-trainings`, `@get-trainer-trainings`, `@workload-event` | trainings and the Kafka events they publish |
| `@training-types`: `@get-training-types` | `GET /training-types` |
| `@positive`, `@negative`, `@edge`, `@security` | kind of scenario, across all features |
| `@integration`: `@workload-sync`, `@cross-service-security`, `@discovery` | cross-service scenarios |

**Integration run.** `mvn verify -Pintegration` builds and starts the whole environment with
`docker compose up -d --build --wait` (needs Docker and a `.env`, see [Run with Docker](#run-with-docker)), then runs
only the integration scenarios; the environment keeps running afterwards (`docker compose down` stops it). Against an
environment that is already running: `-Dintegration.compose.skip=true`, and `-Dgym.url`, `-Dworkload.url`,
`-Deureka.url` for other addresses. The workload service's host port is read from Docker Compose because it is
published on a port range.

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
405, 409, 415, 429 or 503. Unexpected errors never return 500;
a `NullPointerException` or `IllegalArgumentException` becomes 400 without technical details.

## Logging

- **Transaction level:** every request gets a `transactionId` (or reuses a valid incoming
  `X-Transaction-Id` header). It is on every log line of the request and is returned in the
  `X-Transaction-Id` response header, so it can be passed on to downstream services.
- **REST call level:** each call logs the endpoint, the request body and the response status and body.
  Errors are logged at WARN (4xx) or ERROR (5xx). Passwords and tokens are masked and the
  `Authorization` header is never logged.

Logs go to the console; outside `local` they are also written to `logs/gym-crm.log`.
