package com.diegomozo.vitalsync;

import android.annotation.SuppressLint;
import androidx.appcompat.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import com.diegomozo.vitalsync.Controllers.MedicamentoController;
import com.diegomozo.vitalsync.Models.Medicamento;

public class MainActivity extends Pantalla {

    private MedicamentoController controller;
    private TextView tvProximaToma;
    private Button btnConfirmarToma;
    private ImageView btnCambiarToma;
    private ListView lvInventario;
    private boolean inventario;
    private View dashboard;
    private List<TomaProgramada> tomasProgramadas;
    private int indiceTomaActual = 0;
    private int tamanoExtra = 0;

    private final Runnable refrescar = () -> {
        new Recordatorios(this).sincronizarTodos();
        cargarUI();
    };

    @Override protected void onPause() {
        dashboard.removeCallbacks(refrescar);
        super.onPause();
    }

    private class TomaProgramada implements Comparable<TomaProgramada> {
        Medicamento medicamento;
        long tiempo, pendiente;

        TomaProgramada(Medicamento m, long t) {
            this.medicamento = m;
            this.tiempo = t;
        }

        @Override
        public int compareTo(TomaProgramada otra) {
            return Long.compare(this.tiempo, otra.tiempo);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        controller = new MedicamentoController(this);
        lvInventario = findViewById(R.id.lvInventario);
        inventario = savedInstanceState != null ? savedInstanceState.getBoolean("inventario")
                : getIntent().getBooleanExtra("inventario", false);
        dashboard = getLayoutInflater().inflate(R.layout.dashboard, lvInventario, false);
        lvInventario.addHeaderView(dashboard, null, false);
        dashboard.findViewById(R.id.emptyAction).setOnClickListener(v -> agregar());
        tvProximaToma = dashboard.findViewById(R.id.tvProximaToma);
        btnConfirmarToma = dashboard.findViewById(R.id.btnConfirmarToma);
        btnCambiarToma = dashboard.findViewById(R.id.btnCambiarToma);

        btnConfirmarToma.setOnClickListener(v -> {
            if (tomasProgramadas != null && !tomasProgramadas.isEmpty()) {
                TomaProgramada cita = tomasProgramadas.get(indiceTomaActual);
                Medicamento medActual = cita.medicamento;
                if (medActual.getStockTotal() >= medActual.getDosis()) {
                    AlertDialog.Builder builder = new AlertDialog.Builder(this);
                    builder.setTitle("Confirmar toma");
                    builder.setMessage(medActual.getNombre() + " · " +
                            formatearDosis(medActual.getDosis(), medActual.getFormato()) + "\n" +
                            new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.ROOT).format(cita.tiempo));
                    EditText input = new EditText(builder.getContext());
                    input.setHint("Nota clínica (opcional)");
                    builder.setView(input);
                    builder.setPositiveButton("Confirmar", (dialog, which) ->
                            confirmar(cita, input.getText().toString().trim()));
                    builder.setNegativeButton("Cancelar", null);

                    builder.show();
                }
            }
        });



        btnCambiarToma.setOnClickListener(v -> {
            if (tomasProgramadas != null && tomasProgramadas.size() > 1) {
                indiceTomaActual = (indiceTomaActual + 1) % tomasProgramadas.size();
                actualizarTarjetaToma();
            } else {
                Toast.makeText(this, "No hay más tomas programadas", Toast.LENGTH_SHORT).show();
            }
        });

        lvInventario.setOnItemClickListener((parent, view, position, id) -> {
            Medicamento m = (Medicamento) parent.getItemAtPosition(position);
            mostrarDetalleMedicamento(m);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        new Recordatorios(this).sincronizarTodos();
        cargarUI();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        inventario = intent.getBooleanExtra("inventario", false);
        lvInventario.setSelection(0);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("inventario", inventario);
        super.onSaveInstanceState(state);
    }

    private void confirmar(TomaProgramada cita, String nota) {
        Medicamento medicamento = cita.medicamento;
        try {
            if (!controller.confirmarToma(medicamento, cita.tiempo, cita.pendiente, nota)) {
                cargarUI();
                Toast.makeText(this, "El inventario ha cambiado. Revisa la toma.", Toast.LENGTH_LONG).show();
                return;
            }
        } catch (android.database.SQLException | IllegalArgumentException e) {
            Toast.makeText(this, "No se registró la toma. Revisa las existencias.", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, nota.isEmpty() ? "Toma confirmada" : "Toma y nota registradas", Toast.LENGTH_SHORT).show();
        int id = medicamento.getIdMedicamento();
        Medicamento actual = controller.obtenerMedicamentoPorId(id);
        if (actual != null) {
            new Recordatorios(this).actualizar(actual, cita.pendiente == 0 && !actual.esFijo());
            if (actual.getAvisada() == cita.tiempo) getSystemService(android.app.NotificationManager.class).cancel(id);
        }
        cargarUI();
    }

    private void actualizarRecordatorio(int id) {
        Medicamento actual = controller.obtenerMedicamentoPorId(id);
        if (actual != null) new Recordatorios(this).actualizar(actual, true);
    }

    private void mostrarDetalleMedicamento(Medicamento m) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(m.getNombre());

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 40, 60, 20);

        TextView tvDetalle = new TextView(this);
        tvDetalle.setText("Cantidad restante: " + m.getStockTotal() + " " + m.getFormato() + "\n\n" +
                "Frecuencia: Cada " + m.getFrecuenciaHoras() + " horas\n\n" +
                "Estado: " + (m.getActivo() == 1 ? "Receta Activa" : "Receta Finalizada"));
        tvDetalle.setTextSize(16);
        tvDetalle.setTextColor(getColor(R.color.ink));
        layout.addView(tvDetalle);

        builder.setView(layout);

        builder.setPositiveButton(m.getActivo() == 1 ? "Finalizar receta" : "Restablecer", (dialog, which) -> {
            int nuevoEstado = m.getActivo() == 1 ? 0 : 1;
            controller.cambiarEstadoPrescripcion(m.getIdMedicamento(), nuevoEstado);
            actualizarRecordatorio(m.getIdMedicamento());
            cargarUI();
        });

        builder.setNeutralButton("Modificar", (dialog, which) -> {
            Intent intent = new Intent(MainActivity.this, SegundoActivity.class);
            intent.putExtra("ID_MEDICAMENTO", m.getIdMedicamento());
            startActivity(intent);
        });

        builder.setNegativeButton("Cerrar", null);
        AlertDialog detalle = builder.create();
        if (m.getStockTotal() <= 0 || m.getActivo() == 0) {
            Button eliminar = new Button(this, null, android.R.attr.borderlessButtonStyle);
            eliminar.setText("Eliminar de la lista");
            eliminar.setTextColor(getColor(R.color.danger));
            eliminar.setAllCaps(false);
            eliminar.setTextSize(16 + tamanoExtra);
            layout.addView(eliminar);
            eliminar.setOnClickListener(v -> confirmarEliminacion(m, detalle));
        }

        detalle.show();
    }

    private void confirmarEliminacion(Medicamento m, AlertDialog detalle) {
        new AlertDialog.Builder(this)
                .setTitle("¿Eliminar de la lista?")
                .setMessage("«" + m.getNombre() + "» dejará de aparecer en Inicio e Inventario. "
                        + "Se conservarán las tomas y las notas.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    boolean eliminado;
                    try {
                        eliminado = controller.eliminarDeLista(m.getIdMedicamento());
                    } catch (android.database.SQLException e) {
                        Toast.makeText(this, "No se pudo eliminar el medicamento.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (eliminado) new Recordatorios(this).eliminar(m.getIdMedicamento());
                    detalle.dismiss();
                    cargarUI();
                    Toast.makeText(this, eliminado ? "Medicamento eliminado de la lista"
                            : "El inventario ha cambiado. Revisa el medicamento.", Toast.LENGTH_LONG).show();
                }).show();
    }

    private void cargarUI() {
        SharedPreferences prefs = getSharedPreferences("VitalSyncPrefs", MODE_PRIVATE);
        tamanoExtra = prefs.getInt("tamanoExtra", 0);
        List<Medicamento> lista = controller.obtenerMedicamentos();

        tomasProgramadas = new ArrayList<>();
        indiceTomaActual = 0;

        dashboard.removeCallbacks(refrescar);
        long ahora = System.currentTimeMillis();
        long siguiente = Long.MAX_VALUE;
        java.util.Map<Integer, Medicamento> activos = new java.util.HashMap<>();
        for (Medicamento m : lista) {
            if (Recordatorios.tieneToma(m)) {
                activos.put(m.getIdMedicamento(), m);
                if (m.getProxima() > ahora) siguiente = Math.min(siguiente, m.getProxima());
                tomasProgramadas.add(new TomaProgramada(m, m.getProxima()));
            }
        }

        if (siguiente != Long.MAX_VALUE) dashboard.postDelayed(refrescar, siguiente - ahora + 100);
        for (MedicamentoController.Pendiente p : controller.pendientes()) {
            Medicamento m = activos.get(p.medicamento);
            if (m == null) continue;
            TomaProgramada cita = new TomaProgramada(m, p.hora);
            cita.pendiente = p.id;
            tomasProgramadas.add(cita);
        }
        Collections.sort(tomasProgramadas);
        Intent entrada = getIntent();
        if (entrada.hasExtra("avisoId")) {
            for (int i = 0; i < tomasProgramadas.size(); i++) {
                TomaProgramada t = tomasProgramadas.get(i);
                if (t.medicamento.getIdMedicamento() == entrada.getIntExtra("avisoId", -1)
                        && t.tiempo == entrada.getLongExtra("avisoHora", 0)) indiceTomaActual = i;
            }
            entrada.removeExtra("avisoId");
        }
        actualizarTarjetaToma();

        seleccionar(inventario ? R.id.nav_box : R.id.nav_home);
        ((TextView) findViewById(R.id.titulo)).setText(inventario ? "Inventario" : "VitalSync");
        String fecha = new SimpleDateFormat("EEEE, d 'de' MMMM", new Locale("es", "ES")).format(new Date());
        ((TextView) findViewById(R.id.fecha)).setText(inventario
                ? lista.size() + (lista.size() == 1 ? " medicamento" : " medicamentos") : "Hoy · " + fecha);
        dashboard.findViewById(R.id.resumen).setVisibility(inventario || lista.isEmpty() ? View.GONE : View.VISIBLE);
        dashboard.findViewById(R.id.empty).setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
        java.util.Map<Integer, Integer> tomas = controller.tomasPorMedicamento();
        int activas = 0;
        List<String> bajas = new ArrayList<>();
        java.util.Map<Integer, Integer> porcentajes = new java.util.HashMap<>();
        for (Medicamento m : lista) {
            float inicial = m.getStockTotal() + m.getDosis() * tomas.getOrDefault(m.getIdMedicamento(), 0);
            int porcentaje = inicial > 0 ? Math.round(100 * (m.getStockTotal() / inicial)) : 0;
            porcentajes.put(m.getIdMedicamento(), porcentaje);
            if (m.getActivo() == 1) {
                activas++;
                if (porcentaje <= 20 || m.getStockTotal() < m.getDosis()) bajas.add(m.getNombre());
            }
        }
        valor(R.id.misMedicamentos, lista.size() > 3 ? "Medicamentos destacados" : "Mis medicamentos");
        valor(R.id.confirmadas, String.valueOf(controller.confirmadasHoy()));
        valor(R.id.activas, String.valueOf(activas));
        valor(R.id.bajas, String.valueOf(bajas.size()));
        TextView aviso = dashboard.findViewById(R.id.aviso);
        aviso.setVisibility(bajas.isEmpty() ? View.GONE : View.VISIBLE);
        aviso.setText("Revisa las existencias de " + android.text.TextUtils.join(", ", bajas));
        if (!inventario) {
            lista.sort((a, b) -> Integer.compare(b.getActivo(), a.getActivo()));
            lista = lista.subList(0, Math.min(3, lista.size()));
        }
        lvInventario.setAdapter(new InventarioAdapter(this, lista, porcentajes));
    }

    private void valor(int id, String texto) {
        ((TextView) dashboard.findViewById(id)).setText(texto);
    }

    @SuppressLint("SetTextI18n")
    private void actualizarTarjetaToma() {
        btnConfirmarToma.setVisibility(tomasProgramadas.isEmpty() ? View.GONE : View.VISIBLE);
        dashboard.findViewById(R.id.hora).setVisibility(tomasProgramadas.isEmpty() ? View.GONE : View.VISIBLE);
        if (!tomasProgramadas.isEmpty()) {
            TomaProgramada actual = tomasProgramadas.get(indiceTomaActual);
            String horaTomaStr = new SimpleDateFormat("HH:mm · dd/MM", Locale.getDefault())
                    .format(new Date(actual.tiempo));

            String dosisFormateada = formatearDosis(actual.medicamento.getDosis(), actual.medicamento.getFormato());
            valor(R.id.tituloToma, actual.tiempo <= System.currentTimeMillis() ? "Toma pendiente" : "Próxima toma");
            valor(R.id.hora, horaTomaStr);
            tvProximaToma.setText(actual.medicamento.getNombre() + " · " + dosisFormateada);
            tvProximaToma.setAlpha(0.65f);
            tvProximaToma.animate().alpha(1f).setDuration(160).start();

            btnConfirmarToma.setEnabled(true);
            if (tomasProgramadas.size() > 1) {
                btnCambiarToma.setVisibility(View.VISIBLE);
            } else {
                btnCambiarToma.setVisibility(View.GONE);
            }
        } else {
            valor(R.id.tituloToma, "Próxima toma");
            tvProximaToma.setText("No hay ninguna toma programada");
            btnConfirmarToma.setEnabled(false);
            btnCambiarToma.setVisibility(View.GONE);
        }
        tvProximaToma.setTextSize(18 + tamanoExtra);
    }
    private String formatearDosis(float dosis, String formato) {
        String cantidad = (dosis == (long) dosis) ? String.format(java.util.Locale.getDefault(), "%d", (long) dosis) : String.format(java.util.Locale.getDefault(), "%s", dosis);
        if (formato.toLowerCase().contains("pastilla")) {
            return dosis == 1f ? cantidad + " pastilla" : cantidad + " pastillas";
        }
        return cantidad + " " + formato;
    }

}
