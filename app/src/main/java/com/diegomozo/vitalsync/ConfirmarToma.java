package com.diegomozo.vitalsync;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import com.diegomozo.vitalsync.Models.Aviso;
import com.diegomozo.vitalsync.Models.Medicamento;
import com.diegomozo.vitalsync.Controllers.MedicamentoController;

public class ConfirmarToma extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        PendingResult pendiente = goAsync();
        Context app = context.getApplicationContext();
        Recordatorios.COLA.execute(() -> {
            try {
                Recordatorios avisos = new Recordatorios(app);
                if (avisos.bloqueado()) {
                    mensaje(app, "Desbloquea el dispositivo y vuelve a pulsar.");
                    return;
                }
                Aviso a = Alarma.leer(intent);
                Recordatorios.Resultado resultado = avisos.confirmar(a);
                if (resultado == Recordatorios.Resultado.GUARDADA) {
                    mensaje(app, "Toma confirmada");
                } else {
                    mensaje(app, resultado == Recordatorios.Resultado.FALTA_SINCRONIZAR
                            ? "Toma guardada. Comprueba los avisos en Inicio."
                            : "Aviso caducado. Revisa Inicio.");
                    // Reintentar solo la programación del medicamento, nunca el descuento.
                    Medicamento m = new MedicamentoController(app).obtenerMedicamentoPorId(a.id);
                    if (m != null) avisos.actualizar(m, false);
                }
            } catch (RuntimeException e) {
                Log.e("VitalSync", "Error en la confirmación rápida", e);
                mensaje(app, "Comprueba la toma en Inicio.");
            } finally {
                Alarma.cambios();
                pendiente.finish();
            }
        });
    }

    private static void mensaje(Context app, String texto) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app, texto, Toast.LENGTH_SHORT).show());
    }
}
