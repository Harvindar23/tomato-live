# Tomato Live

[![CI](https://github.com/Harvindar23/tomato-live/actions/workflows/ci.yml/badge.svg)](https://github.com/Harvindar23/tomato-live/actions/workflows/ci.yml)

A Java 25 backend for restaurant order dispatch and live rider tracking.

**Phase 1** implements the HTTP service, database migration, access controls, health check and OpenAPI entry point. Orders, actor tokens, dispatch, payments and tracking are still planned. See [architecture](ARCHITECTURE.md).

## Run locally with Docker Compose

Set `DB_PASSWORD` to a fresh local password in your shell or an untracked `.env` file, then run

```sh
docker compose up --build
```

The API binds to localhost. PostgreSQL runs on the private Compose network and uses a named volume. Keep the password stable across restarts. Use `docker compose down` to stop both services while retaining data.

| GET path | Response |
| --- | --- |
| [/](http://localhost:8080/) | Links to documentation and health |
| [/docs](http://localhost:8080/docs) | Swagger UI |
| [/v3/api-docs](http://localhost:8080/v3/api-docs) | OpenAPI JSON |
| [/actuator/health](http://localhost:8080/actuator/health) | Service and database health |

## Run against an existing database

Use JDK 25 and a dedicated PostgreSQL database with PostGIS installed. Have the database administrator enable the extension first if the application role cannot create extensions. The application role needs permission to create tables in its schema.

| Environment variable | Local default |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://127.0.0.1:55432/tomato_live` |
| `SPRING_DATASOURCE_USERNAME` | `tomato_app` |
| `SPRING_DATASOURCE_PASSWORD` | Required |
| `PORT` | 8080 |

Set `JAVA_HOME` to JDK 25. Run `./mvnw verify` and then `./mvnw spring-boot:run`. On Windows use `.\mvnw.cmd`. The tests start a real HTTP server on a random port and apply Flyway migrations to the configured database. Use a disposable database for testing.

## Deployment

Build the image with `docker build -t tomato-live .`. Set the three datasource variables through the host's secret manager. Use a private database connection, HTTPS at the edge and `/actuator/health` as the readiness check. The local Compose file is intended for development.
