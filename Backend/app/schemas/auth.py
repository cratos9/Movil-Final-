from uuid import UUID
from pydantic import BaseModel, ConfigDict, EmailStr, Field, model_validator
from datetime import datetime

class UserRegister(BaseModel):

    username: str = Field(min_length=3, max_length=50)
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)
    confirm_password: str = Field(min_length=8, max_length=128)
    full_name: str = Field(min_length=2, max_length=160)

    @model_validator(mode="after")
    def validate_passwords(self):
        if self.password != self.confirm_password:
            raise ValueError("Las contraseñas no coinciden")
        return self

class UserLogin(BaseModel):

    email: EmailStr
    password: str = Field(min_length=1, max_length=128)

class LoginUserData(BaseModel):

    model_config = ConfigDict(from_attributes=True)

    id: UUID
    username: str
    email: EmailStr
    full_name: str
    profile_picture: str | None
    phone: str | None
    bio: str | None

class LoginResponse(BaseModel):

    user: LoginUserData
    access_token: str
    refresh_token: str
    expiration: int
    
class UserProfileResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: UUID
    username: str
    email: EmailStr
    full_name: str
    profile_picture: str | None
    phone: str | None
    bio: str | None
    is_verified: bool
    created_at: datetime

class UserProfileUpdate(BaseModel):
    full_name: str | None = Field(default=None, min_length=2, max_length=160)
    phone: str | None = Field(default=None, max_length=30)
    bio: str | None = Field(default=None, max_length=500)

class RefreshTokenRequest(BaseModel):
    refresh_token: str = Field(min_length=1)

class RefreshTokenResponse(BaseModel):
    access_token: str
    refresh_token: str
    expiration: int

class ProfileImageResponse(BaseModel):
    message: str
    image_url: str

class ChangePasswordRequest(BaseModel):
    current_password: str = Field(min_length=1, max_length=128)
    new_password: str = Field(min_length=8, max_length=128)
    confirm_password: str = Field(min_length=8, max_length=128)

    @model_validator(mode="after")
    def validate_passwords(self):
        if self.new_password != self.confirm_password:
            raise ValueError("Las nuevas contraseñas no coinciden")

        if self.current_password == self.new_password:
            raise ValueError("La nueva contraseña debe ser diferente a la actual")

        return self
    
class PublicUserProfileResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: UUID
    username: str
    full_name: str
    profile_picture: str

class ForgotPasswordRequest(BaseModel):
    email: EmailStr

class ForgotPasswordResponse(BaseModel):
    message: str

class ResetPasswordRequest(BaseModel):
    token: str = Field(min_length=1)
    new_password: str = Field(min_length=8, max_length=128)

class ResetPasswordResponse(BaseModel):
    message: str