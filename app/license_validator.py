"""Independent demo license validation service, mounted under /license-validator."""

import hmac
from contextlib import closing

from fastapi import Depends, FastAPI, Request
from fastapi.responses import JSONResponse
from fastapi.security import APIKeyHeader
from pydantic import BaseModel, ConfigDict, Field

from .db import connect
from .models import Error

# Fixed, public service credential for the isolated M1 educational exercise.
# It is NOT a customer JWT and is not used to sign or decrypt anything.
LAB_LICENSE_SERVICE_API_KEY = "SIMA_LICENSE_VALIDATOR_KEY"
SERVICE_KEY = APIKeyHeader(name="X-API-Key", auto_error=False)


class LicenseValidationRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    game_id: int = Field(gt=0, examples=[1001])
    license_key: str = Field(min_length=1, max_length=120,
                             examples=["SIMA-00000065-00001389-000003E9"])


class LicenseValidationResult(BaseModel):
    valid: bool
    game_id: int | None = None
    game_title: str | None = None


class ServiceError(Exception):
    def __init__(self, status_code: int, error: str, message: str):
        self.status_code = status_code
        self.error = error
        self.message = message


def create_license_validator_app(*, db_path: str) -> FastAPI:
    """A separate OpenAPI/Swagger contract on the existing FastAPI server."""
    app = FastAPI(
        title="SIMA Store License Validator",
        version="1.0.0",
        description="Educational service API for validating fictional purchased game keys. "
                    "Authentication uses a fixed demonstration service API key, "
                    "independent from customer JWT sessions.",
        docs_url="/api/docs",
        redoc_url=None,
        openapi_url="/api/openapi.json",
        openapi_tags=[{"name": "Licenses", "description": "Validate demo digital game keys"}],
    )
    app.openapi_version = "3.0.3"

    @app.exception_handler(ServiceError)
    async def service_error(_request: Request, exc: ServiceError):
        return JSONResponse(status_code=exc.status_code,
                            content={"error": exc.error, "message": exc.message})

    def require_service_key(api_key: str | None = Depends(SERVICE_KEY)) -> None:
        if api_key is None:
            raise ServiceError(401, "UNAUTHORIZED", "Service API key required")
        if not hmac.compare_digest(api_key, LAB_LICENSE_SERVICE_API_KEY):
            raise ServiceError(403, "FORBIDDEN", "Invalid service API key")

    @app.post(
        "/api/licenses/validate",
        response_model=LicenseValidationResult,
        tags=["Licenses"],
        summary="Validate a demo game license",
        description="Checks whether the provided fictional activation key was issued "
                    "for the specified game. Returns valid=false for unknown or mismatched "
                    "keys; does not require a customer JWT. For training only.",
        responses={401: {"model": Error}, 403: {"model": Error}},
    )
    def validate_license(
        data: LicenseValidationRequest,
        _service: None = Depends(require_service_key),
    ) -> LicenseValidationResult:
        with closing(connect(db_path)) as db:
            record = db.execute("""SELECT oi.game_id, g.title AS game_title
                FROM order_items AS oi
                JOIN games AS g ON g.id = oi.game_id
                WHERE oi.license_key = ? AND oi.game_id = ? LIMIT 1""",
                (data.license_key, data.game_id)).fetchone()
        if record is None:
            return LicenseValidationResult(valid=False)
        return LicenseValidationResult(valid=True, game_id=record["game_id"],
                                       game_title=record["game_title"])

    return app
