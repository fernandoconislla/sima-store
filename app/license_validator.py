"""Independent M1 demo license validator, included in the main store OpenAPI."""

import hmac
from contextlib import closing

from fastapi import APIRouter, Depends
from fastapi.security import APIKeyHeader
from pydantic import BaseModel, ConfigDict, Field

from .db import connect
from .demo_examples import ALICE_LICENSE_REQUEST_EXAMPLE, ALICE_LICENSE_RESULT_EXAMPLE
from .models import Error

# Deliberately public fixed credential for the OWASP Mobile M1 lab.
# It is not a customer JWT and does not sign or encrypt license keys.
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


def create_license_validator_router(*, db_path: str) -> APIRouter:
    """Add the validator to the main API without changing its existing URL."""
    router = APIRouter(prefix="/license-validator", tags=["License Validator"])

    def require_service_key(api_key: str | None = Depends(SERVICE_KEY)) -> None:
        if api_key is None:
            raise ServiceError(401, "UNAUTHORIZED", "Service API key required")
        if not hmac.compare_digest(api_key, LAB_LICENSE_SERVICE_API_KEY):
            raise ServiceError(403, "FORBIDDEN", "Invalid service API key")

    @router.post(
        "/api/licenses/validate",
        response_model=LicenseValidationResult,
        summary="Validate a demo game license",
        description="Checks whether the provided fictional activation key was issued "
                    "for the specified game. Returns valid=false for unknown or mismatched "
                    "keys; does not require a customer JWT. For training only.",
        responses={401: {"model": Error}, 403: {"model": Error}},
        openapi_extra={
            "requestBody": {"content": {"application/json": {
                "example": ALICE_LICENSE_REQUEST_EXAMPLE}}},
            "responses": {"200": {"content": {"application/json": {
                "example": ALICE_LICENSE_RESULT_EXAMPLE}}}},
        },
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

    return router
