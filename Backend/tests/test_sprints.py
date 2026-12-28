import unittest
from datetime import datetime, timedelta, timezone
from types import SimpleNamespace
from unittest.mock import AsyncMock, Mock, patch
from uuid import uuid4

from fastapi import HTTPException

from models.enums import SprintStatus, TeamRole, TicketStatus
from schemas.sprint import SprintCreate, SprintUpdate
from services import sprint_service as servicio


class PruebasSprints(unittest.IsolatedAsyncioTestCase):

    def setUp(self):
        self.usuario = uuid4()
        self.proyecto = uuid4()
        self.identificador = uuid4()
        self.inicio = datetime.now(timezone.utc)

        self.db = SimpleNamespace(
            add=Mock(),
            commit=AsyncMock()
        )

        self.sprint = SimpleNamespace(
            id=self.identificador,
            project_id=self.proyecto,
            name="Sprint de desarrollo",
            goal="Objetivo inicial",
            start_date=self.inicio,
            end_date=self.inicio + timedelta(days=7),
            status=SprintStatus.PLANNED,
            closed_at=None
        )

    async def test_rechazar_usuario_sin_membresia(self):
        with patch.object(
            servicio.repositorio, "membresia",
            new=AsyncMock(return_value=None)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.autorizar(
                    self.db, self.proyecto, self.usuario
                )

        self.assertEqual(error.exception.status_code, 403)

    async def test_restringir_gestion_a_scrum_master(self):
        miembro = SimpleNamespace(role=TeamRole.DEVELOPER)

        with patch.object(
            servicio.repositorio, "membresia",
            new=AsyncMock(return_value=miembro)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.autorizar(
                    self.db, self.proyecto,
                    self.usuario, gestionar=True
                )

        self.assertEqual(error.exception.status_code, 403)

    def test_rechazar_fechas_invalidas(self):
        self.sprint.end_date = self.inicio - timedelta(days=1)

        with self.assertRaises(HTTPException) as error:
            servicio.validar(self.sprint)

        self.assertEqual(error.exception.status_code, 422)

    async def test_crear_sprint(self):
        datos = SprintCreate(
            name="Sprint de desarrollo",
            goal="Validar funcionalidades",
            start_date=self.inicio,
            end_date=self.inicio + timedelta(days=7)
        )

        with patch.object(
            servicio, "autorizar", new=AsyncMock()
        ):
            resultado = await servicio.crear(
                self.db, self.usuario, self.proyecto, datos
            )

        self.assertEqual(resultado.name, datos.name)
        self.assertEqual(resultado.project_id, self.proyecto)
        self.assertEqual(resultado.created_by, self.usuario)
        self.db.add.assert_called_once_with(resultado)
        self.db.commit.assert_awaited_once()

    async def test_editar_sprint(self):
        with patch.object(
            servicio, "obtener",
            new=AsyncMock(return_value=self.sprint)
        ):
            resultado = await servicio.editar(
                self.db, self.usuario, self.identificador,
                SprintUpdate(goal="Objetivo actualizado")
            )

        self.assertEqual(resultado.goal, "Objetivo actualizado")
        self.db.commit.assert_awaited_once()

    async def test_iniciar_sprint(self):
        with patch.object(
            servicio, "obtener",
            new=AsyncMock(return_value=self.sprint)
        ), patch.object(
            servicio.repositorio, "activo",
            new=AsyncMock(return_value=None)
        ):
            resultado = await servicio.iniciar(
                self.db, self.usuario, self.identificador
            )

        self.assertEqual(resultado.status, SprintStatus.ACTIVE)
        self.db.commit.assert_awaited_once()

    async def test_rechazar_segundo_sprint_activo(self):
        with patch.object(
            servicio, "obtener",
            new=AsyncMock(return_value=self.sprint)
        ), patch.object(
            servicio.repositorio, "activo",
            new=AsyncMock(return_value=uuid4())
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.iniciar(
                    self.db, self.usuario, self.identificador
                )

        self.assertEqual(error.exception.status_code, 409)
        self.db.commit.assert_not_awaited()

    async def test_cerrar_sprint(self):
        self.sprint.status = SprintStatus.ACTIVE
        tarea = SimpleNamespace(id=uuid4())

        with patch.object(
            servicio, "obtener",
            new=AsyncMock(return_value=self.sprint)
        ), patch.object(
            servicio.repositorio, "pendientes",
            new=AsyncMock(return_value=[tarea])
        ), patch.object(
            servicio.repositorio, "mover"
        ) as mover:
            resultado = await servicio.cerrar(
                self.db, self.usuario, self.identificador
            )

        self.assertEqual(resultado.status, SprintStatus.COMPLETED)
        self.assertIsNotNone(resultado.closed_at)

        mover.assert_called_once_with(
            self.db, tarea, None, self.usuario
        )

        self.db.commit.assert_awaited_once()

    async def test_rechazar_tarea_terminada(self):
        tarea = SimpleNamespace(
            id=uuid4(),
            status=TicketStatus.DONE,
            sprint_id=None
        )

        with patch.object(
            servicio, "obtener",
            new=AsyncMock(return_value=self.sprint)
        ), patch.object(
            servicio.repositorio, "tarea",
            new=AsyncMock(return_value=tarea)
        ):
            with self.assertRaises(HTTPException) as error:
                await servicio.incorporar(
                    self.db, self.usuario,
                    self.identificador, tarea.id
                )

        self.assertEqual(error.exception.status_code, 409)
        self.db.commit.assert_not_awaited()


    async def test_devolver_tarea_pendiente(self):
        tarea = SimpleNamespace(id=uuid4(), sprint_id=self.identificador, status=TicketStatus.DOING)
        with patch.object(servicio, "obtener", new=AsyncMock(return_value=self.sprint)) as obtener, \
                patch.object(servicio.repositorio, "tarea", new=AsyncMock(return_value=tarea)), \
                patch.object(servicio.repositorio, "mover") as mover:
            resultado = await servicio.devolver(self.db, self.usuario, self.identificador, tarea.id)

        obtener.assert_awaited_once_with(self.db, self.usuario, self.identificador, gestionar=True)
        mover.assert_called_once_with(self.db, tarea, None, self.usuario)
        self.assertEqual(resultado, {"sprint_id": None})
        self.db.commit.assert_awaited_once()

    async def test_rechazar_devolucion_tarea_ajena(self):
        tarea = SimpleNamespace(id=uuid4(), sprint_id=uuid4(), status=TicketStatus.DOING)
        with patch.object(servicio, "obtener", new=AsyncMock(return_value=self.sprint)), \
                patch.object(servicio.repositorio, "tarea", new=AsyncMock(return_value=tarea)):
            with self.assertRaises(HTTPException) as error:
                await servicio.devolver(self.db, self.usuario, self.identificador, tarea.id)

        self.assertEqual(error.exception.status_code, 404)
        self.db.commit.assert_not_awaited()

    async def test_rechazar_devolucion_tarea_terminada(self):
        tarea = SimpleNamespace(id=uuid4(), sprint_id=self.identificador, status=TicketStatus.DONE)
        with patch.object(servicio, "obtener", new=AsyncMock(return_value=self.sprint)), \
                patch.object(servicio.repositorio, "tarea", new=AsyncMock(return_value=tarea)):
            with self.assertRaises(HTTPException) as error:
                await servicio.devolver(self.db, self.usuario, self.identificador, tarea.id)

        self.assertEqual(error.exception.status_code, 409)
        self.db.commit.assert_not_awaited()


if __name__ == "__main__":
    unittest.main()
