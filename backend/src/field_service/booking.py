from collections import defaultdict
from typing import Annotated
from uuid import UUID
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

from fastapi import APIRouter, Depends, HTTPException
from pydantic import Field, field_validator, model_validator

from .access import authenticated_exchange, require_role
from .catalog_admin import CATALOG_ROLES
from .service_models import Payload


class WorkingPeriod(Payload):
    weekday: Annotated[int, Field(ge=1, le=7)]
    opens_minute: Annotated[int, Field(ge=0, le=1439)]
    closes_minute: Annotated[int, Field(ge=1, le=1440)]


class BookingSettings(Payload):
    timezone: Annotated[str, Field(max_length=64)]
    capacity: Annotated[int, Field(ge=1, le=1000)]
    hours: Annotated[list[WorkingPeriod], Field(max_length=42)]

    @field_validator("timezone")
    @classmethod
    def validate_timezone(cls, timezone):
        try:
            ZoneInfo(timezone)
        except (ZoneInfoNotFoundError, ValueError):
            raise ValueError("Use an IANA timezone") from None
        return timezone

    @model_validator(mode="after")
    def validate_hours(self):
        days = defaultdict(list)
        for period in self.hours:
            days[period.weekday].append((period.opens_minute, period.closes_minute))
        for periods in days.values():
            end = 0
            for opens, closes in sorted(periods):
                if opens < end or closes <= opens:
                    raise ValueError("Working periods must have positive length and cannot overlap")
                end = closes
        return self


def lock_booking(db, organization):
    # A transaction-level lock also serializes the first settings write.
    db.execute("SELECT pg_advisory_xact_lock(hashtextextended(%s, 1407))", (str(organization),))


def booking_router(settings):
    router = APIRouter(prefix="/v1/organizations")
    context = Depends(authenticated_exchange(settings), scope="function")

    @router.get("/{organization}/booking-settings", response_model=BookingSettings | None)
    def read_booking_settings(organization: UUID, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, CATALOG_ROLES, lock=True)
        return db.execute("""
            SELECT s.timezone,s.capacity,coalesce((
                SELECT jsonb_agg(jsonb_build_object('weekday',weekday,'opens_minute',opens_minute,
                    'closes_minute',closes_minute) ORDER BY weekday,opens_minute)
                FROM organization_working_hours h WHERE h.organization_id=s.organization_id
            ),'[]'::jsonb) AS hours
            FROM organization_booking_settings s WHERE s.organization_id=%s
        """, (organization,)).fetchone()

    @router.put("/{organization}/booking-settings", response_model=BookingSettings)
    def save_booking_settings(organization: UUID, payload: BookingSettings, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, CATALOG_ROLES, lock=True)
        if not db.execute("SELECT 1 FROM pg_timezone_names WHERE name=%s", (payload.timezone,)).fetchone():
            raise HTTPException(422)
        lock_booking(db, organization)
        db.execute("""
            INSERT INTO organization_booking_settings (organization_id,timezone,capacity) VALUES (%s,%s,%s)
            ON CONFLICT (organization_id) DO UPDATE SET timezone=EXCLUDED.timezone,capacity=EXCLUDED.capacity
        """, (organization, payload.timezone, payload.capacity))
        db.execute("DELETE FROM organization_working_hours WHERE organization_id=%s", (organization,))
        with db.cursor() as cursor:
            cursor.executemany("""
                INSERT INTO organization_working_hours (organization_id,weekday,opens_minute,closes_minute)
                VALUES (%s,%s,%s,%s)
            """, [(organization, h.weekday, h.opens_minute, h.closes_minute) for h in payload.hours])
        return payload

    return router
