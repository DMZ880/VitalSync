package com.diegomozo.vitalsync;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.diegomozo.vitalsync.Controllers.MedicamentoController;
import com.diegomozo.vitalsync.Models.Medicamento;

final class Recordatorios {
    private final Context context;
    private final SharedPreferences prefs;
    private final AlarmManager alarmas;

    Recordatorios(Context context) {
        this.context = context.getApplicationContext();
        prefs = context.getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE);
        alarmas = context.getSystemService(AlarmManager.class);
    }

    static boolean tieneToma(Medicamento m) {
        return m != null && m.getActivo() == 1 && m.getFrecuenciaHoras() > 0
                && m.getDosis() > 0 && Float.isFinite(m.getStockTotal())
                && m.getStockTotal() >= m.getDosis();
    }

    void sincronizarTodos() {
        for (Medicamento m : new MedicamentoController(context).obtenerMedicamentos()) {
            actualizar(m, false);
        }
    }

    void eliminar(int id) {
        cancelar(id);
        prefs.edit().remove("prox_toma_" + id).apply();
    }

    private void cancelar(int id) {
        PendingIntent aviso = PendingIntent.getBroadcast(context, id, new Intent(context, Alarma.class),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (aviso != null) {
            alarmas.cancel(aviso);
            aviso.cancel();
        }
        context.getSystemService(NotificationManager.class).cancel(id);
    }

    void actualizar(Medicamento m, boolean reiniciar) {
        int id = m.getIdMedicamento();
        if (!tieneToma(m)) {
            eliminar(id);
            return;
        }
        String clave = "prox_toma_" + id;
        long hora = prefs.getLong(clave, 0);
        long ahora = System.currentTimeMillis();
        if (reiniciar || hora == 0) {
            hora = ahora + m.getFrecuenciaHoras() * 3600000L;
            prefs.edit().putLong(clave, hora).apply();
            context.getSystemService(NotificationManager.class).cancel(id);
        }
        if (!prefs.getBoolean("notificacionesActivas", true)) {
            cancelar(id);
            return;
        }
        // No volver a avisar de tomas vencidas al abrir la app o reiniciar el móvil.
        if (hora <= ahora) return;

        Intent intent = new Intent(context, Alarma.class).putExtra("id", id).putExtra("hora", hora);
        // El id identifica el mismo PendingIntent aunque cambie la hora.
        PendingIntent aviso = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmas.canScheduleExactAlarms()) {
            try {
                alarmas.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hora, aviso);
                return;
            } catch (SecurityException ignorada) {
                // Se ha revocado el acceso a alarmas exactas.
            }
        }
        alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hora, aviso);
    }

    boolean vigente(int id, long hora) {
        return hora > 0 && hora <= System.currentTimeMillis()
                && prefs.getBoolean("notificacionesActivas", true)
                && prefs.getLong("prox_toma_" + id, 0) == hora;
    }
}
