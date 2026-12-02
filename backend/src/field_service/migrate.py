import hashlib
import re
import sys
from pathlib import Path

import psycopg

from .config import Settings

MIGRATION_NAME = re.compile(r"^(\d{3})_[a-z0-9_]+\.sql$")
MIGRATION_LOCK = 713_192_401


def migration_directory() -> Path:
    source = Path(__file__).resolve().parents[2] / "db" / "migrations"
    return source if source.is_dir() else Path(sys.prefix) / "share/field-service/migrations"


def migrate(database_url: str, directory: Path) -> list[int]:
    files = {}
    for path in sorted(directory.glob("*.sql")):
        match = MIGRATION_NAME.fullmatch(path.name)
        if not match:
            raise ValueError(f"Invalid migration name: {path.name}")
        number = int(match[1])
        if number in files:
            raise ValueError(f"Duplicate migration version {number}")
        files[number] = (path.name, path.read_bytes())
    if not files or list(files) != list(range(1, len(files) + 1)):
        raise ValueError("Migration versions must be contiguous, starting at 001")

    applied_now = []
    with psycopg.connect(database_url) as db:
        db.execute("SELECT pg_advisory_xact_lock(%s)", (MIGRATION_LOCK,))
        db.execute("""
            CREATE TABLE IF NOT EXISTS schema_migrations (
                version integer PRIMARY KEY,
                filename text NOT NULL,
                sha256 text NOT NULL,
                applied_at timestamptz NOT NULL DEFAULT now()
            )
        """)
        applied = {
            version: (name, checksum)
            for version, name, checksum in db.execute(
                "SELECT version, filename, sha256 FROM schema_migrations ORDER BY version"
            )
        }
        if list(applied) != list(range(1, len(applied) + 1)):
            raise ValueError("Database migration history is not contiguous")
        for version, (name, stored_hash) in applied.items():
            if version not in files:
                raise ValueError(f"Database migration {version} missing from source")
            current_name, sql = files[version]
            if (current_name, hashlib.sha256(sql).hexdigest()) != (name, stored_hash):
                raise ValueError(f"Applied migration {version} has changed")
        for version, (name, sql) in files.items():
            if version in applied:
                continue
            db.execute(sql.decode("utf-8"), prepare=False)
            db.execute(
                "INSERT INTO schema_migrations (version, filename, sha256) VALUES (%s, %s, %s)",
                (version, name, hashlib.sha256(sql).hexdigest()),
            )
            applied_now.append(version)
    return applied_now


if __name__ == "__main__":
    print("Applied migrations:", migrate(Settings.load().database_url, migration_directory()))
