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
