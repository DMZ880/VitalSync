package com.diegomozo.vitalsync;

import com.diegomozo.vitalsync.Models.Medicamento;
import com.diegomozo.vitalsync.Models.Aviso;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.NotificationCompat;

public class Alarma extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // Solo las dos alarmas explícitas pueden entregar una cita individual.
        String accion = intent.getAction();
        boolean entrega = accion == null || Recordatorios.POSPUESTA.equals(accion);
        if (entrega != intent.hasExtra("id")) return;
        PendingResult pendiente = goAsync();
        Recordatorios.COLA.execute(() -> {
            try {
                Recordatorios recordatorios = new Recordatorios(context);
                if (entrega) recordatorios.recibir(intent);
                else recordatorios.sincronizarTodos();
                cambios();
            } catch (RuntimeException e) {
                android.util.Log.e("VitalSync", "Error de entrega", e);
            } finally {
                pendiente.finish();
            }
        });
    }

    static final androidx.lifecycle.MutableLiveData<Long> CAMBIOS = new androidx.lifecycle.MutableLiveData<>();

    static void cambios() {
        CAMBIOS.postValue(System.currentTimeMillis());
    }

    private static final String CANAL = "vitalsync_alarma_fuerte";

    static boolean permitida(Context contexto) {
        NotificationManager nm = contexto.getSystemService(NotificationManager.class);
        if (!nm.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel canal = nm.getNotificationChannel(CANAL);
            if (canal != null && canal.getImportance() == NotificationManager.IMPORTANCE_NONE) return false;
        }
        return true;
    }

    static String hora(long destino) {
        String patron = android.text.format.DateUtils.isToday(destino) ? "HH:mm" : "HH:mm · dd/MM";
        return new java.text.SimpleDateFormat(patron, java.util.Locale.ROOT).format(destino);
    }

    static Intent accion(Context context, Class<?> clase, Aviso a) {
        return new Intent(context, clase)
                .setData(Uri.parse("vitalsync://aviso/" + a.id + "/" + a.revision + "/" + a.hora + "/" + a.token))
                .putExtra("avisoId", a.id).putExtra("avisoRevision", a.revision)
                .putExtra("avisoHora", a.hora).putExtra("fila", a.fila).putExtra("token", a.token);
    }

    static Aviso leer(Intent i) {
        return new Aviso(i.getIntExtra("avisoId", -1), i.getIntExtra("avisoRevision", -1),
                i.getLongExtra("avisoHora", 0), i.getLongExtra("fila", -1), i.getStringExtra("token"));
    }

    static void mostrar(Context context, Medicamento m, Aviso a, boolean pospuesta) {
        int id = m.getIdMedicamento();
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = CANAL;

        Uri sonidoAlarma = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sonidoAlarma == null) {
            sonidoAlarma = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, "Recordatorios de tomas", NotificationManager.IMPORTANCE_HIGH);
            AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build();
            channel.setSound(sonidoAlarma, audioAttributes);
            channel.enableVibration(true);

            nm.createNotificationChannel(channel);
        }

        Intent i = accion(context, MainActivity.class, a);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, id, i, PendingIntent.FLAG_IMMUTABLE);
        PendingIntent confirmar = PendingIntent.getBroadcast(context, id,
                accion(context, ConfirmarToma.class, a), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent aplazar = PendingIntent.getActivity(context, id,
                accion(context, PosponerActivity.class, a).putExtra("nombre", m.getNombre()), PendingIntent.FLAG_IMMUTABLE);

        String detalle = m.getNombre() + " · " + MainActivity.formatearDosis(m.getDosis(), m.getFormato());
        String original = "Programada para " + new java.text.SimpleDateFormat("dd/MM/yyyy · HH:mm",
                java.util.Locale.ROOT).format(a.hora);
        android.app.Notification publica = new NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(R.drawable.ic_pill).setContentTitle("VitalSync")
                .setContentText("Tienes un recordatorio").build();
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(R.drawable.ic_pill)
                .setColor(context.getColor(R.color.accent))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publica)
                .setContentTitle(pospuesta ? "Recordatorio pospuesto" : "¡Hora de tu medicación!")
                .setContentText(detalle + " · " + original)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(detalle + "\n" + original))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setSound(sonidoAlarma)
                .setContentIntent(pi)
                .addAction(new NotificationCompat.Action.Builder(R.drawable.ic_pill, "Confirmar toma", confirmar)
                        .setAuthenticationRequired(true).setShowsUserInterface(false).build())
                .addAction(new NotificationCompat.Action.Builder(R.drawable.ic_clock, "Posponer", aplazar)
                        .setAuthenticationRequired(true).build())
                .setAutoCancel(true);

        nm.notify(id, builder.addExtras(i.getExtras()).build());
    }
}
