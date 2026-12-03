from datetime import datetime
from typing import Annotated, Literal
from uuid import UUID

from pydantic import AwareDatetime, BaseModel, ConfigDict, Field, StringConstraints, ValidationInfo, field_validator
from pydantic_core import PydanticCustomError

Text = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=180)]
Code = Annotated[str, StringConstraints(pattern=r"^[a-z0-9]+(-[a-z0-9]+)*$", max_length=60)]
Latitude = Annotated[float, Field(ge=-90, le=90)]
Longitude = Annotated[float, Field(ge=-180, le=180)]
Role = Literal["operations", "finance", "technician"]


class Payload(BaseModel):
    model_config = ConfigDict(extra="forbid")


class Profile(Payload):
    display_name: Text


class Address(Payload):
    label: Text
    district_code: Code
    street: Text
    latitude: Latitude
    longitude: Longitude


class Organization(Payload):
    slug: Code
    display_name: Text


class Invitation(Payload):
    user_id: UUID
    role: Role


class AcceptInvitation(Payload):
    token: Annotated[str, StringConstraints(min_length=20, max_length=128)]


class Preference(Payload):
    available: bool
    service_id: UUID
    area_id: UUID
    starts_at: AwareDatetime
    ends_at: AwareDatetime
    latitude: Latitude | None = None
    longitude: Longitude | None = None

    @field_validator("ends_at")
    @classmethod
    def end_follows_start(cls, end: datetime, info: ValidationInfo) -> datetime:
        start = info.data.get("starts_at")
        if start is not None and end <= start:
            raise PydanticCustomError("availability_end_before_start", "End time must be later than start time")
        return end


class Quote(Payload):
    organization_id: UUID
    service_id: UUID
    district_code: Code
    scheduled_at: AwareDatetime


class NewOrder(Payload):
    service_type_id: UUID
    address_id: UUID
    scheduled_at: AwareDatetime
    quote_id: UUID | None = None


class Offer(Payload):
    service_id: UUID


class TechnicianOffer(Payload):
    membership_id: UUID


class Transition(Payload):
    status: Literal["en_route", "arrived", "in_progress", "completed", "cancelled"]
    expected_version: Annotated[int, Field(gt=0)]


class Reassign(Payload):
    reason: Text
    expected_version: Annotated[int, Field(gt=0)]
    provider_offer_id: UUID | None = None


class Reschedule(Payload):
    scheduled_at: AwareDatetime
    expected_version: Annotated[int, Field(gt=0)]


class Extra(Payload):
    item_key: Code
    amount_minor: Annotated[int, Field(ge=0, le=100_000_000)]


class ExtraDecision(Payload):
    version: Annotated[int, Field(gt=0)]
    amount_minor: Annotated[int, Field(ge=0, le=100_000_000)]
    decision: Literal["accepted", "rejected"]


class OrderResult(BaseModel):
    id: UUID
    reference: UUID
    status: str
    version: int
    scheduled_at: datetime | None
    organization_id: UUID | None
    amount_minor: int | None
    currency: str | None
