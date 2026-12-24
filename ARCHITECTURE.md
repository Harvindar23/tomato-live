# Tomato Live architecture

## Running today

A single Spring Boot application serves HTTP requests and connects to PostgreSQL through a JDBC pool. Flyway enables PostGIS during startup. The health check includes database connectivity. The integration test executes a geographical distance query against the database, which catches missing spatial functions even when a basic connection succeeds.

Spring Security permits public GET requests for discovery, health and OpenAPI resources. Other requests require authentication and return a JSON error until token support is implemented. The service does not use browser sessions or cookie credentials. Revisit CSRF protection if cookie authentication is introduced.

## Planned dispatch boundary

The order transaction will persist both the READY transition and a dispatch job. An independent worker will claim jobs with row locks. This keeps dispatch off the HTTP path and closes the failure window between saving an order and publishing its job.

The worker will query recent rider locations with a spatial index, reserve capacity atomically and create a time-limited offer in one transaction. Acceptance must check the database clock after locking the offer. A delayed cleanup worker must never extend the acceptance window.

One PostgreSQL instance keeps order state and capacity reservations in the same transaction. The trade-off is that location updates compete with dispatch for database resources. Measure location write throughput and dispatch latency together before introducing a separate location store.

## Verification

GitHub Actions runs Maven verification against PostGIS and starts the Compose stack to exercise health and documentation over HTTP. Later phases will add concurrent acceptance tests and a moving-rider simulator.
