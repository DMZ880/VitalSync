package com.diegomozo.vitalsync;

import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.text.SimpleDateFormat;
import java.util.Locale;
import com.diegomozo.vitalsync.Models.Aviso;

public class PosponerActivity extends AppCompatActivity {
    private boolean guardando;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        Aviso aviso = Alarma.leer(getIntent());
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int margen = Math.round(20 * getResources().getDisplayMetrics().density);
        panel.setPadding(margen, margen, margen, margen / 2);
        scroll.addView(panel);
        texto(panel, "Posponer recordatorio", 21);
        texto(panel, getIntent().getStringExtra("nombre") + " · " +
                new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.ROOT).format(aviso.hora), 16);
        texto(panel, "¿Cuándo quieres que te avise?", 16);
        for (int[] par : new int[][]{{5, 10}, {15, 30}}) {
            LinearLayout fila = new LinearLayout(this);
            panel.addView(fila);
            for (int minutos : par) {
                Button boton = new com.google.android.material.button.MaterialButton(this);
                boton.setText(minutos + " min");
                boton.setContentDescription(minutos + " minutos");
                boton.setOnClickListener(v -> posponer(aviso, minutos));
                LinearLayout.LayoutParams ancho = new LinearLayout.LayoutParams(0, -2, 1);
                ancho.setMargins(margen / 6, 0, margen / 6, 0);
                fila.addView(boton, ancho);
            }
        }
        Button cancelar = new Button(this, null, android.R.attr.borderlessButtonStyle);
        cancelar.setText("Cancelar");
        cancelar.setTextColor(getColor(R.color.accent));
        cancelar.setAllCaps(false);
        cancelar.setOnClickListener(v -> finish());
        panel.addView(cancelar);
        setContentView(scroll);
    }

    private void texto(LinearLayout panel, String mensaje, int sp) {
        TextView texto = new TextView(this);
        texto.setText(mensaje);
        texto.setTextSize(sp);
        texto.setTextColor(getColor(R.color.ink));
        texto.setPadding(0, 0, 0, Math.round(10 * getResources().getDisplayMetrics().density));
        panel.addView(texto);
    }

    private void posponer(Aviso aviso, int minutos) {
        if (guardando) return;
        guardando = true;
        long seleccion = System.currentTimeMillis();
        Recordatorios.COLA.execute(() -> {
            try {
                String mensaje = new Recordatorios(this).posponer(aviso, minutos, seleccion);
                Alarma.cambios();
                runOnUiThread(() -> terminar(mensaje));
            } catch (RuntimeException e) {
                android.util.Log.e("VitalSync", "Error al posponer", e);
                runOnUiThread(() -> terminar("Comprueba el aviso en Inicio."));
            }
        });
    }

    private void terminar(String mensaje) {
        Toast.makeText(getApplicationContext(), mensaje, Toast.LENGTH_LONG).show();
        if (Recordatorios.COINCIDENCIA.equals(mensaje)) guardando = false;
        else finish();
    }
}
