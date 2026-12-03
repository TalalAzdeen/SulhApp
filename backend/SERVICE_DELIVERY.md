# Service delivery API

Run the database migration before starting the backend. The running service's
`/openapi.json` is checked against [the delivery contract](openapi/v1-delivery.json).
The earlier contract remains a regression check for the API foundation.

- Exchange a verified Keycloak access token via `POST /v1/auth/session`.
  Use the returned local bearer token for delivery requests. Following hosted
  recovery and fresh authentication, `POST /v1/auth/recover-session` issues a
  new local session and revokes the account's previous local sessions.
- The membership list carries institution identity and roles. An active owner
  issues account-specific invitations, manages members and can delegate
  operations or finance. An active dispatcher can invite technicians to the
  dispatcher's own organization. The inviter must still hold the corresponding
  permission when the invite is accepted. Application approvals use the
  separate platform reviewer role. A database administrator provisions that
  role in the target environment. New organizations and technicians start pending.
- Obtain a quote for an eligible service before booking directly with an
  organization. A request for marketplace distribution starts without an
  engagement. Supply `Idempotency-Key` when creating either order.
- A provider acceptance and a technician acceptance are separate decisions.
  Assigning a provider establishes the engagement and a visit. The operations
  account can offer that visit to an eligible technician. Clients receive HTTP
  409 for conflicting, expired, or stale-version actions.
- When the assigned technician starts the trip, the order transition opens
  one tracking session for the assignment, with a two-hour expiry. Arrival,
  cancellation or reassignment closes the session. Opening a session stores
  no coordinates.
- The assigned technician can resume a trip via `GET /v1/orders/{order}/tracking`,
  which returns the current session and last accepted sequence without coordinates.
  The technician can send an authorized point during that trip via
  `POST /v1/orders/{order}/tracking/{session}/points`. Send a timestamp with a
  time zone, an increasing sequence, coordinates and accuracy. An exact retry
  returns HTTP 204 without altering the stored point. A stale or conflicting
  sample returns HTTP 409.
- Authorized order participants can read the active trip's latest point through
  `GET /v1/orders/{order}/tracking/location`. An inactive trip has no point.
  After reassignment the former organization and technician lose access to that
  location. The worker removes stored points after a session ends or expires.
  It checks every minute and drains full batches of 500 once per second.
  Run `python -m field_service.worker --purge-tracking` for one cleanup batch.
- `GET /v1/orders/{order}/tracking/route` estimates distance, duration, and
  geometry through the configured `OSRM_ORIGIN`. Set it to an approved HTTPS
  provider origin. HTTP loopback is allowed in local and test environments.
  A missing or older-than-two-minute point yields `awaiting_location`. A
  missing provider or invalid route yields `unavailable` without an estimate.
- A transfer uses a target provider's authorization and the customer's
  confirmation. An internal requeue uses operations authorization. Closing the
  old assignment and tracking sessions, applying changes to the order, and
  recording the event happen in the same database transaction.
- The authorized order event endpoint returns a bounded SSE batch. Reconnect
  with `Last-Event-ID` or `after=<version>` to check current access and resume.
  An unauthorized reconnect receives no events. Attachments return
  metadata. Object delivery and mobile location sharing have their own tasks.
- The customer, assigned technician and current organization can use
  `GET` and `POST /v1/orders/{order}/messages`. A provider transfer starts a
  separate thread for the replacement organization. Message creation stops
  when work ends. An order participant can open a support ticket through
  `POST /v1/orders/{order}/support-tickets` and read their own tickets there.
  The customer can submit one review after completion through
  `POST /v1/orders/{order}/review` and retrieve it with `GET` on the same path.
- The finance read endpoint is role scoped. Payment capture, billing and
  withdrawal remain independent capabilities.

The isolated integration suite covers live Keycloak email and recovery, fresh
sessions, PostgreSQL persistence, organization isolation, concurrent provider and
technician acceptance, stale quotes and offers, and reassignment.
See the [backend setup](README.md) for the test database and the
[Keycloak setup](identity/README.md) for the isolated identity environment.
