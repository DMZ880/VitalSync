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
}
