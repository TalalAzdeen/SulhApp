from datetime import datetime, timezone
from http.client import HTTPException
import json
from typing import Annotated, Literal
from urllib.request import HTTPRedirectHandler, ProxyHandler, build_opener

from pydantic import BaseModel, Field

from .service_models import Latitude, Longitude

Coordinate = tuple[Longitude, Latitude]
Measurement = Annotated[float, Field(ge=0, allow_inf_nan=False)]
MAX_BYTES = 256 * 1024


class Geometry(BaseModel):
    type: Literal["LineString"]
    coordinates: Annotated[list[Coordinate], Field(min_length=2, max_length=5000)]


class ProviderRoute(BaseModel):
    distance: Measurement
    duration: Measurement
    geometry: Geometry


class Estimate(BaseModel):
    distance_meters: Measurement
    duration_seconds: Measurement
    geometry: Geometry
    estimated_at: datetime
    provider: Literal["osrm"] = "osrm"


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, request, file, code, message, headers, new_url):
        return None


def estimate_route(origin: str, start: Coordinate, end: Coordinate) -> Estimate | None:
    pair = f"{start[0]:.6f},{start[1]:.6f};{end[0]:.6f},{end[1]:.6f}"
    url = f"{origin}/route/v1/driving/{pair}?overview=simplified&geometries=geojson"
    try:
        with build_opener(ProxyHandler({}), NoRedirect()).open(url, timeout=2) as response:
            raw = response.read(MAX_BYTES + 1)
        if len(raw) > MAX_BYTES:
            return None
        result = json.loads(raw)
        if not isinstance(result, dict) or result.get("code") != "Ok":
            return None
        route = ProviderRoute.model_validate(result["routes"][0])
    except (OSError, HTTPException, ValueError, KeyError, IndexError, TypeError):
        return None
    return Estimate(distance_meters=route.distance, duration_seconds=route.duration,
                    geometry=route.geometry, estimated_at=datetime.now(timezone.utc))
