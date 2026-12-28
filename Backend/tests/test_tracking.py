import unittest
from datetime import datetime, timedelta, timezone
from types import SimpleNamespace
from unittest.mock import AsyncMock, Mock, patch
from uuid import uuid4

from fastapi import HTTPException
from sqlalchemy.exc import IntegrityError

from models.enums import TicketStatus
from schemas.tracking import TimeEntryCreate, TimeEntryFinish
from services import tracking_service as servicio


class PruebasRegistroTiempo(unittest.IsolatedAsyncioTestCase):

    def setUp(self):
        self.usuario = uuid4()
        self.tarea = uuid4()
        self.identificador = uuid4()

        self.db = SimpleNamespace(
            add=Mock(),
            commit=AsyncMock(),
            rollback=AsyncMock()
        )

        self.entrada = SimpleNamespace(
            id=self.identificador,
            started_at=datetime.now(timezone.utc) - timedelta(seconds=125),
            ended_at=None,
            elapsed_seconds=None,
            reported_minutes=0,
            description=None
        )

    async def test_rechazar_tarea_no_asignada(self):
        with patch.object(
            servicio.repositorio, "tarea",
            new=AsyncMock(return_value=None)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.verificar(
                    self.db, self.usuario, self.tarea
                )

        self.assertEqual(error.exception.status_code, 403)

    async def test_rechazar_tarea_terminada(self):
        tarea = SimpleNamespace(status=TicketStatus.DONE)

        with patch.object(
            servicio.repositorio, "tarea",
            new=AsyncMock(return_value=tarea)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.verificar(
                    self.db, self.usuario, self.tarea
                )

        self.assertEqual(error.exception.status_code, 409)

    async def test_registro_manual(self):
        datos = TimeEntryCreate(reported_minutes=30)

        with patch.object(
            servicio, "verificar", new=AsyncMock()
        ):
            resultado = await servicio.registrar(
                self.db, self.usuario, self.tarea, datos
            )

        self.assertEqual(resultado.reported_minutes, 30)
        self.assertEqual(resultado.elapsed_seconds, 1800)
        self.assertEqual(resultado.user_id, self.usuario)
        self.assertEqual(resultado.ticket_id, self.tarea)
        self.assertIsNotNone(resultado.ended_at)

        self.db.add.assert_called_once_with(resultado)
        self.db.commit.assert_awaited_once()

    async def test_consultar_historial(self):
        with patch.object(
            servicio, "verificar", new=AsyncMock()
        ), patch.object(
            servicio.repositorio, "historial",
            new=AsyncMock(return_value=[self.entrada])
        ) as historial:
            resultado = await servicio.historial(
                self.db, self.usuario, self.tarea
            )

        self.assertEqual(resultado, [self.entrada])
        historial.assert_awaited_once_with(
            self.db, self.usuario, self.tarea
        )

    async def test_iniciar_cronometro(self):
        with patch.object(
            servicio, "verificar", new=AsyncMock()
        ):
            resultado = await servicio.iniciar(
                self.db, self.usuario, self.tarea, None
            )

        self.assertEqual(resultado.user_id, self.usuario)
        self.assertEqual(resultado.ticket_id, self.tarea)
        self.assertIsNotNone(resultado.started_at)
        self.assertIsNone(resultado.ended_at)
        self.db.commit.assert_awaited_once()

    async def test_rechazar_cronometro_duplicado(self):
        causa = Exception("Restriccion de unicidad")
        causa.sqlstate = "23505"

        self.db.commit.side_effect = IntegrityError(
            "INSERT", {}, causa
        )

        with patch.object(
            servicio, "verificar", new=AsyncMock()
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.iniciar(
                    self.db, self.usuario, self.tarea, None
                )

        self.assertEqual(error.exception.status_code, 409)
        self.db.rollback.assert_awaited_once()

    async def test_detener_cronometro(self):
        with patch.object(
            servicio.repositorio, "bloquear_registro",
            new=AsyncMock(return_value=self.entrada)
        ):
            resultado = await servicio.detener(
                self.db, self.usuario,
                self.identificador, None
            )

        self.assertIsNotNone(resultado.ended_at)
        self.assertGreaterEqual(resultado.elapsed_seconds, 120)
        self.assertEqual(
            resultado.reported_minutes,
            resultado.elapsed_seconds // 60
        )
        self.db.commit.assert_awaited_once()

    async def test_rechazar_cronometro_detenido(self):
        self.entrada.ended_at = datetime.now(timezone.utc)

        with patch.object(
            servicio.repositorio, "bloquear_registro",
            new=AsyncMock(return_value=self.entrada)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.detener(
                    self.db, self.usuario,
                    self.identificador, None
                )

        self.assertEqual(error.exception.status_code, 409)
        self.db.commit.assert_not_awaited()

    async def test_rechazar_minutos_excesivos(self):
        datos = TimeEntryFinish(reported_minutes=10000)

        with patch.object(
            servicio.repositorio, "bloquear_registro",
            new=AsyncMock(return_value=self.entrada)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.detener(
                    self.db, self.usuario,
                    self.identificador, datos
                )

        self.assertEqual(error.exception.status_code, 422)
        self.db.commit.assert_not_awaited()

    async def test_rechazar_registro_inexistente(self):
        with patch.object(
            servicio.repositorio, "bloquear_registro",
            new=AsyncMock(return_value=None)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.detener(
                    self.db, self.usuario,
                    self.identificador, None
                )

        self.assertEqual(error.exception.status_code, 404)
        self.db.commit.assert_not_awaited()


    async def test_registro_manual_con_descripcion(self):
        datos = TimeEntryCreate(reported_minutes=15, description="Validacion de formularios")
        with patch.object(servicio, "verificar", new=AsyncMock()):
            resultado = await servicio.registrar(self.db, self.usuario, self.tarea, datos)

        self.assertEqual(resultado.description, datos.description)
        self.assertEqual(resultado.reported_minutes, 15)
        self.db.commit.assert_awaited_once()

    async def test_detener_cronometro_con_descripcion(self):
        datos = TimeEntryFinish(description="Revision del historial")
        with patch.object(servicio.repositorio, "bloquear_registro", new=AsyncMock(return_value=self.entrada)):
            resultado = await servicio.detener(self.db, self.usuario, self.identificador, datos)

        self.assertEqual(resultado.description, datos.description)
        self.assertIsNotNone(resultado.ended_at)
        self.db.commit.assert_awaited_once()


if __name__ == "__main__":
    unittest.main()
