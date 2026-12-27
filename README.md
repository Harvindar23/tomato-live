# Tomato Live

[![CI](https://github.com/Harvindar23/tomato-live/actions/workflows/ci.yml/badge.svg)](https://github.com/Harvindar23/tomato-live/actions/workflows/ci.yml)

A Java 25 backend for restaurant order dispatch and live rider tracking.

Tomato Live handles actor provisioning, orders, signed payments, dispatch, live tracking, and grounded order support. See [architecture](ARCHITECTURE.md).

[Open the application](https://tomato-lived.onrender.com/app/) · [API documentation](https://tomato-lived.onrender.com/docs) · [Health](https://tomato-lived.onrender.com/actuator/health) · [Deployment guide](DEPLOYMENT.md)

The public deployment uses shared test accounts and mock payments. Use fictional addresses only. The first request after inactivity may take a minute or longer. See [test accounts](#test-accounts) for the three-role delivery walkthrough.

## Run locally with Docker Compose

Set `DB_PASSWORD` to a fresh local password and `TOMATO_JWT_SECRET` to a securely generated value of at least 32 bytes in your shell or an untracked `.env` file. For example, generate a signing secret with `openssl rand -hex 32`. Then run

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
| `TOMATO_JWT_SECRET` | Required |
| `TOMATO_EVAL_ENABLED` | `false` |
| `TOMATO_PAYMENT_WEBHOOK_SECRET` | Required to verify payment webhooks |
| `TOMATO_GEMINI_API_KEY` | Optional. Enables Gemini function selection |
| `TOMATO_GEMINI_MODEL` | `gemini-3.1-flash-lite` |
| `PORT` | 8080 |

Set `JAVA_HOME` to JDK 25. Run `./mvnw verify` and then `./mvnw spring-boot:run`. On Windows use `.\mvnw.cmd`. The tests start a real HTTP server on a random port and apply Flyway migrations to the configured database. Use a disposable database for testing.

## Deployment

Build the image with `docker build -t tomato-live .`. Set the datasource variables and JWT secret through the host's secret manager. Use a private database connection, HTTPS at the edge and `/actuator/health` as the readiness check. The local Compose file is intended for development.

See [deployment and evaluator handoff](DEPLOYMENT.md) for configuration, public smoke tests, and walkthrough topics.

## Evaluator actors

Set `TOMATO_EVAL_ENABLED=true` and restart to enable `POST /api/eval/actors`. Keep this flag off in environments that hold real user data. The endpoint is intentionally unauthenticated for the competition evaluator and issues tokens only for synthetic actors created by that request.

```json
{"riders": 1, "restaurants": 1, "customers": 1, "near": {"lat": 28.6, "lng": 77.2}, "rider_capacity": 2}
```

The response contains `riders` with `id`, `token`, and `capacity`, plus `restaurants` and `customers` with `id` and `token`. Each count may range from 0 to 500. Send the returned JWT in the `Authorization: Bearer <token>` header. Tokens expire after eight hours. Admin access requires a trusted admin token, which the evaluator endpoint never creates.

## Orders

Send `POST /api/orders` with a customer token, a nonblank `Idempotency-Key` of up to 128 characters, and a JSON body.

```json
{"restaurant_id":"<restaurant UUID>","total":349.00,"delivery_lat":28.61,"delivery_lng":77.21}
```

`total` is the quoted amount for the mock checkout, expressed in major currency units with up to two decimal places. The API returns `id`, `status`, `total`, `restaurant_id`, `rider_id`, and `payment_status`. An exact retry with the same key returns the original order ID and its current state. Changing the payload under the same customer's key returns `409`. Another customer may use the same key independently.

Read the order with `GET /api/orders/{id}`. Change status with `POST /api/orders/{id}/status` using a body such as `{"status":"ACCEPTED"}`. The owning restaurant controls acceptance and readiness. Acceptance requires successful payment. The assigned rider controls pickup and delivery. The customer may cancel a placed order, and the restaurant or a registered admin may cancel before pickup.

## Payment webhook

Send `POST /api/payments/webhook` with `Content-Type: application/json` and `X-Signature: t=<unix seconds>,v1=<hex digest>`. Compute HMAC-SHA256 over the timestamp, a literal period and the exact request bytes using `TOMATO_PAYMENT_WEBHOOK_SECRET`. Use the secret supplied in the evaluator brief when deploying to the competition sandbox.

```json
{"id":"evt_1","type":"payment.succeeded","data":{"order_id":"<order UUID>","amount":349.00}}
```

A matching payment returns `200` and unlocks restaurant acceptance. Signatures outside a five-minute window return `401`. A processed event ID or a mismatched amount returns `409`. Rejected events cannot mark an order paid.

## Rider locations

Send `POST /api/riders/{id}/location` with that rider's token and a body such as `{"lat":28.61,"lng":77.21}`. Send a ping every five seconds. The API returns `204` after accepting a valid ping. Location search excludes riders who have gone 60 seconds without a ping.

## Dispatch

When an order reaches `READY`, the worker searches within 5 km of the restaurant by default. An offer holds one slot for up to 30 seconds. Each order consumes one slot until it is delivered or cancelled.

- `GET /api/riders/{id}/offers` returns currently actionable `offer_id` and `order_id` pairs for the authenticated rider.
- `POST /api/riders/{id}/offers/{offerId}/accept` confirms the assignment. The order remains `READY` until pickup. A late or already accepted offer returns `409`.
- If an offer expires, the worker releases the slot and tries the next eligible rider. Orders without an available rider stay queued.

## Live tracking

Connect to `GET /api/orders/{id}/track` with the owning customer's bearer token and `Accept: text/event-stream`. Use an SSE client that can set the Authorization header.

```text
event: tracking
data: {"order_id":"<order UUID>","status":"PICKED_UP","rider_id":"<rider UUID>","rider":{"lat":28.61,"lng":77.21},"eta_seconds":360}
```

Each connection starts with the current snapshot. Subsequent events carry new positions or statuses, and a heartbeat is sent during idle periods. Reconnect for a fresh snapshot. ETA uses geographic distance with a road-distance adjustment and a nominal speed of 25 km/h. It is absent when a current rider location is unavailable.

## Order support

Send `POST /api/support/ask` with the owning customer's token and a body such as `{"order_id":"<order UUID>","question":"Why is my order late?"}`.

The response includes an answer, current status, any available ETA, a delay reason for operational reporting, and the tool used. Open **Ask Tomato AI** on a selected order. Gemini can select `get_order_status`, `get_delay_reason` or `get_receipt`. Each answer identifies Gemini or the local fallback. History is limited to the last 20 exchanges on the selected order and clears when switching orders. The assistant does not change orders or issue refunds. The provider receives the question text. The server executes the selected tool for the authorized order and formats the answer from database facts. Without a key or on provider failure, the server selects the tool locally and returns the same response shape.

Admins can use **Check delay** in Delivery operations. The endpoint `POST /api/admin/orders/{id}/delay` uses a fixed question and only allows orders in the admin’s own workspace. Customer support requires the owning customer’s token. Restaurants and riders cannot access either endpoint.

To verify a live integration, set `TOMATO_GEMINI_API_KEY` on the server, enable the test accounts, then set `TOMATO_UI_BASE_URL` to the running app and `TOMATO_VERIFY_GEMINI=true` in the test environment. Run `npm test -- live-chat.spec.ts` from `ui/`. This makes real model requests. The test fails on local fallback, incorrect tool selection or incorrect order facts. Normal CI does not need a provider key.

## Run the simulator

Start the API with evaluator mode on. Export the same sandbox webhook secret in the simulator's shell. Python 3 and the Python standard library are sufficient.

```sh
python simulator/dispatch.py --url http://127.0.0.1:8080 --orders 300 --riders 100 --duration 120
```

The default workload is 200 orders and 100 riders. The simulator creates synthetic orders and actors in the target database, pings moving rider positions, and completes deliveries to release slots. It exits nonzero if it observes an assignment invariant violation or if orders remain undelivered after the drain window. Reported latency includes rider offer polling and acceptance. Use an isolated database for the run.

One local run submitted 300 orders over 120 seconds with 100 moving riders. All 300 were delivered, with zero observed duplicate assignments or capacity violations. Ready-to-accept latency was 0.636 seconds at p50 and 0.785 seconds at p95. This measures the loopback setup with PostgreSQL 18.6 and PostGIS 3.7.0.

On 27 December 2026, the public Render deployment at commit `b4149d2` delivered 300 of 300 synthetic orders with 100 riders and capacity two. The simulator used a 120-second submission window and allowed another 120 seconds for completion. It observed zero duplicate assignments and zero capacity violations. Median ready-to-accept time was 15.596 seconds and p95 was 18.459 seconds. This interval starts before the READY request and ends when the client receives the acceptance response. It includes network time and simulated rider polling. Measuring worker latency separately requires timestamps for the READY commit and offer creation.

## Account workspaces

The Docker image includes the React and TypeScript workspace at [`/app/`](http://localhost:8080/app/). Customers can register and sign in. An admin provisions restaurant and rider accounts. At startup, set `TOMATO_ADMIN_USERNAME` and `TOMATO_ADMIN_PASSWORD` to create the initial admin. The password must be at least 12 characters and at most 72 UTF-8 bytes. After provisioning, remove those environment variables. Changing them does not reset an existing password.

Customers select a restaurant and fetch its available dishes at `GET /api/restaurants/{restaurant}/menu`. The owner sees sold-out dishes too. A new restaurant starts with an empty menu. In **Your menu**, add a dish, edit its price, mark it sold out or restock it. Use POST on the menu path to add a dish, or PUT on that path plus `/{id}` to update it. Both accept `{"name":"Garlic bread","price":119,"available":true}`. Prices are whole rupees. Switching restaurants clears the basket.

 Account orders include an `address` and an `items` object such as `{"paneer":1,"lassi":1}` alongside the restaurant, delivery coordinates and total. The server checks the quoted ₹349 against its own prices, accepts 1–20 of each dish and saves the kitchen ticket. Evaluator actors can still use the original total-only contract.

Customers confirm a delivery address before browsing. The browser remembers one address per customer on that device. Use fictional details on shared accounts. Type a locality, landmark or six-digit PIN in the delivery address field. Choose a suggestion, check the pin and add flat or entrance details. The local search uses a compressed, filtered and deduplicated [GeoNames India postal directory](https://download.geonames.org/export/zip/IN.zip) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), with additional landmarks including [Kodichikkanahalli](https://mapcarta.com/N7617355938). These points approximate areas, not individual buildings. Tap the map to correct the pin or use device location on localhost or HTTPS. No search API, billing account or API key is required. The public [OpenStreetMap tile service](https://operations.osmfoundation.org/policies/tiles/) is best effort and subject to usage limits.

The map pin determines the delivery coordinates. The written address gives the rider entrance details. Leaflet loads street labels from OpenStreetMap over the internet. Map requests share the viewed area with the tile provider. The dashed line is straight-line distance. Riders can open directions in Google Maps. For high-volume hosting, configure an appropriate tile service before scaling.

Customer accounts place and track their own orders. Restaurant accounts accept and prepare orders addressed to their restaurant. Rider accounts share a location, accept their own offers, and update their assigned deliveries. The API enforces both role and order ownership.

### Test accounts

Open [`/app/`](http://localhost:8080/app/) after starting the app with both flags enabled. The legacy `/demo/` URL opens the same sign-in page. Credentials are documented here only.

```text
TOMATO_DEMO_ACCOUNTS_ENABLED=true
TOMATO_WORKSPACE_MOCK_PAYMENTS_ENABLED=true
```

| Role | Username | Test password |
| --- | --- | --- |
| Customer | `demo-customer` | `TomatoDemo2026!` |
| Demo Kitchen | `demo-restaurant` | `TomatoDemo2026!` |
| Slice House | `demo-pizza` | `TomatoDemo2026!` |
| Bengaluru Tiffin House | `demo-dosa` | `TomatoDemo2026!` |
| Rider | `demo-rider` | `TomatoDemo2026!` |

Use Janpath for the Delhi kitchens. For Bengaluru, use Kodichikkanahalli for both the customer and rider and sign in as demo-dosa for the restaurant. Other areas need a registered restaurant in range.

Use three tabs and sign in separately. Select Central Secretariat and go online in the rider tab, choose dishes, enter a fictional address, set the pin and simulate payment in the customer tab, then accept it and mark it ready in the matching restaurant tab. Accept the offer, confirm pickup, and update the location in the rider tab. Observe the customer's tracking view before marking the delivery complete. These are shared test accounts with their own data. They use the same UI and authorization as ordinary accounts. Disable test accounts on real deployments.

Workspace checkout is a mock. Its flag enables an authenticated customer-only payment action for the owning order. Evaluator webhooks use a separate actor scope and the evaluator's signing secret. The browser never needs the webhook secret.

For UI development, start the Spring Boot API on port 8080 and run `npm ci` followed by `npm run dev` inside `ui/`. Open the Vite URL at `/demo/`. The dev proxy forwards API requests and the tracking stream to Spring.
