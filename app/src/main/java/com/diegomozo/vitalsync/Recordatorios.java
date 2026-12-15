package com.diegomozo.vitalsync;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.app.KeyguardManager;
import android.util.Log;
import com.diegomozo.vitalsync.Models.Aviso;

import com.diegomozo.vitalsync.Controllers.MedicamentoController;
import com.diegomozo.vitalsync.Models.Medicamento;

class Recordatorios {
    private static final String REINTENTO = "reintentar:";
    // Serializa la interacción con Android. La integridad de cada escritura reside en SQLite.
    static final Object TURNO = new Object();
    static final String POSPUESTA = "com.diegomozo.vitalsync.POSPUESTA";
    static final java.util.concurrent.Executor COLA = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final MedicamentoController datos;
    private final Context context;
    private final SharedPreferences prefs;
    private final AlarmManager alarmas;

    Recordatorios(Context context) {
        this(context, new MedicamentoController(context.getApplicationContext()));
    }

    Recordatorios(Context context, MedicamentoController datos) {
        this.context = context.getApplicationContext();
        this.datos = datos;
        prefs = context.getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE);
        alarmas = context.getSystemService(AlarmManager.class);
    }

    static boolean tieneToma(Medicamento m) {
        return m != null && m.getActivo() == 1 && m.getFrecuenciaHoras() > 0
                && m.getDosis() > 0 && Float.isFinite(m.getStockTotal())
                && m.getStockTotal() >= m.getDosis();
    }

    void sincronizarTodos() {
        synchronized (TURNO) {
            try {
                SharedPreferences.Editor limpieza = prefs.edit();
                for (Medicamento m : datos.obtenerMedicamentos()) {
                    limpieza.remove("prox_toma_" + m.getIdMedicamento());
                    try {
                        sincronizar(m, false);
                    } catch (RuntimeException e) {
                        Log.e("VitalSync", "Error de sincronización", e);
                    }
                }
                limpieza.apply();
            } catch (RuntimeException e) {
                Log.e("VitalSync", "No se pudieron leer los avisos", e);
            }
        }
    }

    void eliminar(int id) {
        synchronized (TURNO) {
            try {
                datos.invalidarAviso(id);
                cancelar(id);
                prefs.edit().remove("prox_toma_" + id).apply();
            } catch (RuntimeException e) {
                Log.e("VitalSync", "No se pudo cancelar el aviso", e);
            }
        }
    }

    private void cancelar(int id) {
        cancelarAlarma(id, null);
        cancelarAlarma(id, POSPUESTA);
        context.getSystemService(NotificationManager.class).cancel(id);
    }

    void cancelarAlarma(int id, String accion) {
        PendingIntent aviso = PendingIntent.getBroadcast(context, id, new Intent(context, Alarma.class).setAction(accion),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (aviso != null) {
            alarmas.cancel(aviso);
            aviso.cancel();
        }
    }

    void actualizar(Medicamento m, boolean reiniciar) {
        synchronized (TURNO) {
            try {
                int id = m.getIdMedicamento();
                if (reiniciar) cancelar(id);
                Medicamento actual = datos.obtenerMedicamentoPorId(id);
                sincronizar(actual == null ? m : actual, false);
            } catch (RuntimeException e) {
                Log.e("VitalSync", "No se pudo sincronizar el medicamento", e);
            }
        }
    }

    boolean permitida() {
        return Alarma.permitida(context);
    }

    private boolean habilitado() {
        return prefs.getBoolean("notificacionesActivas", true) && permitida();
    }

    private void sincronizar(Medicamento m, boolean directa) {
        int id = m.getIdMedicamento();
        if (!tieneToma(m)) {
            eliminar(id);
            return;
        }
        long ahora = System.currentTimeMillis();
        boolean vencida = m.getProxima() <= ahora && datos.vencer(m, ahora);
        if (vencida) m = datos.obtenerMedicamentoPorId(id);
        if (!tieneToma(m) || !prefs.getBoolean("notificacionesActivas", true)) {
            eliminar(id);
            return;
        }
        // La ordinaria permanece armada aunque falle o se retrase el aviso adicional.
        try {
            if (m.getProxima() > ahora && m.getProxima() != m.getAvisada())
                programar(m, false);
            else cancelarAlarma(id, null);
        } finally {
            // Aunque falle el rearme, intentar entregar lo que ya ha vencido.
            sincronizarAviso(m, ahora, vencida, directa);
        }
    }

    private void sincronizarAviso(Medicamento m, long ahora, boolean vencida, boolean directa) {
        int id = m.getIdMedicamento();

        if (!permitida()) {
            datos.invalidarAviso(id);
            cancelarAlarma(id, POSPUESTA);
            context.getSystemService(NotificationManager.class).cancel(id);
            return;
        }
        if (m.getPospuesta() == 0) {
            cancelarAlarma(id, POSPUESTA);
            boolean reintentar = m.getTokenAviso() != null && m.getTokenAviso().startsWith(REINTENTO);
            if ((vencida && directa) || ((vencida || reintentar) && ahora - m.getAvisada() < 3600000L)) {
                if (reintentar) {
                    String token = java.util.UUID.randomUUID().toString();
                    if (m.getAvisada() > ahora || !datos.cambiarEntrega(identidad(m), 0, 0, token)) return;
                    m.aviso(token, 0);
                }
                try {
                    publicar(m, false);
                } catch (RuntimeException error) {
                    // Distinguir un fallo explícito de una notificación descartada por el usuario.
                    datos.cambiarEntrega(identidad(m), 0, 0, REINTENTO + m.getTokenAviso());
                    throw error;
                }
            } else if (vencida || reintentar) {
                if (reintentar) datos.invalidarAviso(id);
                context.getSystemService(NotificationManager.class).cancel(id);
            } else if (m.getTokenAviso() == null) {
                // Las notificaciones de v6 carecían de token y aún pueden abrir la cita.
                NotificationManager nm = context.getSystemService(NotificationManager.class);
                for (android.service.notification.StatusBarNotification n : nm.getActiveNotifications()) {
                    if (n.getId() == id && (m.getAvisada() == 0
                            || n.getNotification().extras.containsKey("token"))) nm.cancel(id);
                }
            }
            return;
        }
        if (m.getPospuesta() > ahora) {
            programar(m, true);
            retirar(m, m.getAvisada(), m.getRevision(), m.getTokenAviso());
            return;
        }
        // Una sola recuperación explícita, incluso fuera de la ventana ordinaria.
        Aviso a = identidad(m);
        String nuevo = java.util.UUID.randomUUID().toString();
        if (datos.cambiarEntrega(a, m.getPospuesta(), 0, nuevo)) {
            try {
                cancelarAlarma(id, POSPUESTA);
                publicar(datos.obtenerMedicamentoPorId(id), true);
            } catch (RuntimeException e) {
                datos.cambiarEntrega(new Aviso(id, a.revision, a.hora, a.fila, nuevo), 0, m.getPospuesta(), a.token);
                throw e;
            }
        }
    }

    private Aviso identidad(Medicamento m) {
        return new Aviso(m.getIdMedicamento(), m.getRevision(), m.getAvisada(),
                datos.filaAviso(m), m.getTokenAviso());
    }

    void publicar(Medicamento m, boolean pospuesta) {
        if (m == null) return;
        Aviso a = identidad(m);
        if (a.vigente(m, System.currentTimeMillis())) Alarma.mostrar(context, m, a, pospuesta);
    }

    void programar(Medicamento m, boolean pospuesta) {
        int id = m.getIdMedicamento();
        long hora = pospuesta ? m.getPospuesta() : m.getProxima();
        Intent intent = new Intent(context, Alarma.class).putExtra("id", id).putExtra("hora", hora)
                .putExtra("revision", m.getRevision());
        if (pospuesta) intent.setAction(POSPUESTA).putExtra("token", m.getTokenAviso());
        // Solo las alarmas reutilizan el identificador de su ranura, nunca las acciones.
        PendingIntent aviso = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (permiteExactas(context)) {
            try {
                alarmas.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hora, aviso);
                return;
            } catch (SecurityException ignorada) {
                // Se ha revocado el acceso a alarmas exactas.
            }
        }
        alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hora, aviso);
    }

    static boolean permiteExactas(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    boolean bloqueado() {
        KeyguardManager bloqueo = context.getSystemService(KeyguardManager.class);
        return bloqueo.isKeyguardLocked() || bloqueo.isDeviceLocked();
    }

    static final String COINCIDENCIA = "El aplazamiento alcanzaría la siguiente toma. Elige menos minutos.";

    String posponer(Aviso a, int minutos, long seleccion) {
        synchronized (TURNO) {
            Medicamento m = datos.obtenerMedicamentoPorId(a.id);
            if (bloqueado() || !habilitado() || !a.vigente(m, System.currentTimeMillis()) || !visible(a))
                return "El aviso ya no está disponible. Revisa Inicio.";
            long destino = Aviso.entrega(seleccion, minutos, m);
            if (destino == 0) return COINCIDENCIA;
            if (!datos.cambiarEntrega(a, 0, destino, a.token)) return "La cita ha cambiado. Revisa Inicio.";
            try {
                programar(m.aviso(a.token, destino), true);
            } catch (RuntimeException e) {
                datos.cambiarEntrega(a, destino, 0, a.token);
                Log.e("VitalSync", "No se pudo aplazar", e);
                return "No se pudo programar el aviso. Revisa Inicio.";
            }
            retirar(m, a.hora, a.revision, a.token);
            return "Recordatorio pospuesto hasta las " + Alarma.hora(destino);
        }
    }

    void retirar(Medicamento m, long hora, int revision, String token) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        for (android.service.notification.StatusBarNotification aviso : nm.getActiveNotifications()) {
            if (aviso.getId() != m.getIdMedicamento()) continue;
            android.os.Bundle extras = aviso.getNotification().extras;
            if (extras.getLong("avisoHora", m.getAvisada()) == hora
                    && extras.getInt("avisoRevision", m.getRevision()) == revision
                    && (token == null || token.equals(extras.getString("token")))) nm.cancel(aviso.getId());
        }
    }

    enum Accion { CONFIRMAR, OMITIR }
    enum Resultado { OBSOLETA, GUARDADA, FALTA_SINCRONIZAR }

    boolean visible(Aviso a) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        for (android.service.notification.StatusBarNotification n : nm.getActiveNotifications()) {
            if (n.getId() == a.id && a.token.equals(n.getNotification().extras.getString("token"))) return true;
        }
        return false;
    }

    Resultado confirmar(Aviso a) {
        synchronized (TURNO) {
            Medicamento m = datos.obtenerMedicamentoPorId(a.id);
            if (bloqueado() || !habilitado() || !a.vigente(m, System.currentTimeMillis()) || !visible(a))
                return Resultado.OBSOLETA;
            return resolver(m, a.hora, a.revision, a.fila, Accion.CONFIRMAR, null, 0, a);
        }
    }

    // Entrada común para Inicio y notificaciones. La cita original identifica la acción.
    Resultado resolver(Medicamento m, long programada, int revision, long pendiente,
                       Accion accion, String texto, long siguienteAviso) {
        synchronized (TURNO) {
            return resolver(m, programada, revision, pendiente, accion, texto, siguienteAviso, null);
        }
    }

    private Resultado resolver(Medicamento m, long programada, int revision, long pendiente,
                               Accion accion, String texto, long siguienteAviso, Aviso aviso) {
        if (pendiente == 0 && revision != m.getRevision()) return Resultado.OBSOLETA;
        boolean guardada;
        if (aviso != null) guardada = datos.confirmarAviso(m, aviso);
        else if (accion == Accion.OMITIR)
            guardada = datos.omitirToma(m, programada, pendiente, texto, siguienteAviso);
        else guardada = datos.confirmarToma(m, programada, pendiente, texto);
        if (!guardada) return Resultado.OBSOLETA;

        int id = m.getIdMedicamento();
        boolean retirada = true;
        try {
            retirar(m, programada, revision, null);
        } catch (RuntimeException error) {
            retirada = false;
            Log.e("VitalSync", "Error al retirar el aviso", error);
        }
        // Un fallo de NotificationManager no debe impedir el siguiente aviso ordinario.
        try {
            Medicamento actual = datos.obtenerMedicamentoPorId(id);
            if (actual != null) sincronizar(actual, false);
        } catch (RuntimeException error) {
            android.util.Log.e("VitalSync", "Error al sincronizar los avisos", error);
            return Resultado.FALTA_SINCRONIZAR;
        }
        return retirada ? Resultado.GUARDADA : Resultado.FALTA_SINCRONIZAR;
    }

    void recibir(Intent intent) {
        synchronized (TURNO) {
            Medicamento m = datos.obtenerMedicamentoPorId(intent.getIntExtra("id", -1));
            if (m == null || m.getRevision() != intent.getIntExtra("revision", -1)) return;
            long hora = intent.getLongExtra("hora", 0);
            boolean extra = POSPUESTA.equals(intent.getAction());
            if (extra && (hora != m.getPospuesta() || m.getTokenAviso() == null
                    || !m.getTokenAviso().equals(intent.getStringExtra("token")))) return;
            if (!extra && hora != m.getProxima()) return;
            sincronizar(m, true);
        }
    }
}
