# Tomato Live architecture

## Running today

A single Spring Boot application serves HTTP requests and connects to PostgreSQL through a JDBC pool. Flyway enables PostGIS during startup. The health check includes database connectivity. The integration test executes a geographical distance query against the database, which catches missing spatial functions even when a basic connection succeeds.

Spring Security validates signed bearer JWTs and maps role claims to route permissions. Rider routes require both the rider role and a token subject matching the rider ID in the path. Admin routes require the admin role. The order service checks customer, restaurant, and rider ownership alongside the requested transition. Discovery, health and OpenAPI resources are public. The service does not use browser sessions or cookie credentials. Revisit CSRF protection if cookie authentication is introduced.

The evaluator endpoint is enabled by configuration and creates synthetic actors in a single transaction. PostgreSQL stores their stable IDs, roles, capacity and initial coordinates, while the tokens carry the actor IDs and roles. A successful location ping makes a rider eligible for nearby search. The location table stores one latest position per rider using a GiST index. Search filters by radius and a 60-second freshness window before ordering by geographic distance. The database records receipt time so client clock differences cannot prolong online status.

Order creation relies on a unique constraint on customer ID and idempotency key. If two requests arrive together, PostgreSQL allows one insert. The other request reads the committed row and compares its original order inputs. An order change locks the row before validating the transition. That prevents two concurrent requests from applying transitions based on the same stale status. The change and its history entry commit together.

## Dispatch boundary

The order transaction persists the READY transition and a dispatch job together. A scheduled worker claims due jobs with `FOR UPDATE SKIP LOCKED`. A crashed worker's transaction rolls back and releases the job lock. There is one job per order, and it carries the time at which the worker may act again.

The worker locks the order, finds nearby online riders with spare slots, then reserves capacity and creates an offer in one transaction. A database check constrains the rider's occupied slots to their capacity, and a partial unique index constrains live offers to one per order. Offers reserve capacity immediately. Acceptance converts the reservation into an assignment without changing the occupied count. Delivery, cancellation, and expiry release the slot.

Acceptance and timeout take the order lock before changing an offer. Acceptance checks expiration against the database clock at the update, so delayed cleanup cannot extend the 30-second window. Slot reservation skips riders whose rows another transaction has locked. Under contention the worker may briefly choose the next nearest eligible rider or retry. Capacity enforcement applies across worker processes.

One PostgreSQL instance keeps order state and capacity reservations in the same transaction. The trade-off is that location updates compete with dispatch for database resources. Measure location write throughput and dispatch latency together before introducing a separate location store.

## Live tracking

SSE sends a snapshot as soon as the owning customer connects. Once a second the gateway reads changed state for subscribed orders using one batched query and emits only snapshots that differ from the last update. Each application instance keeps its own connections and reads committed data. Clients recover from a disconnect by reconnecting for the latest snapshot.

The ETA uses two legs before pickup and one after pickup. A geographic distance multiplier and nominal rider speed approximate road travel. Delivery resolves the estimate to zero, and a stale rider position clears the estimate. The estimate excludes traffic and turn-by-turn routing.

## Support tools

The support endpoint checks ownership before sending the question to the optional Gemini tool selector. The server checks scope and screens for unrelated, private and action requests before routing. It permits only read operations for status, delay and receipt. A separate help decision rejects unsupported questions. Text screening is a usability filter. The security boundary is the authenticated role, order ownership or admin workspace, and the fixed set of server-side queries. The model has no write tools, and arbitrary model text never becomes a response. The server binds the selected tool to the authorized order, reads its location, status and payment facts in a consistent database snapshot, and formats the response. The model cannot supply an order ID or a status. If the provider is unavailable, the local tool selector uses the same facts and response formatting.

## Verification

GitHub Actions runs Maven verification against PostGIS and starts the Compose stack for HTTP smoke tests. The integration suite covers concurrent idempotency retries, parallel dispatch workers, competing accepts, late accepts, webhook replay, ownership, and SSE updates. The simulator exercises payment, rider pings, dispatch, acceptance, pickup, and delivery in one workload.

## Account boundaries

Login maps a password-backed account to one actor and signs that actor's role into the token. Passwords are stored as BCrypt hashes. Customer registration always creates a customer. Workspace admins provision restaurant and rider accounts. Requests derive the actor ID from the JWT and check both its role and the order's owner, restaurant, or assigned rider. The UI renders the signed-in role's workspace.

Workspace accounts, shared demo accounts, and evaluator actors have separate data scopes. Order creation and dispatch only match actors in the same scope. Signed evaluator webhooks can pay evaluator orders. The optional account checkout requires the owning customer and records its own mock event. Separate event sources prevent the evaluator from reserving an account checkout's event ID.

## Menu ownership and checkout

Each dish belongs to one restaurant. Writes require both the restaurant role and matching identity. The database scopes item IDs and case-insensitive dish names by restaurant. Customer reads enforce the same data scope as order creation and filter out unavailable items.

Checkout takes a shared lock on available dishes for the selected kitchen until the order commits. This lets checkouts run concurrently while edits wait for the ticket to be saved. The trade-off is that even edits to unrelated available dishes in that kitchen may wait briefly. For larger menus, narrow the lock to the requested rows.

The order stores the kitchen ticket, total and a sorted representation of dish IDs and quantities. A retry with the original key checks the saved request first. This preserves the original response after a rename, price change or sellout. A fresh order must pass current availability and price checks. The evaluator's original total-only contract remains available to evaluator actors.

## Delivery coverage

The authenticated customer sends a confirmed pin to POST /api/restaurants/nearby. PostGIS filters restaurants in the same account scope to those with an available dish within 7 km, using a GiST geography index. Distance ordering happens before the 100-result limit. Checkout repeats the same radius check for new account orders. Retries are resolved first, and total-only evaluator orders keep their original contract. The delivery radius is independent of the rider dispatch radius.

Search runs in the browser with a lazy-loaded compressed postal directory. The browser remembers one destination per account in local storage. Changing the search clears the pending pin. A confirmed change resets the menu and basket. Device location and map selection remain available without the directory.
