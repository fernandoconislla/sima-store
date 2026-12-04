"""Shared models for FastAPI validation and Swagger/OpenAPI."""
from typing import Literal
from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator
from email_validator import validate_email, EmailNotValidError


class StrictModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


class RegisterRequest(StrictModel):
    name: str = Field(min_length=2, max_length=80, examples=["Ana"])
    email: str = Field(min_length=3, max_length=254, examples=["ana@example.com"], json_schema_extra={"format": "email"})
    password: str = Field(min_length=8, max_length=128, json_schema_extra={"writeOnly": True})

    @field_validator("email")
    @classmethod
    def valid_email(cls, email: str) -> str:
        try:
            return validate_email(email, check_deliverability=False, test_environment=True).normalized.lower()
        except EmailNotValidError as exc:
            raise ValueError("Invalid email address") from exc


class LoginRequest(StrictModel):
    email: str = Field(min_length=3, max_length=254, examples=["alice@sima-store.test"], json_schema_extra={"format": "email"})
    password: str = Field(min_length=1, max_length=128, examples=["SimaStoreDemo!"], json_schema_extra={"writeOnly": True})

    @field_validator("email")
    @classmethod
    def valid_email(cls, email: str) -> str:
        return RegisterRequest.valid_email(email)


class User(StrictModel):
    id: int
    name: str
    email: str


class UserProfile(User):
    """Seven profile fields returned only to the JWT-authenticated account owner."""
    phone: str | None
    billing_address: str | None
    date_of_birth: str | None
    last_login_ip: str | None


class Token(StrictModel):
    token: str
    token_type: Literal["Bearer"] = "Bearer"
    expires_in: int = 86400


class Game(StrictModel):
    id: int
    title: str
    price: float
    currency: Literal["USD"] = "USD"
    image: str


class GameOffer(StrictModel):
    platform: str
    price: float
    currency: Literal["USD"] = "USD"
    available: int


class GameDetail(Game):
    description: str
    platform: str
    offers: list[GameOffer]


class OrderItem(StrictModel):
    game_id: int
    title: str
    price: float
    platform: str


class Order(StrictModel):
    id: int
    total: float
    currency: Literal["USD"] = "USD"
    created_at: str
    items: list[OrderItem]


class LibraryItem(StrictModel):
    game_id: int
    title: str
    platform: str
    image: str
    license_key: str
    order_id: int
    purchased_at: str


class PurchaseLine(StrictModel):
    game_id: int = Field(gt=0)
    platform: Literal["PS5", "Xbox Series X|S", "PC"] = "PS5"
    quantity: int = Field(ge=1, le=20)


class CreateOrderRequest(StrictModel):
    # Legacy Android contract: repeated IDs buy repeated PS5 licenses.
    game_ids: list[int] | None = Field(default=None, min_length=1, max_length=20, examples=[[1005]])
    # Reseller contract: quantity and platform for each line item.
    items: list[PurchaseLine] | None = Field(default=None, min_length=1, max_length=20)

    @model_validator(mode="after")
    def validate_cart(self):
        if (self.game_ids is None) == (self.items is None):
            raise ValueError("Supply exactly one of game_ids or items")
        if self.game_ids is not None:
            if any(isinstance(gid, bool) or gid <= 0 for gid in self.game_ids):
                raise ValueError("Game IDs must be positive integers")
        elif sum(line.quantity for line in self.items) > 20:
            raise ValueError("Maximum 20 licenses per order")
        return self


class Error(StrictModel):
    error: str
    message: str
