# Tomato Live architecture

## Running today

A single Spring Boot application serves HTTP requests and connects to PostgreSQL through a JDBC pool. Flyway enables PostGIS during startup. The health check includes database connectivity. The integration test executes a geographical distance query against the database, which catches missing spatial functions even when a basic connection succeeds.

Spring Security validates signed bearer JWTs and maps role claims to route permissions. Rider routes require both the rider role and a token subject matching the rider ID in the path. Admin routes require the admin role. The order service checks customer, restaurant, and rider ownership alongside the requested transition. Discovery, health and OpenAPI resources are public. The service does not use browser sessions or cookie credentials. Revisit CSRF protection if cookie authentication is introduced.

The evaluator endpoint is enabled by configuration and creates synthetic actors in a single transaction. PostgreSQL stores their stable IDs, roles, capacity and initial coordinates, while the tokens carry the actor IDs and roles. A successful location ping makes a rider eligible for nearby search. The location table stores one latest position per rider using a GiST index. Search filters by radius and a 60-second freshness window before ordering by geographic distance. The database records receipt time so client clock differences cannot prolong online status.

Order creation relies on a unique constraint on customer ID and idempotency key. If two requests arrive together, PostgreSQL allows one insert. The other request reads the committed row and compares its original order inputs. An order change locks the row before validating the transition. That prevents two concurrent requests from applying transitions based on the same stale status. The change and its history entry commit together.

## Planned dispatch boundary

The order transaction will persist both the READY transition and a dispatch job. An independent worker will claim jobs with row locks. This keeps dispatch off the HTTP path and closes the failure window between saving an order and publishing its job.

The worker will query recent rider locations with a spatial index, reserve capacity atomically and create a time-limited offer in one transaction. Acceptance must check the database clock after locking the offer. A delayed cleanup worker must never extend the acceptance window.

One PostgreSQL instance keeps order state and capacity reservations in the same transaction. The trade-off is that location updates compete with dispatch for database resources. Measure location write throughput and dispatch latency together before introducing a separate location store.

## Verification

GitHub Actions runs Maven verification against PostGIS and starts the Compose stack to exercise health and documentation over HTTP. Later phases will add concurrent acceptance tests and a moving-rider simulator.
