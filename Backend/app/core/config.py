from pathlib import Path
from pydantic_settings import BaseSettings, SettingsConfigDict

BASE_DIR = Path(__file__).resolve().parents[2]

class Settings(BaseSettings):
    app_name: str
    debug: bool
    port: int
    database_url: str
    redis_url: str
    redis_cache_expire: int
    secret_key: str
    access_token_expire_minutes: int
    refresh_token_expire_days: int
    jwt_algorithm: str
    jwt_issuer: str
    jwt_audience: str
    encryption_key: str
    log_level: str
    smtp_host: str
    smtp_port: int
    smtp_username: str
    smtp_password: str
    smtp_sender_name: str
    smtp_sender_email: str
    password_reset_frontend_url: str
    password_reset_token_expiration_minutes: int
    model_config = SettingsConfigDict(env_file=BASE_DIR / ".env", env_file_encoding="utf-8", case_sensitive=False)

settings = Settings()