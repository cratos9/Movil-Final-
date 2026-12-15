import unittest
from datetime import datetime, timezone
from types import SimpleNamespace
from unittest.mock import AsyncMock, Mock, patch
from uuid import uuid4

from fastapi import BackgroundTasks, HTTPException

from models.enums import NotificationType
from schemas.notification import NotificationPreferences
from services import notification_service as servicio


class PruebasNotificaciones(unittest.IsolatedAsyncioTestCase):

    def setUp(self):
        self.usuario = uuid4()
        self.ticket = SimpleNamespace(
            id=uuid4(),
            title="Validacion de acceso"
        )
        self.db = SimpleNamespace(
            add=Mock(),
            flush=AsyncMock(),
            commit=AsyncMock()
        )

    async def test_envio_segun_preferencias(self):
        casos = (
            (NotificationType.CRITICAL_BUG, False, True, 0),
            (NotificationType.CRITICAL_BUG, True, False, 1),
            (NotificationType.CODE_REVIEW, True, False, 0),
            (NotificationType.CODE_REVIEW, False, True, 1),
        )

        for tipo, criticos, revisiones, esperado in casos:
            with self.subTest(tipo=tipo, esperado=esperado):
                preferencias = NotificationPreferences(
                    push_critical_bug=criticos,
                    push_code_review=revisiones
                )
                tareas = BackgroundTasks()

                with patch.object(
                    servicio, "preferencias",
                    new=AsyncMock(return_value=preferencias)
                ), patch.object(
                    servicio.repositorio, "dispositivos",
                    new=AsyncMock(return_value=["token-prueba"])
                ):
                    await servicio.avisar(
                        self.db, tareas, self.ticket,
                        self.usuario, tipo
                    )

                self.assertEqual(len(tareas.tasks), esperado)

    async def test_usuario_sin_dispositivos(self):
        tareas = BackgroundTasks()

        with patch.object(
            servicio, "preferencias",
            new=AsyncMock(return_value=NotificationPreferences())
        ), patch.object(
            servicio.repositorio, "dispositivos",
            new=AsyncMock(return_value=[])
        ):
            await servicio.avisar(
                self.db, tareas, self.ticket,
                self.usuario, NotificationType.CRITICAL_BUG
            )

        self.assertEqual(len(tareas.tasks), 0)

    async def test_notificacion_inexistente_o_ajena(self):
        with patch.object(
            servicio.repositorio, "obtener",
            new=AsyncMock(return_value=None)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.leer(
                    self.db, self.usuario, uuid4()
                )

        self.assertEqual(error.exception.status_code, 404)
        self.db.commit.assert_not_awaited()

    async def test_marcar_como_leida(self):
        aviso = SimpleNamespace(read_at=None)

        with patch.object(
            servicio.repositorio, "obtener",
            new=AsyncMock(return_value=aviso)
        ):
            resultado = await servicio.leer(
                self.db, self.usuario, uuid4()
            )

        self.assertIsNotNone(resultado.read_at)
        self.db.commit.assert_awaited_once()

    async def test_lectura_idempotente(self):
        fecha = datetime.now(timezone.utc)
        aviso = SimpleNamespace(read_at=fecha)

        with patch.object(
            servicio.repositorio, "obtener",
            new=AsyncMock(return_value=aviso)
        ):
            resultado = await servicio.leer(
                self.db, self.usuario, uuid4()
            )

        self.assertEqual(resultado.read_at, fecha)


if __name__ == "__main__":
    unittest.main()
