"""Authentication routes – registration, login, and current user profile."""

from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, status

from models.schemas import TokenResponse, UserCreate, UserLogin, UserResponse
from services.auth_service import auth_service
from services.firebase_service import firebase_service

router = APIRouter(prefix="/api/auth", tags=["Auth"])


@router.post("/register", response_model=UserResponse, status_code=status.HTTP_201_CREATED)
async def register(payload: UserCreate) -> UserResponse:
    """Register a new user account."""
    existing = firebase_service.get_user_by_email(payload.email)
    if existing is not None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Email is already registered",
        )

    password_hash = auth_service.hash_password(payload.password)
    user_doc = firebase_service.create_user(
        {
            "email": payload.email,
            "name": payload.name,
            "phone": payload.phone,
            "language": payload.language,
            "password_hash": password_hash,
        }
    )

    return UserResponse(
        id=user_doc["id"],
        email=user_doc["email"],
        name=user_doc["name"],
        phone=user_doc["phone"],
        language=user_doc["language"],
        created_at=user_doc["created_at"],
    )


@router.post("/login", response_model=TokenResponse)
async def login(payload: UserLogin) -> TokenResponse:
    """Authenticate a user and return a JWT access token."""
    user = firebase_service.get_user_by_email(payload.email)
    if user is None or not auth_service.verify_password(
        payload.password, user.get("password_hash", "")
    ):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid email or password",
            headers={"WWW-Authenticate": "Bearer"},
        )

    access_token = auth_service.create_access_token(
        data={"sub": user["id"], "email": user["email"]}
    )
    return TokenResponse(access_token=access_token, token_type="bearer")


@router.get("/me", response_model=UserResponse)
async def get_me(current_user: dict = Depends(auth_service.get_current_user)) -> UserResponse:
    """Return the profile of the currently authenticated user."""
    return UserResponse(
        id=current_user["id"],
        email=current_user["email"],
        name=current_user["name"],
        phone=current_user["phone"],
        language=current_user.get("language", "hi"),
        created_at=current_user["created_at"],
    )
