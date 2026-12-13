package com.diegomozo.vitalsync;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.test.platform.app.InstrumentationRegistry;
import com.diegomozo.vitalsync.Models.Medicamento;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class RecordatoriosTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final SharedPreferences prefs = context.getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE);
    private final Recordatorios avisos = new Recordatorios(context);
    private boolean activas;
    private boolean definida;

    @Before public void preparar() {
        definida = prefs.contains("notificacionesActivas");
        activas = prefs.getBoolean("notificacionesActivas", true);
        prefs.edit().putBoolean("notificacionesActivas", true).apply();
    }

    @After public void limpiar() {
        avisos.eliminar(-10);
        avisos.eliminar(-11);
        if (definida) prefs.edit().putBoolean("notificacionesActivas", activas).apply();
        else prefs.edit().remove("notificacionesActivas").apply();
    }

    private PendingIntent pendiente(int id) {
        return PendingIntent.getBroadcast(context, id, new Intent(context, Alarma.class),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
    }

    @Test public void reemplazaElAvisoSinAfectarAOtroMedicamento() {
        Medicamento m = new Medicamento(-10, "A", 1, "ml", 2, 8, 1);
        long hora = System.currentTimeMillis() + 3600000;
        m.horario(hora, hora, 0);
        avisos.actualizar(m, true);
        PendingIntent primero = pendiente(-10);
        assertNotNull(primero);
        avisos.actualizar(m, false);
        assertEquals(hora, m.getProxima());
        avisos.actualizar(new Medicamento(-10, "A", 1, "ml", 2, 12, 1).horario(hora, hora + 1000, 0), true);
        assertNotNull(pendiente(-10));
        assertNotEquals(primero, pendiente(-10));
        avisos.actualizar(new Medicamento(-11, "B", 1, "ml", 2, 8, 1).horario(hora, hora, 0), true);
        assertNotNull(pendiente(-11));
        assertNotEquals(primero, pendiente(-11));
        avisos.actualizar(new Medicamento(-10, "A", 1, "ml", 0.5f, 12, 1), true);
        assertNull(pendiente(-10));
        assertFalse(prefs.contains("prox_toma_-10"));
        assertNotNull(pendiente(-11));
    }

    @Test public void desactivarConservaLaHoraYFinalizarCancelaElAviso() {
        Medicamento m = new Medicamento(-10, "A", 1, "ml", 2, 8, 1);
        long hora = System.currentTimeMillis() + 3600000;
        m.horario(hora, hora, 0);
        avisos.actualizar(m, true);
        prefs.edit().putBoolean("notificacionesActivas", false).apply();
        avisos.actualizar(m, false);
        assertNull(pendiente(-10));
        prefs.edit().putBoolean("notificacionesActivas", true).apply();
        avisos.actualizar(m, false);
        assertNotNull(pendiente(-10));
        assertEquals(hora, m.getProxima());
        avisos.actualizar(new Medicamento(-10, "A", 1, "ml", 2, 8, 0), false);
        assertNull(pendiente(-10));
        assertFalse(prefs.contains("prox_toma_-10"));
    }
}
