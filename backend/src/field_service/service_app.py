from .accounts import account_router
from .booking import booking_router
from .catalog_admin import catalog_admin_router
from .communications import communications_router
from .config import Settings
from .main import ErrorResponse, create_app
from .media import media_router
from .notifications import notification_router
from .orders import order_router
from .payment_fees import payment_fee_router
from .payment_verification import payment_verification_router
from .recovery import recovery_router
from .reminders import reminder_router
from .tracking import tracking_router


def create_service_app(settings: Settings | None = None):
    settings = settings or Settings.load()
    app = create_app(settings)
    errors = {status: {"model": ErrorResponse} for status in (401,403,404,409,422,503)}
    app.include_router(account_router(settings), responses=errors)
    app.include_router(booking_router(settings), responses=errors)
    app.include_router(catalog_admin_router(settings), responses=errors)
    app.include_router(order_router(settings), responses=errors)
    app.include_router(recovery_router(settings), responses=errors)
    app.include_router(tracking_router(settings), responses=errors)
    app.include_router(communications_router(settings), responses=errors)
    app.include_router(media_router(settings), responses=errors)
    app.include_router(reminder_router(settings), responses=errors)
    app.include_router(notification_router(settings), responses=errors)
    app.include_router(payment_fee_router(settings), responses=errors)
    app.include_router(payment_verification_router(settings), responses=errors)
    return app
