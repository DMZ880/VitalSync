package com.diegomozo.vitalsync;

import androidx.appcompat.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.diegomozo.vitalsync.Models.BaseDatosLocal;

public class AjustesActivity extends Pantalla {

    private SeekBar sbTamanoLetra;
    private TextView tvPreviewLetra;
    private Switch swNotificaciones;
    private Button btnBorrarDatos;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ajustes);

        sbTamanoLetra = findViewById(R.id.sbTamanoLetra);
        tvPreviewLetra = findViewById(R.id.tvPreviewLetra);
        swNotificaciones = findViewById(R.id.swNotificaciones);
        btnBorrarDatos = findViewById(R.id.btnBorrarDatos);

        SharedPreferences prefs = getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE);
        int tamanoExtra = prefs.getInt("tamanoExtra", 0);
        boolean notifActivas = prefs.getBoolean("notificacionesActivas", true);

        Switch tema = findViewById(R.id.oscuro);
        tema.setChecked(prefs.getBoolean("oscuro", false));
        tema.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean("oscuro", checked).apply();
            VitalSync.aplicarTema(checked);
        });
        sbTamanoLetra.setProgress(tamanoExtra);
        tvPreviewLetra.setTextSize(18 + tamanoExtra);
        swNotificaciones.setChecked(notifActivas);

        sbTamanoLetra.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvPreviewLetra.setTextSize(18 + progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                int extra = seekBar.getProgress();
                SharedPreferences.Editor editor = getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE).edit();
                editor.putInt("tamanoExtra", extra);
                editor.apply();
                Toast.makeText(AjustesActivity.this, "Tamaño de letra actualizado", Toast.LENGTH_SHORT).show();
            }
        });

        swNotificaciones.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("notificacionesActivas", isChecked).apply();
            mostrarPrecision(findViewById(R.id.precision), false);
            new Recordatorios(this).sincronizarTodos();
        });

        btnBorrarDatos.setOnClickListener(v -> mostrarDialogoConfirmacion());

    }

    @Override protected void onResume() {
        super.onResume();
        mostrarPrecision(findViewById(R.id.precision), false);
        new Recordatorios(this).sincronizarTodos();
    }

    private void mostrarDialogoConfirmacion() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Confirmar borrado");
        builder.setMessage("¿Estás seguro de que quieres borrar todos los datos?\n\nEsta acción eliminará todos tus medicamentos, historial y recordatorios de VitalSync. No se puede deshacer.");

        builder.setPositiveButton("Sí, borrar todo", (dialog, which) -> borrarDatos());
        builder.setNegativeButton("Cancelar", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getColor(R.color.danger));
    }

    private void borrarDatos() {
        try {
            synchronized (Recordatorios.TURNO) {
                limpiarRecordatorios();
            }
        } catch (RuntimeException e) {
            Toast.makeText(this, "No se pudieron borrar todos los datos.", Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(this, "Todos los datos han sido borrados", Toast.LENGTH_LONG).show();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void limpiarRecordatorios() {
        Recordatorios recordatorios = new Recordatorios(this);
        for (com.diegomozo.vitalsync.Models.Medicamento m :
                new com.diegomozo.vitalsync.Controllers.MedicamentoController(this).obtenerMedicamentos()) {
            recordatorios.eliminar(m.getIdMedicamento());
        }
        BaseDatosLocal dbHelper = new BaseDatosLocal(this);
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            db.beginTransaction();
            try {
                db.execSQL("DELETE FROM Toma");
                db.execSQL("DELETE FROM Alarma");
                db.execSQL("DELETE FROM Medicamento");
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }

        SharedPreferences.Editor editor = getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE).edit();
        editor.clear().putBoolean("oscuro", getSharedPreferences("VitalSyncPrefs", MODE_PRIVATE).getBoolean("oscuro", false));
        editor.apply();
    }
}
