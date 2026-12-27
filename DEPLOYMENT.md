# Deployment and evaluator handoff

The Docker image serves HTTP on port 8080 or the host's `PORT` value. Deploy it with a private PostgreSQL database with PostGIS installed. The database administrator may need to enable PostGIS before Flyway starts. Persist the database between releases.

## Configuration

| Setting | Deployment value |
| --- | --- |
| `SPRING_DATASOURCE_URL` | JDBC URL for the isolated evaluation database |
| `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` | Application database credentials |
| `TOMATO_JWT_SECRET` | A dedicated secret with at least 32 bytes |
| `TOMATO_PAYMENT_WEBHOOK_SECRET` | The mock webhook secret specified in the evaluator brief |
| `TOMATO_EVAL_ENABLED` | `true` on the evaluation deployment |
| `TOMATO_DEMO_ACCOUNTS_ENABLED` | `true` only where shared public test logins are wanted |
| `TOMATO_WORKSPACE_MOCK_PAYMENTS_ENABLED` | `true` for test checkout in the account-based UI |
| `TOMATO_ADMIN_USERNAME` and `TOMATO_ADMIN_PASSWORD` | Initial workspace admin. Store the password in the host's secret manager and remove these variables after provisioning |
| `TOMATO_GEMINI_API_KEY` | Optional key for model-based function selection |
| `TOMATO_GEMINI_MODEL` | A model available to that account with function calling enabled |

Keep secrets in the host's secret manager. Use HTTPS at the public edge. Enable the evaluator hook only on a deployment with synthetic data, since the hook issues tokens without a prior login. The competition's webhook secret is for its test checkout only.

The same account workspaces are served at `/app/` and `/demo/`. The demo page lists the shared test logins. Keep the demo account flag and mock checkout flag off for real operations. The project does not include a real payment-provider integration.

The reverse proxy must stream `text/event-stream` responses. Disable buffering for the tracking route and allow connections to stay open beyond the 15-second heartbeat interval.

## Verify before submitting

1. Open the public `/actuator/health`, `/docs`, and `/v3/api-docs` endpoints.
2. Run the simulator against the public URL with the evaluation database and webhook configuration.
3. Subscribe to tracking as the owning customer, move the assigned rider, and verify the subsequent SSE event. An unrelated customer should receive `403`.
4. Ask the support endpoint for order status and a delay reason. If Gemini is configured, check that `mode` reports `gemini` and the answer matches the order's verified state.
5. Confirm the host, database retention, quotas, and any cold starts can satisfy the evaluation window through January 31. Open the URL from an external network after an idle period.

The GitHub workflow verifies the container locally on its runner. A passing workflow demonstrates that the container starts and serves the API. Public availability requires a separate host.

## Walkthrough

- **Double assignment.** Follow the READY transaction into the durable queue, then the order lock, atomic slot reservation, and partial unique offer index.
- **Late acceptance.** The acceptance update evaluates the expiration against the database clock while holding the order lock. The timeout worker handles release and the next offer, and a late acceptance fails even if that worker is delayed.
- **Location throughput.** Each ping replaces one latest-position row. The GiST index narrows the search to nearby riders and a database timestamp excludes riders after 60 seconds without a ping. Benchmark shared database contention before moving ingestion to a separate store.
- **AI and verification.** Gemini selects a read-only tool for status, delay or receipt. The server checks ownership and supplies the order ID. The live chat test checks the selected reference, the outgoing order ID and the current status from the order API before checking the answer.

## Operating the hosted sandbox

Render runs the UI and API in one Docker image. Auto-deploy is off. A push runs CI, and a manual deployment releases both together. Verify the deployed commit, health and API documentation after each release. Neon stores the data separately, so rolling back the image does not undo database migrations.

Check Render instance hours and bandwidth, Neon compute hours and storage, and Gemini request quotas before a load test. The dispatch worker polls PostgreSQL while the application is running. Continuous polling can keep Neon awake. Allow idle services to sleep and account for startup time in client timeouts.

For a private deployment, use a separate database, replace the evaluation secrets and turn off evaluator actors, shared logins and mock checkout. Rotate any exposed credentials. A real checkout requires a payment provider.
