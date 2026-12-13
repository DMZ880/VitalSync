package com.diegomozo.vitalsync;

import android.content.Context;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.diegomozo.vitalsync.Controllers.MedicamentoController;
import com.diegomozo.vitalsync.Models.Aviso;
import com.diegomozo.vitalsync.Models.BaseDatosLocal;
import com.diegomozo.vitalsync.Models.Medicamento;
import org.junit.After;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class AvisosTest {
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final String archivo = "avisos-" + UUID.randomUUID() + ".db";
    private final BaseDatosLocal helper = new BaseDatosLocal(app, archivo);
    private final MedicamentoController datos = new MedicamentoController(helper);
    private final long ahora = System.currentTimeMillis();

    @After public void cerrar() {
        helper.close();
        app.deleteDatabase(archivo);
    }

    private Medicamento vencer(boolean fija, long hora) {
        int id = (int) datos.registrarMedicamento(new Medicamento(0, "A", 1, "ml", 4, 8, 1)
                .modo(fija, "UTC", 0).horario(hora, hora, 0));
        assertTrue(datos.vencer(datos.obtenerMedicamentoPorId(id), ahora));
        return datos.obtenerMedicamentoPorId(id);
    }

    private Aviso aviso(Medicamento m) {
        return new Aviso(m.getIdMedicamento(), m.getRevision(), m.getAvisada(),
                datos.filaAviso(m), m.getTokenAviso());
    }

    @Test public void sustituirPautaConservaTodasLasVencidas() {
        long primera = ahora - 72 * 3600000L;
        int id = (int) datos.registrarMedicamento(new Medicamento(0, "A", 1, "ml", 4, 1, 1)
                .modo(true, "UTC", 0).horario(primera, primera, 0));
        long nueva = ahora + 3600000;
        assertTrue(datos.actualizarMedicamento(new Medicamento(id, "A", 1, "ml", 4, 8, 1)
                .horario(nueva, nueva, 0)));
        assertEquals(73, datos.pendientes().size());
        assertEquals(nueva, datos.obtenerMedicamentoPorId(id).getProxima());
    }

    @Test public void ultimaDosisEntreDosPendientesConcurrentes() throws Exception {
        Medicamento inicial = vencer(true, ahora - 9 * 3600000L);
        int id = inicial.getIdMedicamento();
        assertTrue(datos.actualizarMedicamento(new Medicamento(id, "A", 1, "ml", 1, 8, 1)));
        Medicamento m = datos.obtenerMedicamentoPorId(id);
        assertEquals(inicial.getTokenAviso(), m.getTokenAviso());
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.CountDownLatch salida = new java.util.concurrent.CountDownLatch(1);
        java.util.List<java.util.concurrent.Future<Boolean>> resultados = new java.util.ArrayList<>();
        try {
            for (MedicamentoController.Pendiente cita : datos.pendientes()) {
                resultados.add(pool.submit(() -> {
                    salida.await();
                    return new MedicamentoController(new BaseDatosLocal(app, archivo))
                            .confirmarToma(m, cita.hora, cita.id, null);
                }));
            }
            salida.countDown();
            assertEquals(2, resultados.size());
            assertNotEquals(resultados.get(0).get(), resultados.get(1).get());
            Medicamento actual = datos.obtenerMedicamentoPorId(id);
            assertEquals(0, actual.getStockTotal(), 0);
            assertNull(actual.getTokenAviso());
            assertEquals(1, datos.confirmadasHoy());
            assertEquals(1, datos.pendientes().size());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test public void abreDesdeTresCuatroCincoYSeisHastaSiete() {
        for (int version = 3; version <= 6; version++) {
            String nombre = archivo + version;
            try {
                try (SQLiteDatabase db = app.openOrCreateDatabase(nombre, 0, null)) {
                    db.execSQL("CREATE TABLE Medicamento(idMedicamento INTEGER PRIMARY KEY, nombre TEXT, " +
                            "dosis REAL, formato TEXT, stockTotal REAL, frecuenciaHoras INTEGER, activo INTEGER, archivado INTEGER)");
                    db.execSQL("CREATE TABLE Toma(idToma INTEGER PRIMARY KEY, idMedicamento INTEGER REFERENCES " +
                            "Medicamento(idMedicamento), fechaHoraReal DATETIME, estado TEXT, notaClinica TEXT)");
                    db.execSQL("INSERT INTO Medicamento VALUES (81,'A',1,'ml',5,8,1,0),(82,'B',2,'mg',3,6,0,0),(83,'C',1,'g',0,4,0,1)");
                    db.execSQL("INSERT INTO Toma VALUES (1,81,'2026-01-01 10:00:00','Confirmada','nota')");
                    if (version >= 4) {
                        helper.onUpgrade(db, 3, version);
                        db.execSQL("UPDATE Medicamento SET primera=100, proxima=200, avisada=100 WHERE idMedicamento=81");
                    }
                    if (version >= 5) {
                        db.execSQL("UPDATE Medicamento SET revision=4, fijo=1, zona='UTC' WHERE idMedicamento=81");
                        db.execSQL("INSERT INTO Toma(idMedicamento,revision,programada,estado) VALUES(81,4,100,'Pendiente')");
                    }
                    if (version >= 6) db.execSQL("INSERT INTO Toma(idMedicamento,revision,programada,estado," +
                            "omitidaEn,motivoOmision) VALUES(81,3,100,'Omitida',105,'prueba')");
                    db.setVersion(version);
                }
                try (BaseDatosLocal base = new BaseDatosLocal(app, nombre);
                     SQLiteDatabase db = base.getWritableDatabase()) {
                    assertEquals(7, db.getVersion());
                    assertEquals("ok", DatabaseUtils.stringForQuery(db, "PRAGMA integrity_check", null));
                    try (android.database.Cursor c = db.rawQuery("PRAGMA foreign_key_check", null)) {
                        assertFalse(c.moveToFirst());
                    }
                    assertEquals(1, DatabaseUtils.longForQuery(db, "SELECT count(*) FROM sqlite_master " +
                            "WHERE name='toma_pauta' AND sql LIKE 'CREATE UNIQUE INDEX%'", null));
                    assertEquals(2, DatabaseUtils.longForQuery(db, "SELECT count(*) FROM sqlite_master " +
                            "WHERE type='trigger' AND name IN ('resolver_aviso','invalidar_aviso')", null));
                    assertEquals(3, DatabaseUtils.longForQuery(db, "SELECT count(*) FROM Medicamento " +
                            "WHERE pospuesta=0 AND tokenAviso IS NULL AND (idMedicamento=83 AND archivado=1 " +
                            "OR idMedicamento=82 AND activo=0 AND archivado=0 OR idMedicamento=81 AND stockTotal=5 " +
                            "AND dosis=1 AND formato='ml' AND frecuenciaHoras=8 AND proxima>0)", null));
                    assertEquals("nota", DatabaseUtils.stringForQuery(db, "SELECT notaClinica FROM Toma WHERE estado='Confirmada'", null));
                    if (version >= 4) assertEquals(200, DatabaseUtils.longForQuery(db,
                            "SELECT proxima FROM Medicamento WHERE primera=100 AND avisada=100", null));
                    if (version >= 5) assertEquals(4, DatabaseUtils.longForQuery(db, "SELECT revision FROM Toma " +
                            "WHERE estado='Pendiente' AND programada=100", null));
                    if (version >= 6) assertEquals("prueba", DatabaseUtils.stringForQuery(db,
                            "SELECT motivoOmision FROM Toma WHERE estado='Omitida' AND omitidaEn=105", null));
                }
            } finally {
                app.deleteDatabase(nombre);
            }
        }
    }

    private class Sistema extends Recordatorios {
        boolean falloAlProgramar, falloAlPublicar, falloAlRetirar;
        int publicaciones;
        long ordinaria;

        Sistema() { super(app, AvisosTest.this.datos); }

        @Override boolean permitida() { return true; }
        @Override boolean bloqueado() { return false; }
        @Override boolean visible(Aviso a) { return true; }
        @Override void cancelarAlarma(int id, String accion) {}
        @Override void programar(Medicamento m, boolean pospuesta) {
            if (falloAlProgramar) throw new IllegalStateException("AlarmManager de prueba");
            if (!pospuesta) ordinaria = m.getProxima();
        }
        @Override void publicar(Medicamento m, boolean pospuesta) {
            if (falloAlPublicar) throw new IllegalStateException("NotificationManager de prueba");
            publicaciones++;
        }
        @Override void retirar(Medicamento m, long hora, int revision, String token) {
            if (falloAlRetirar) throw new IllegalStateException("Cancelación de prueba");
        }
    }

    @Test public void falloTemporalDePublicacionSeRecuperaUnaVez() {
        Sistema android = new Sistema();
        long hora = ahora - 1000;
        int id = (int) datos.registrarMedicamento(new Medicamento(0, "A", 1, "ml", 4, 8, 1)
                .modo(true, "UTC", 0).horario(hora, hora, 0));
        android.falloAlPublicar = true;
        android.actualizar(datos.obtenerMedicamentoPorId(id), false);
        assertEquals(0, android.publicaciones);
        assertEquals(hora + 8 * 3600000L, android.ordinaria);
        android.falloAlPublicar = false;
        android.sincronizarTodos();
        android.sincronizarTodos();
        assertEquals(1, android.publicaciones);
        assertEquals(1, datos.pendientes().size());
    }

    @Test public void falloDeRetiradaNoImpideRearmar() {
        Sistema android = new Sistema();
        Medicamento m = vencer(false, ahora - 1000);
        android.falloAlRetirar = true;
        assertEquals(Recordatorios.Resultado.FALTA_SINCRONIZAR, android.confirmar(aviso(m)));
        assertTrue(android.ordinaria > ahora);
        assertEquals(datos.obtenerMedicamentoPorId(m.getIdMedicamento()).getProxima(), android.ordinaria);
    }

    @Test public void falloDeRearmeNoRepiteDescuento() {
        Sistema android = new Sistema();
        Medicamento m = vencer(false, ahora - 1000);
        Aviso a = aviso(m);
        android.falloAlProgramar = true;
        assertTrue(android.posponer(a, 5, ahora).startsWith("No se pudo"));
        assertTrue(a.vigente(datos.obtenerMedicamentoPorId(a.id), ahora));
        assertEquals(Recordatorios.Resultado.FALTA_SINCRONIZAR, android.confirmar(a));
        android.falloAlProgramar = false;
        android.sincronizarTodos();
        assertEquals(Recordatorios.Resultado.OBSOLETA, android.confirmar(a));
        assertTrue(android.ordinaria > ahora);
        assertEquals(3, datos.obtenerMedicamentoPorId(a.id).getStockTotal(), 0);
        assertEquals(1, datos.confirmadasHoy());
    }

    @Test public void aplazarYResolverDesdeInicio() {
        for (boolean fija : new boolean[]{true, false}) {
            for (Recordatorios.Accion accion : Recordatorios.Accion.values()) {
                Sistema sistema = new Sistema();
                Medicamento m = vencer(fija, ahora - 1000);
                Aviso a = aviso(m);
                assertTrue(sistema.posponer(a, 30, ahora).startsWith("Recordatorio pospuesto"));
                Medicamento aplazada = datos.obtenerMedicamentoPorId(a.id);
                assertEquals(ahora + 1800000L, aplazada.getPospuesta());
                assertEquals(m.getProxima(), aplazada.getProxima());
                boolean omitir = accion == Recordatorios.Accion.OMITIR;
                assertEquals(Recordatorios.Resultado.GUARDADA, sistema.resolver(aplazada, a.hora,
                        a.revision, a.fila, accion, "prueba", !fija && omitir ? ahora + 3600000 : 0));
                Medicamento finalizada = datos.obtenerMedicamentoPorId(a.id);
                assertEquals(0, finalizada.getPospuesta());
                assertEquals(omitir ? 4 : 3, finalizada.getStockTotal(), 0);
                assertEquals(Recordatorios.Resultado.OBSOLETA, sistema.confirmar(a));
                assertFalse(sistema.posponer(a, 10, ahora).startsWith("Recordatorio pospuesto"));
                if (fija) assertEquals(m.getProxima(), finalizada.getProxima());
            }
        }
        assertEquals(2, datos.obtenerListaNotas().size());
        assertEquals(2, datos.omisiones().size());
    }

    @Test public void editarFinalizarOAgotarInvalidaEntrega() {
        for (int caso = 0; caso < 3; caso++) {
            Medicamento m = vencer(true, ahora - 1000);
            Aviso a = aviso(m);
            assertTrue(datos.cambiarEntrega(a, 0, ahora + 300000, a.token));
            if (caso == 0) {
                datos.cambiarEstadoPrescripcion(a.id, 0);
                datos.cambiarEstadoPrescripcion(a.id, 1);
            } else if (caso == 1) {
                assertTrue(datos.actualizarMedicamento(new Medicamento(a.id, "A", 1, "ml", 0, 8, 1)));
            } else {
                long nueva = ahora + 3600000;
                assertTrue(datos.actualizarMedicamento(new Medicamento(a.id, "A", 1, "ml", 4, 6, 1)
                        .horario(nueva, nueva, 0)));
            }
            Medicamento actual = datos.obtenerMedicamentoPorId(a.id);
            assertNull(actual.getTokenAviso());
            assertEquals(0, actual.getPospuesta());
            assertFalse(datos.confirmarAviso(actual, a));
        }
        assertEquals(3, datos.pendientes().size());
    }

    @Test public void relativaPersisteSinFilaYRechazaGeneracionAntigua() {
        Medicamento m = vencer(false, ahora - 1000);
        Aviso a = aviso(m);
        long entrega = ahora + 300000;
        assertTrue(datos.cambiarEntrega(a, 0, entrega, a.token));
        assertFalse(datos.cambiarEntrega(a, 0, entrega, a.token));
        assertFalse(datos.confirmarAviso(m, a));
        Medicamento leido = new MedicamentoController(new BaseDatosLocal(app, archivo)).obtenerMedicamentoPorId(a.id);
        assertEquals(entrega, leido.getPospuesta());
        assertEquals(a.hora, leido.getProxima());
        assertEquals(4, leido.getStockTotal(), 0);
        assertTrue(datos.pendientes().isEmpty());
        assertTrue(datos.cambiarEntrega(a, entrega, 0, "nueva"));
        assertFalse(datos.confirmarAviso(m, a));
        Aviso nuevo = aviso(datos.obtenerMedicamentoPorId(a.id));
        assertTrue(datos.confirmarAviso(m, nuevo));
        assertFalse(datos.confirmarAviso(m, nuevo));
        assertEquals(3, datos.obtenerMedicamentoPorId(a.id).getStockTotal(), 0);
        assertEquals(1, datos.confirmadasHoy());
    }

    @Test public void historicaNoCancelaLaUltimaYOmisionLaInvalida() {
        Medicamento m = vencer(true, ahora - 9 * 3600000L);
        Aviso a = aviso(m);
        long entrega = ahora + 600000;
        assertFalse(datos.cambiarEntrega(a, 0, m.getProxima(), a.token));
        assertTrue(datos.cambiarEntrega(a, 0, entrega, a.token));
        assertEquals(2, datos.pendientes().size());
        for (MedicamentoController.Pendiente p : datos.pendientes())
            if (p.id != a.fila) assertTrue(datos.confirmarToma(m, p.hora, p.id, null));
        Medicamento actual = datos.obtenerMedicamentoPorId(a.id);
        assertEquals(entrega, actual.getPospuesta());
        assertTrue(datos.omitirToma(actual, a.hora, a.fila, null, 0));
        assertFalse(datos.confirmarAviso(actual, a));
        assertEquals(0, datos.obtenerMedicamentoPorId(a.id).getPospuesta());
        assertEquals(m.getProxima(), datos.obtenerMedicamentoPorId(a.id).getProxima());
    }

    @Test public void confirmarFijaUnaSolaVez() {
        Medicamento m = vencer(true, ahora - 1000);
        Aviso a = aviso(m);
        assertTrue(datos.confirmarAviso(m, a));
        Medicamento actual = datos.obtenerMedicamentoPorId(a.id);
        assertFalse(datos.confirmarAviso(actual, a));
        assertFalse(datos.omitirToma(actual, a.hora, a.fila, null, 0));
        assertEquals(3, actual.getStockTotal(), 0);
        assertEquals(m.getProxima(), actual.getProxima());
    }

    @Test public void cambioDeDosisInvalidaInclusoAlDeshacerlo() {
        Medicamento m = vencer(false, ahora - 1000);
        Aviso a = aviso(m);
        for (int dosis : new int[]{2, 1})
            assertTrue(datos.actualizarMedicamento(new Medicamento(a.id, "A", dosis, "ml", 4, 8, 1)));
        assertFalse(datos.confirmarAviso(m, a));
        assertFalse(datos.cambiarEntrega(a, 0, ahora + 300000, a.token));
    }

    @Test public void inicioYAccionConcurrentes() throws Exception {
        Medicamento m = vencer(true, ahora - 1000);
        Aviso a = aviso(m);
        java.util.concurrent.CountDownLatch inicio = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.ExecutorService hilos = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Future<Boolean> notificacion = hilos.submit(() -> {
                inicio.await();
                return new MedicamentoController(new BaseDatosLocal(app, archivo)).confirmarAviso(m, a);
            });
            java.util.concurrent.Future<Boolean> omision = hilos.submit(() -> {
                inicio.await();
                return datos.omitirToma(m, a.hora, a.fila, null, 0);
            });
            inicio.countDown();
            boolean confirmada = notificacion.get(5, java.util.concurrent.TimeUnit.SECONDS);
            assertNotEquals(confirmada, omision.get(5, java.util.concurrent.TimeUnit.SECONDS).booleanValue());
            assertEquals(confirmada ? 3 : 4, datos.obtenerMedicamentoPorId(a.id).getStockTotal(), 0);
            assertTrue(datos.pendientes().isEmpty());
        } finally {
            hilos.shutdownNow();
        }
    }

    @Test public void falloAlConfirmarConservaTokenYExistencias() {
        Medicamento m = vencer(true, ahora - 1000);
        Aviso a = aviso(m);
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.execSQL("CREATE TRIGGER fallo BEFORE UPDATE ON Toma BEGIN SELECT RAISE(ABORT,'fallo'); END");
        }
        try {
            datos.confirmarAviso(m, a);
            fail("Se esperaba un error de escritura");
        } catch (android.database.SQLException esperada) {
            Medicamento actual = datos.obtenerMedicamentoPorId(a.id);
            assertEquals(4, actual.getStockTotal(), 0);
            assertTrue(a.vigente(actual, ahora));
            assertEquals(1, datos.pendientes().size());
        }
    }

    @Test public void migracionSeisConservaDatos() {
        try (SQLiteDatabase db = SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE Medicamento(idMedicamento INTEGER PRIMARY KEY, nombre TEXT, dosis REAL, " +
                    "formato TEXT, stockTotal REAL, activo INTEGER, archivado INTEGER, frecuenciaHoras INTEGER, " +
                    "revision INTEGER, avisada INTEGER, proxima INTEGER)");
            db.execSQL("CREATE TABLE Toma(idMedicamento INTEGER, revision INTEGER, programada INTEGER, estado TEXT, motivoOmision TEXT)");
            db.execSQL("INSERT INTO Medicamento VALUES(1,'A',1,'ml',5,1,0,8,2,100,200)");
            db.execSQL("INSERT INTO Toma VALUES(1,1,50,'Omitida','viaje')");
            helper.onUpgrade(db, 6, 7);
            assertEquals(5, DatabaseUtils.longForQuery(db, "SELECT stockTotal FROM Medicamento WHERE " +
                    "pospuesta=0 AND tokenAviso IS NULL AND revision=2 AND avisada=100 AND proxima=200", null));
            assertEquals("viaje", DatabaseUtils.stringForQuery(db, "SELECT motivoOmision FROM Toma", null));
        }
    }

    @Test public void accionesDistinguenGeneracionesYDestinos() {
        Aviso a = new Aviso(1, 0, ahora, 0, "a");
        Aviso b = new Aviso(1, 0, ahora, 0, "b");
        android.content.Intent confirmar = Alarma.accion(app, ConfirmarToma.class, a);
        assertFalse(confirmar.filterEquals(Alarma.accion(app, ConfirmarToma.class, b)));
        assertFalse(confirmar.filterEquals(Alarma.accion(app, PosponerActivity.class, a)));
        assertFalse(confirmar.filterEquals(Alarma.accion(app, MainActivity.class, a)));
    }
}
