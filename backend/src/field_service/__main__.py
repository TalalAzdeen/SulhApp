import logging

import uvicorn

from .config import Settings
from .service_app import create_service_app


def main():
    settings = Settings.load()
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(name)s %(message)s")
    uvicorn.run(
        create_service_app(settings), host="127.0.0.1" if settings.environment in {"local", "test"} else "0.0.0.0",
        port=8000, access_log=False, proxy_headers=False,
    )


if __name__ == "__main__":
    main()
