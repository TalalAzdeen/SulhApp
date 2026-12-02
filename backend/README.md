# Field Service Backend

Run Python 3.12, PostgreSQL 16 and the commands below from this directory.

```sh
python3 -m venv .venv
. .venv/bin/activate
python -m pip install -e '.[test]'
docker compose up -d --wait postgres
set -a
. ./.env.local.example
set +a
python -m field_service.migrate
python -m field_service.seed db/demo_seed.sql
python -m field_service
```

A native PostgreSQL instance can be used with the corresponding `DATABASE_URL`.
`GET /health/live`, `GET /health/ready`, and `GET /v1/version` are available at
`http://127.0.0.1:8000`. Readiness checks the configured database. The versioned
shape is checked against [OpenAPI](openapi/v1.json). Run
`python -m field_service.worker` in a second shell with the same settings to
process recorded order events. Its projection is local to the database.

Start a separate test database before running the integration checks.

```sh
docker compose --profile test up -d --wait postgres-test
set -a
. ./.env.test.example
set +a
TEST_DATABASE_URL="$DATABASE_URL" python -m unittest discover -s tests -v
```

The tests create and remove isolated schemas in the database named explicitly by
`TEST_DATABASE_URL`. Optional `PG_TEST_BIN` points to a PostgreSQL binary
directory with `pg_dump` and `pg_restore` for the backup and restore test.
That test needs a test role that can create and delete a temporary database.

The HTTP request limiter uses a bounded, per-process client-IP counter pending
application identity and deployment-level quotas. The sample PostgreSQL
credentials are for loopback development. Set protected, environment-specific
values for deployed services.
