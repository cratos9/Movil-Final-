import logging
import os
from threading import Lock

bloqueo = Lock()
logger = logging.getLogger(__name__)


def enviar(tokens, tipo, identificador, destinatario):
    if not tokens:
        return
    if not os.getenv("GOOGLE_APPLICATION_CREDENTIALS"):
        logger.warning("FCM sin configurar. Aviso disponible en la bandeja.")
        return
    try:
        import firebase_admin
        from firebase_admin import messaging
        with bloqueo:
            try:
                firebase_admin.get_app()
            except ValueError:
                firebase_admin.initialize_app()
        for inicio in range(0, len(tokens), 500):
            resultado = messaging.send_each_for_multicast(messaging.MulticastMessage(
                data={"tipo": tipo, "aviso": str(identificador), "destinatario": str(destinatario)},
                android=messaging.AndroidConfig(priority="high"),
                tokens=tokens[inicio:inicio+500]))
            if resultado.failure_count:
                logger.warning("Entregas FCM rechazadas: %d", resultado.failure_count)
    except Exception as error:
        logger.error("No fue posible enviar por FCM (%s)", type(error).__name__)
