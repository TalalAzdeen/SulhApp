# Identity provider

Keycloak is the reference OpenID Connect provider for local verification.
Its hosted login supports authorization code with PKCE, email verification and
password recovery through SMTP. An independently operated deployment requires
maintenance and monitoring. A managed OIDC service can replace it after its
discovery, claims, audience and email workflows are verified.

The test realm binds to a loopback deployment and redirects only to the
test callback. Use a separate HTTPS realm and approved SMTP provider in staging
and production. Configure `OIDC_ISSUER` with the realm issuer, and
`OIDC_AUDIENCE=field-service-api` with the access-token audience marker.
Configure email verification and account recovery in the realm, and use RS256
signing. The backend authenticates verified provider tokens, issues short-lived
local bearer sessions, and stores their hashes. Exchanging the same token ID
again returns a conflict. Logout revokes the local session.

The live-provider integration test is opt-in. Point `KEYCLOAK_TEST_URL`,
`KEYCLOAK_TEST_ADMIN` and `KEYCLOAK_TEST_PASSWORD` at an isolated local
Keycloak dev server. Install `aiosmtpd==1.4.6` for the local email sink.
Supply the isolated PostgreSQL URL as `TEST_DATABASE_URL`. For a local test CA, set `KEYCLOAK_TEST_CA` and `SSL_CERT_FILE` to its public certificate. The test creates a
unique realm and sends only to the local SMTP sink. It deletes the realm on
exit.
