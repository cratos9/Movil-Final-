import unittest
from datetime import datetime, timezone
from types import SimpleNamespace
from unittest.mock import AsyncMock, Mock, patch
from uuid import uuid4

from fastapi import BackgroundTasks, HTTPException

from models.enums import NotificationType, TicketStatus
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


    async def test_consultar_revisores_de_tarea_asignada(self):
        equipo = uuid4()
        anterior = uuid4()
        self.ticket.project_id = uuid4()
        self.ticket.status = TicketStatus.CODE_REVIEW
        self.ticket.reviewer_user_id = anterior
        personas = [{"id": uuid4(), "full_name": "Revisor"}]

        with patch.object(servicio.repositorio, "tarea", new=AsyncMock(return_value=self.ticket)), \
                patch.object(servicio.repositorio, "integrante", new=AsyncMock(return_value=SimpleNamespace(team_id=equipo))), \
                patch.object(servicio.repositorio, "asignacion", new=AsyncMock(return_value=True)), \
                patch.object(servicio.repositorio, "revisores", new=AsyncMock(return_value=personas)) as revisar:
            resultado = await servicio.revisores(self.db, self.ticket.id, self.usuario)

        self.assertEqual(resultado, personas)
        revisar.assert_awaited_once_with(self.db, equipo, self.usuario, anterior)

    async def test_rechazar_revisores_sin_asignacion(self):
        self.ticket.project_id = uuid4()
        with patch.object(servicio.repositorio, "tarea", new=AsyncMock(return_value=self.ticket)), \
                patch.object(servicio.repositorio, "integrante", new=AsyncMock(return_value=SimpleNamespace(team_id=uuid4()))), \
                patch.object(servicio.repositorio, "asignacion", new=AsyncMock(return_value=None)):
            with self.assertRaises(HTTPException) as error:
                await servicio.revisores(self.db, self.ticket.id, self.usuario)

        self.assertEqual(error.exception.status_code, 403)

    async def test_rechazar_revisores_sin_membresia(self):
        self.ticket.project_id = uuid4()
        with patch.object(servicio.repositorio, "tarea", new=AsyncMock(return_value=self.ticket)), \
                patch.object(servicio.repositorio, "integrante", new=AsyncMock(return_value=None)):
            with self.assertRaises(HTTPException) as error:
                await servicio.revisores(self.db, self.ticket.id, self.usuario)

        self.assertEqual(error.exception.status_code, 403)

    async def test_rechazar_revisores_de_tarea_terminada(self):
        self.ticket.project_id = uuid4()
        self.ticket.status = TicketStatus.DONE
        with patch.object(servicio.repositorio, "tarea", new=AsyncMock(return_value=self.ticket)), \
                patch.object(servicio.repositorio, "integrante", new=AsyncMock(return_value=SimpleNamespace(team_id=uuid4()))), \
                patch.object(servicio.repositorio, "asignacion", new=AsyncMock(return_value=True)):
            with self.assertRaises(HTTPException) as error:
                await servicio.revisores(self.db, self.ticket.id, self.usuario)

        self.assertEqual(error.exception.status_code, 409)


if __name__ == "__main__":
    unittest.main()
