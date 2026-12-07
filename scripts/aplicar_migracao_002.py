"""Aplica a migração de aprovação e perfil ao PostgreSQL configurado no .env."""
from pathlib import Path
from urllib.parse import urlsplit

from dotenv import dotenv_values
import psycopg

ROOT = Path(__file__).resolve().parent.parent
config = dotenv_values(ROOT / ".env")
url = urlsplit(config["DB_URL"].removeprefix("jdbc:"))
sql = (ROOT / "database/002_aprovacao_perfil.sql").read_text(encoding="utf-8")

with psycopg.connect(
    host=url.hostname,
    port=url.port or 5432,
    dbname=url.path.lstrip("/"),
    user=config["DB_USER"],
    password=config["DB_PASSWORD"],
    sslmode="require",
    connect_timeout=15,
) as connection:
    with connection.cursor() as cursor:
        cursor.execute(sql)
        cursor.execute("""
            SELECT column_default FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'usuarios'
              AND column_name = 'status'
        """)
        default = cursor.fetchone()
        if not default or "PENDENTE" not in (default[0] or ""):
            raise RuntimeError("O padrão PENDENTE não foi aplicado.")

print("Migração 002 aplicada: novos usuários iniciam como PENDENTE.")
