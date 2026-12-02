from pathlib import Path

import psycopg

from .config import Settings


def seed(settings: Settings, path: Path):
    if settings.environment not in {"local", "test"}:
        raise ValueError("Synthetic data is restricted to local and test environments")
    with psycopg.connect(settings.database_url) as db:
        db.execute(path.read_text(encoding="utf-8"), prepare=False)


if __name__ == "__main__":
    import sys

    if len(sys.argv) != 2:
        raise SystemExit("Usage: python -m field_service.seed db/demo_seed.sql")
    seed(Settings.load(), Path(sys.argv[1]))
