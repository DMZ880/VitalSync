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
        // Eliminar las claves antiguas solo después de abrir la base ya migrada.
        SharedPreferences.Editor limpieza = prefs.edit();
        for (Medicamento m : new MedicamentoController(context).obtenerMedicamentos()) {
            limpieza.remove("prox_toma_" + m.getIdMedicamento());
            actualizar(m, false);
        }
        limpieza.apply();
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
        actualizar(m, reiniciar, false);
    }

    private void actualizar(Medicamento m, boolean reiniciar, boolean entregadaPorAndroid) {
        int id = m.getIdMedicamento();
        if (!tieneToma(m)) {
            eliminar(id);
            return;
        }
        long ahora = System.currentTimeMillis();
        if (reiniciar) cancelar(id);
        boolean activas = prefs.getBoolean("notificacionesActivas", true);
        long hora = m.getProxima();
        if (hora <= ahora) {
            MedicamentoController datos = new MedicamentoController(context);
            if (datos.vencer(m, ahora)) {
                Medicamento actual = datos.obtenerMedicamentoPorId(id);
                if (actual.esFijo()) actualizar(actual, false);
                // Una recuperación tras varias citas no debe generar una ráfaga.
                // Si Android retrasó la entrega, mantener el aviso incluso fuera de la ventana.
                if (activas && (entregadaPorAndroid || ahora - actual.getAvisada() < 3600000L)) {
                    Alarma.mostrar(context, actual);
                }
            }
            if (!activas) cancelar(id);
            return;
        }
        if (!activas) {
            cancelar(id);
            return;
        }

        Intent intent = new Intent(context, Alarma.class).putExtra("id", id).putExtra("hora", hora)
                .putExtra("revision", m.getRevision());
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

    enum Accion { CONFIRMAR, OMITIR }
    enum Resultado { OBSOLETA, GUARDADA, FALTA_SINCRONIZAR }

    // Entrada común para Inicio y futuros receptores. La cita original identifica la acción.
    Resultado resolver(Medicamento m, long programada, int revision, long pendiente,
                       Accion accion, String texto, long siguienteAviso) {
        MedicamentoController datos = new MedicamentoController(context);
        if (pendiente == 0 && revision != m.getRevision()) return Resultado.OBSOLETA;
        boolean guardada = accion == Accion.OMITIR
                ? datos.omitirToma(m, programada, pendiente, texto, siguienteAviso)
                : datos.confirmarToma(m, programada, pendiente, texto);
        if (!guardada) return Resultado.OBSOLETA;

        int id = m.getIdMedicamento();
        try {
            NotificationManager nm = context.getSystemService(NotificationManager.class);
            for (android.service.notification.StatusBarNotification aviso : nm.getActiveNotifications()) {
                if (aviso.getId() != id) continue;
                android.os.Bundle extras = aviso.getNotification().extras;
                // Los avisos de v5 no incluían la identidad en la notificación visible.
                if (extras.getLong("avisoHora", m.getAvisada()) == programada
                        && extras.getInt("avisoRevision", m.getRevision()) == revision) nm.cancel(id);
            }
            Medicamento actual = datos.obtenerMedicamentoPorId(id);
            if (actual != null) actualizar(actual, false);
        } catch (RuntimeException error) {
            android.util.Log.e("VitalSync", "Error al sincronizar los avisos", error);
            return Resultado.FALTA_SINCRONIZAR;
        }
        return Resultado.GUARDADA;
    }

    void recibir(int id, long hora, int revision) {
        Medicamento m = new MedicamentoController(context).obtenerMedicamentoPorId(id);
        if (m != null && m.getProxima() == hora && m.getRevision() == revision) actualizar(m, false, true);
    }
}
