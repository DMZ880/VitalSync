package com.diegomozo.vitalsync;

import android.content.Context;
import android.database.SQLException;
import androidx.test.platform.app.InstrumentationRegistry;
import com.diegomozo.vitalsync.Controllers.MedicamentoController;
import com.diegomozo.vitalsync.Models.BaseDatosLocal;
import com.diegomozo.vitalsync.Models.Medicamento;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class InventarioTest {
    private final String archivo = "prueba-" + java.util.UUID.randomUUID() + ".db";
    private Context contexto;
    private BaseDatosLocal helper;
    private MedicamentoController controller;
    private Medicamento original;

    @Before public void preparar() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        helper = new BaseDatosLocal(contexto, archivo);
        controller = new MedicamentoController(helper);
        int id = (int) controller.registrarMedicamento(new Medicamento(0, "Demo", 0.1f, "ml", 0.3f, 8, 1));
        original = controller.obtenerMedicamentoPorId(id);
    }

    @After public void limpiar() {
        helper.close();
        contexto.deleteDatabase(archivo);
    }

    @Test public void referenciaTrasReponerYReciclajeDeTarjetas() {
        Medicamento activa = new Medicamento(1, "Demo", 1f, "pastillas", 5f, 8, 1);
        Medicamento fin = new Medicamento(2, "Fin", 1f, "pastillas", 5f, 8, 0);
        InventarioAdapter.Stock stock = new InventarioAdapter.Stock(activa, 1);
        assertEquals(83, stock.porcentaje);
        assertEquals("6", stock.referencia);
        assertEquals("0,4", new InventarioAdapter.Stock(original, 1).referencia);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            java.util.Map<Integer, InventarioAdapter.Stock> mapa = new java.util.HashMap<>();
            mapa.put(1, stock);
            mapa.put(2, stock);
            InventarioAdapter adapter = new InventarioAdapter(contexto, java.util.Arrays.asList(fin, activa), mapa);
            android.widget.ListView lista = new android.widget.ListView(contexto);
            android.view.View fila = adapter.getView(0, null, lista);
            assertNotNull(fila.getBackgroundTintList());
            android.widget.TextView cantidad = fila.findViewById(R.id.cantidad);
            assertEquals("Receta finalizada · 5 de 6 pastillas", cantidad.getText().toString());
            adapter.getView(1, fila, lista);
            assertNull(fila.getBackgroundTintList());
            assertEquals("Disponible · 5 de 6 pastillas", cantidad.getText().toString());
        });
    }

    @Test public void actualizacionConservaRecetasExistentes() {
        try (android.database.sqlite.SQLiteDatabase db = android.database.sqlite.SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE Medicamento (idMedicamento INTEGER PRIMARY KEY, activo INTEGER)");
            db.execSQL("INSERT INTO Medicamento VALUES (1, 1), (2, 0)");
            helper.onUpgrade(db, 2, 3);
            assertEquals(2, android.database.DatabaseUtils.longForQuery(db,
                    "SELECT COUNT(*) FROM Medicamento WHERE archivado=0", null));
        }
    }

    @Test public void eliminarAgotadoConservaTomasYNotas() {
        int id = original.getIdMedicamento();
        assertFalse(controller.eliminarDeLista(id));
        assertTrue(controller.confirmarToma(original, "observación"));
        assertTrue(controller.confirmarToma(controller.obtenerMedicamentoPorId(id), ""));
        assertTrue(controller.confirmarToma(controller.obtenerMedicamentoPorId(id), ""));
        assertEquals(1, controller.obtenerMedicamentos().size());
        assertTrue(controller.eliminarDeLista(id));
        controller = new MedicamentoController(helper);
        assertTrue(controller.obtenerMedicamentos().isEmpty());
        assertNull(controller.obtenerMedicamentoPorId(id));
        assertEquals(3, controller.tomasPorMedicamento().get(id).intValue());
        assertEquals(1, controller.obtenerListaNotas().size());
    }

    @Test public void eliminarFinalizadoImpideRestablecerDesdeDetalleAntiguo() {
        int id = original.getIdMedicamento();
        controller.cambiarEstadoPrescripcion(id, 0);
        assertTrue(controller.eliminarDeLista(id));
        controller.cambiarEstadoPrescripcion(id, 1);
        assertFalse(controller.actualizarMedicamento(original));
        assertFalse(controller.confirmarToma(original, ""));
        assertTrue(controller.obtenerMedicamentos().isEmpty());
    }

    @Test public void editarNoReactiva() {
        int id = original.getIdMedicamento();
        controller.cambiarEstadoPrescripcion(id, 0);
        assertTrue(controller.actualizarMedicamento(new Medicamento(id, "Cambio", 1, "mg", 3, 6, 1)));
        Medicamento actualizado = controller.obtenerMedicamentoPorId(id);
        assertEquals("Cambio", actualizado.getNombre());
        assertEquals(0, actualizado.getActivo());
        assertFalse(controller.confirmarToma(actualizado, ""));
    }

    @Test public void noDescuentaDosVecesUnaSeleccionAntigua() {
        assertTrue(controller.confirmarToma(original, "observación"));
        assertFalse(controller.confirmarToma(original, ""));
        assertEquals(1, controller.obtenerListaNotas().size());
        assertEquals(1, controller.confirmadasHoy());
        helper.getWritableDatabase().execSQL("UPDATE Toma SET fechaHoraReal = '2020-01-01 10:00:00'");
        assertEquals(0, controller.confirmadasHoy());
        assertEquals(0.2f, controller.obtenerMedicamentoPorId(original.getIdMedicamento()).getStockTotal(), 0);
    }

    @Test public void falloAlInsertarRevierteElDescuento() {
        helper.getWritableDatabase().execSQL("CREATE TRIGGER fallo BEFORE INSERT ON Toma " +
                    "BEGIN SELECT RAISE(ABORT, 'prueba'); END");
        try {
            controller.confirmarToma(original, "nota");
            fail("Se esperaba un error de escritura");
        } catch (SQLException esperado) {
            assertTrue(controller.obtenerListaNotas().isEmpty());
            assertEquals(0.3f, controller.obtenerMedicamentoPorId(original.getIdMedicamento()).getStockTotal(), 0);
        }
    }

    private Medicamento programar(long hora, boolean fijo, int frecuencia) {
        Medicamento m = new Medicamento(original.getIdMedicamento(), "Demo", 0.1f, "ml", 0.3f, frecuencia, 1)
                .horario(hora, hora, 0).modo(fijo, "Europe/Madrid", 0);
        assertTrue(controller.actualizarMedicamento(m));
        return controller.obtenerMedicamentoPorId(m.getIdMedicamento());
    }

    @Test public void fijaSinConfirmarYConfirmacionAntigua() {
        long primera = System.currentTimeMillis() + 3600000;
        Medicamento m = programar(primera, true, 8);
        int id = m.getIdMedicamento();
        assertFalse(controller.vencer(m, primera - 1));
        assertTrue(controller.vencer(m, primera + 60000));
        assertFalse(controller.vencer(m, primera + 60000));
        m = controller.obtenerMedicamentoPorId(id);
        long segunda = m.siguienteFija(primera);
        assertEquals(segunda, m.getProxima());
        assertTrue(controller.vencer(m, segunda));
        m = controller.obtenerMedicamentoPorId(id);
        assertEquals(2, controller.pendientes().size());
        MedicamentoController.Pendiente p = controller.pendientes().get(0);
        assertTrue(controller.confirmarToma(m, p.hora, p.id, "nota"));
        Medicamento actual = controller.obtenerMedicamentoPorId(id);
        assertEquals(m.getProxima(), actual.getProxima());
        assertEquals(segunda, actual.getAvisada());
        assertFalse(controller.confirmarToma(actual, p.hora, p.id, ""));
        assertEquals(1, controller.pendientes().size());
        assertEquals(0.2f, controller.obtenerMedicamentoPorId(id).getStockTotal(), 0);
    }

    @Test public void relativaPendienteYEdicion() {
        long hora = System.currentTimeMillis() + 86400000;
        Medicamento m = programar(hora, false, 8);
        int id = m.getIdMedicamento();
        assertTrue(controller.vencer(m, hora));
        assertFalse(controller.vencer(m, hora + 86400000));
        assertTrue(controller.actualizarMedicamento(new Medicamento(id, "Nuevo", 0.1f, "ml", 1, 8, 1)));
        assertEquals(hora, controller.obtenerMedicamentoPorId(id).getProxima());
        m = programar(hora + 12345, true, 6);
        assertTrue(m.esFijo());
        assertEquals(6, m.getFrecuenciaHoras());
        assertEquals(hora + 12345, m.getProxima());
        controller.cambiarEstadoPrescripcion(id, 0);
        assertFalse(controller.vencer(m, hora + 12345));
        controller.cambiarEstadoPrescripcion(id, 1);
        assertEquals(m.getProxima(), controller.obtenerMedicamentoPorId(id).getProxima());
    }

    @Test public void migraDesdeTresSinPerderNotasNiVencidas() {
        int id = 1900044;
        android.content.SharedPreferences prefs = contexto.getSharedPreferences("VitalSyncPrefs", 0);
        String clave = "prox_toma_" + id;
        long hora = System.currentTimeMillis() - 300000;
        prefs.edit().putLong(clave, hora).commit();
        try (android.database.sqlite.SQLiteDatabase db = android.database.sqlite.SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE Medicamento(idMedicamento INTEGER PRIMARY KEY, frecuenciaHoras INTEGER, activo INTEGER, stockTotal REAL, archivado INTEGER)");
            db.execSQL("INSERT INTO Medicamento VALUES (1900044,8,1,7,0),(1900045,6,0,9,0),(1900046,4,0,1,1)");
            db.execSQL("CREATE TABLE Toma(idMedicamento INTEGER, estado TEXT, notaClinica TEXT)");
            db.execSQL("INSERT INTO Toma VALUES (1900044,'Confirmada','nota'),(1900044,'Confirmada','otra')");
            helper.onUpgrade(db, 3, 5);
            assertEquals(hora, android.database.DatabaseUtils.longForQuery(db,
                    "SELECT proxima FROM Medicamento WHERE fijo=0 AND stockTotal=7 AND activo=1", null));
            assertEquals(2, android.database.DatabaseUtils.longForQuery(db,
                    "SELECT COUNT(*) FROM Medicamento WHERE activo=0", null));
            assertEquals(2, android.database.DatabaseUtils.longForQuery(db,
                    "SELECT COUNT(*) FROM Toma WHERE estado='Confirmada' AND notaClinica IN ('nota','otra')", null));
        } finally {
            prefs.edit().remove(clave).commit();
        }
    }

    @Test public void omisionRelativaRequiereFuturoYNoEsAdministracion() {
        long ahora = System.currentTimeMillis();
        long hora = ahora - 60000;
        long aviso = ahora + 3600000;
        assertFalse(controller.omitirToma(original, original.getProxima(), 0, "", aviso));
        Medicamento m = programar(hora, false, 8);
        assertFalse(controller.omitirToma(m, hora, 0, "", ahora));
        assertTrue(controller.omitirToma(m, hora, 0, " viaje ", aviso));
        assertFalse(controller.omitirToma(m, hora, 0, "", aviso));
        assertFalse(controller.confirmarToma(m, ""));
        Medicamento actual = controller.obtenerMedicamentoPorId(m.getIdMedicamento());
        assertEquals(aviso, actual.getProxima());
        assertEquals(m.getStockTotal(), actual.getStockTotal(), 0);
        assertEquals(0, controller.confirmadasHoy());
        assertTrue(controller.tomasPorMedicamento().isEmpty());
        assertTrue(controller.obtenerListaNotas().isEmpty());
        assertEquals("viaje", controller.omisiones().get(0).motivo);
        assertEquals(1, android.database.DatabaseUtils.longForQuery(helper.getReadableDatabase(),
                "SELECT COUNT(*) FROM Toma WHERE estado='Omitida' AND fechaHoraReal IS NULL " +
                        "AND notaClinica IS NULL AND omitidaEn IS NOT NULL", null));
        long antes = System.currentTimeMillis();
        assertTrue(controller.confirmarToma(actual, ""));
        long proxima = controller.obtenerMedicamentoPorId(m.getIdMedicamento()).getProxima();
        assertTrue(proxima >= antes + 8 * 3600000L && proxima <= System.currentTimeMillis() + 8 * 3600000L);
    }

    @Test public void omitirSoloUnaFijaYRespetarLaPautaNueva() {
        long ahora = System.currentTimeMillis();
        Medicamento m = programar(ahora - 5400000, true, 1);
        assertTrue(controller.vencer(m, ahora));
        m = controller.obtenerMedicamentoPorId(m.getIdMedicamento());
        assertEquals(2, controller.pendientes().size());
        MedicamentoController.Pendiente p = controller.pendientes().get(0);
        assertTrue(controller.omitirToma(m, p.hora, p.id, "", 0));
        assertNull(controller.omisiones().get(0).motivo);
        assertFalse(controller.omitirToma(m, p.hora, p.id, "", 0));
        assertFalse(controller.confirmarToma(m, p.hora, p.id, ""));
        assertEquals(m.getProxima(), controller.obtenerMedicamentoPorId(m.getIdMedicamento()).getProxima());
        assertEquals(1, controller.pendientes().size());
        p = controller.pendientes().get(0);
        Medicamento nueva = programar(ahora + 1234567, false, 8);
        assertTrue(controller.omitirToma(nueva, p.hora, p.id, null, 0));
        Medicamento actual = controller.obtenerMedicamentoPorId(m.getIdMedicamento());
        assertEquals(nueva.getProxima(), actual.getProxima());
        assertEquals(nueva.getRevision(), actual.getRevision());
        assertEquals(m.getStockTotal(), actual.getStockTotal(), 0);
    }

    @Test public void falloAlOmitirRevierteElAviso() {
        long ahora = System.currentTimeMillis();
        Medicamento m = programar(ahora - 1000, false, 8);
        helper.getWritableDatabase().execSQL("CREATE TRIGGER fallo BEFORE INSERT ON Toma " +
                "BEGIN SELECT RAISE(ABORT, 'prueba'); END");
        try {
            controller.omitirToma(m, m.getProxima(), 0, "", ahora + 3600000);
            fail("Se esperaba un error de escritura");
        } catch (SQLException esperado) {
            assertTrue(controller.omisiones().isEmpty());
            assertEquals(m.getProxima(), controller.obtenerMedicamentoPorId(m.getIdMedicamento()).getProxima());
        }
    }

    @Test public void altaPersonalizadaYReposicion() {
        long primera = System.currentTimeMillis() + 86400000;
        Medicamento nuevo = new Medicamento(0, "Prueba", 1, "ml", 1, 7, 1)
                .horario(primera, primera, 0).modo(true, "Europe/Madrid", 0);
        int id = (int) controller.registrarMedicamento(nuevo);
        Medicamento guardado = controller.obtenerMedicamentoPorId(id);
        assertEquals(primera, guardado.getPrimera());
        assertEquals(primera, guardado.getProxima());
        assertTrue(controller.confirmarToma(guardado, "nota"));
        Medicamento agotado = controller.obtenerMedicamentoPorId(id);
        assertFalse(Recordatorios.tieneToma(agotado));
        assertTrue(controller.actualizarMedicamento(new Medicamento(id, "Prueba", 1, "ml", 2, 7, 1)));
        Medicamento repuesto = controller.obtenerMedicamentoPorId(id);
        assertTrue(Recordatorios.tieneToma(repuesto));
        assertEquals(agotado.getProxima(), repuesto.getProxima());
        assertFalse(controller.confirmarToma(repuesto, primera, 0, ""));
        assertEquals(2, controller.obtenerMedicamentoPorId(id).getStockTotal(), 0);
    }
}
