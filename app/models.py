"""Modelos compartidos por validación de FastAPI y especificación Swagger."""
from typing import Literal
from pydantic import BaseModel, ConfigDict, Field, field_validator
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
            raise ValueError("Correo electrónico inválido") from exc


class LoginRequest(StrictModel):
    email: str = Field(min_length=3, max_length=254, examples=["alice@sima-store.test"], json_schema_extra={"format": "email"})
    password: str = Field(min_length=1, max_length=128, json_schema_extra={"writeOnly": True})

    @field_validator("email")
    @classmethod
    def valid_email(cls, email: str) -> str:
        return RegisterRequest.valid_email(email)


class User(StrictModel):
    id: int
    name: str
    email: str


class Token(StrictModel):
    token: str
    token_type: Literal["Bearer"] = "Bearer"
    expires_in: int = 86400


class Game(StrictModel):
    id: int
    title: str
    price: float
    currency: Literal["PEN"] = "PEN"
    image: str


class GameDetail(Game):
    description: str
    platform: str


class OrderItem(StrictModel):
    game_id: int
    title: str
    price: float


class Order(StrictModel):
    id: int
    total: float
    currency: Literal["PEN"] = "PEN"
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


class CreateOrderRequest(StrictModel):
    game_ids: list[int] = Field(min_length=1, max_length=20, examples=[[1001, 1002]])

    @field_validator("game_ids")
    @classmethod
    def unique_positive_ids(cls, ids: list[int]) -> list[int]:
        if any(isinstance(gid, bool) or gid <= 0 for gid in ids):
            raise ValueError("Los IDs deben ser enteros positivos")
        if len(ids) != len(set(ids)):
            raise ValueError("No repitas videojuegos en una compra")
        return ids


class Error(StrictModel):
    error: str
    message: str
