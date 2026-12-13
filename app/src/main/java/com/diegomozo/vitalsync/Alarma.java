package com.diegomozo.vitalsync;

import com.diegomozo.vitalsync.Models.Medicamento;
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
        Recordatorios recordatorios = new Recordatorios(context);
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || Intent.ACTION_TIME_CHANGED.equals(intent.getAction())
                || Intent.ACTION_TIMEZONE_CHANGED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())
                || android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(intent.getAction())) {
            recordatorios.sincronizarTodos();
            return;
        }
        int id = intent.getIntExtra("id", -1);
        recordatorios.recibir(id, intent.getLongExtra("hora", 0), intent.getIntExtra("revision", 0));
    }

    static void mostrar(Context context, Medicamento m) {
        int id = m.getIdMedicamento();
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = "vitalsync_alarma_fuerte";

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

        Intent i = new Intent(context, MainActivity.class)
                .putExtra("avisoRevision", m.getRevision())
                .putExtra("avisoId", id).putExtra("avisoHora", m.getAvisada());
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("VitalSync: ¡Hora de tu medicación!")
                .setContentText(m.getNombre() + " · " +
                        new java.text.SimpleDateFormat("HH:mm · dd/MM", java.util.Locale.ROOT).format(m.getAvisada()))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setSound(sonidoAlarma)
                .setContentIntent(pi)
                .setAutoCancel(true);

        android.os.Bundle cita = new android.os.Bundle();
        cita.putLong("avisoHora", m.getAvisada());
        cita.putInt("avisoRevision", m.getRevision());
        nm.notify(id, builder.addExtras(cita).build());
    }
}