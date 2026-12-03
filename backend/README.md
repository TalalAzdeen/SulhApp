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

## إشعارات Moyasar التجريبية

يستقبل `POST /v1/payments/moyasar/test-webhook` حدث `payment_paid` في بيئة
الاختبار. يقرأ الخادم `MOYASAR_TEST_SECRET_KEY` و`MOYASAR_TEST_WEBHOOK_SECRET`
من البيئة. يتطلب الإشعار السر المطابق و`live: false`. تؤخذ حالة الدفع ومبلغه
وعملته من استعلام مباشر لدى Moyasar. يجب أن يطابق معرّف الدفع مرجعًا مسجلًا
مسبقًا للمؤسسة والطلب، وأن يطابق `metadata.order_id` في الدفعة معرّف ذلك الطلب.

يسجل التحقق الناجح التأكيد والرسم والإشعار الداخلي ذريًا. تكرار حدث الدفع أو
وصول حدث جديد للعملية نفسها يحفظ أثرًا ماليًا واحدًا. تظل نقطة الاستقبال معطلة
قبل ضبط مفاتيح الاختبار، ويرفض إعداد الخادم مفاتيح الإنتاج لهذا المسار.
عند مطالبة Moyasar بتوثيق نقطة الاستقبال، يتحقق الخادم من سر
`webhook_verification` ثم يرسل رمز التوثيق إلى واجهة المزود باستخدام مفتاح الاختبار.

[سياسة الرسوم التجريبية](../docs/ontolink/sandbox-payment-policy-ar.md) ·
[مرجع الاستعلام عن الدفع](https://docs.moyasar.com/api/payments/02-fetch-payment) ·
[توثيق نقطة الاستقبال](https://docs.moyasar.com/api/other/webhooks/verify-webhook)
