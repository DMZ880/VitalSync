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
import java.util.Calendar;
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

    private final android.os.Handler reloj = new android.os.Handler(android.os.Looper.getMainLooper());
    private long siguienteCambio;
    private boolean visible;

    private final Runnable refrescar = () -> {
        if (System.currentTimeMillis() >= siguienteCambio) {
            TomaProgramada seleccion = tomasProgramadas.isEmpty() ? null : tomasProgramadas.get(indiceTomaActual);
            new Recordatorios(this).sincronizarTodos();
            cargarUI(seleccion);
        } else {
            actualizarTarjetaToma();
        }
    };

    @Override protected void onPause() {
        visible = false;
        reloj.removeCallbacks(refrescar);
        super.onPause();
    }

    private class TomaProgramada implements Comparable<TomaProgramada> {
        Medicamento medicamento;
        long tiempo, pendiente;
        int revision;

        TomaProgramada(Medicamento m, long t) {
            this.medicamento = m;
            this.tiempo = t;
            revision = m.getRevision();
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
        Alarma.CAMBIOS.observe(this, cambio -> {
            if (visible) recargarSeleccion();
        });
        lvInventario = findViewById(R.id.lvInventario);
        inventario = savedInstanceState != null ? savedInstanceState.getBoolean("inventario")
                : getIntent().getBooleanExtra("inventario", false);
        dashboard = getLayoutInflater().inflate(R.layout.dashboard, lvInventario, false);
        lvInventario.addHeaderView(dashboard, null, false);
        dashboard.findViewById(R.id.emptyAction).setOnClickListener(v -> agregar());
        tvProximaToma = dashboard.findViewById(R.id.tvProximaToma);
        btnConfirmarToma = dashboard.findViewById(R.id.btnConfirmarToma);
        btnCambiarToma = dashboard.findViewById(R.id.btnCambiarToma);

        dashboard.findViewById(R.id.btnOmitirToma).setOnClickListener(v -> {
            if (!tomasProgramadas.isEmpty()) mostrarOmision(tomasProgramadas.get(indiceTomaActual));
        });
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
                            resolver(cita, Recordatorios.Accion.CONFIRMAR, input.getText().toString().trim(), 0));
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
        visible = true;
        new Recordatorios(this).sincronizarTodos();
        recargarSeleccion();
    }

    private void recargarSeleccion() {
        cargarUI(tomasProgramadas == null || tomasProgramadas.isEmpty()
                ? null : tomasProgramadas.get(indiceTomaActual));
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

    private void mostrarOmision(TomaProgramada cita) {
        if (cita.tiempo > System.currentTimeMillis()) return;
        Medicamento m = cita.medicamento;
        boolean relativa = cita.pendiente == 0 && !m.esFijo();
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.ROOT);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LinearLayout campos = new LinearLayout(builder.getContext());
        campos.setOrientation(LinearLayout.VERTICAL);
        int margen = Math.round(20 * getResources().getDisplayMetrics().density);
        campos.setPadding(margen, 0, margen, 0);
        EditText motivo = new EditText(builder.getContext());
        motivo.setHint("Motivo de la omisión (opcional)");
        motivo.setMaxLines(3);
        campos.addView(motivo);
        Button elegir = new Button(builder.getContext());
        if (relativa) {
            TextView pregunta = new TextView(builder.getContext());
            pregunta.setText("¿Cuándo quieres recibir el siguiente aviso?");
            campos.addView(pregunta);
            elegir.setText("Elegir fecha y hora");
            campos.addView(elegir);
        }
        android.widget.ScrollView desplazable = new android.widget.ScrollView(builder.getContext());
        desplazable.addView(campos);
        TextView detalle = new TextView(builder.getContext());
        detalle.setText(m.getNombre() + " · " + formatearDosis(m.getDosis(), m.getFormato())
                        + "\n" + formato.format(cita.tiempo)
                        + "\n\n¿Quieres registrar esta toma como omitida? No se descontarán existencias del medicamento.");
        campos.addView(detalle, 0);
        AlertDialog dialogo = builder.setTitle("Omitir toma")
                .setView(desplazable)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Omitir toma", null).show();
        Button guardar = dialogo.getButton(AlertDialog.BUTTON_POSITIVE);
        guardar.setEnabled(!relativa);
        elegir.setOnClickListener(v -> seleccionarAviso(hora -> {
            elegir.setTag(hora);
            elegir.setText(formato.format(hora));
            guardar.setEnabled(true);
        }));
        guardar.setOnClickListener(v -> {
            long aviso = relativa ? (Long) elegir.getTag() : 0;
            if (relativa && aviso <= System.currentTimeMillis()) {
                Toast.makeText(this, "Elige una fecha y hora futuras.", Toast.LENGTH_SHORT).show();
                return;
            }
            guardar.setEnabled(false);
            dialogo.dismiss();
            resolver(cita, Recordatorios.Accion.OMITIR, motivo.getText().toString().trim(), aviso);
        });
    }

    private void seleccionarAviso(java.util.function.LongConsumer aceptar) {
        Calendar ahora = Calendar.getInstance();
        android.app.DatePickerDialog fecha = new android.app.DatePickerDialog(this, (vista, anio, mes, dia) ->
                new android.app.TimePickerDialog(this, (reloj, hora, minuto) -> {
                    Calendar seleccion = Calendar.getInstance();
                    seleccion.clear();
                    seleccion.setLenient(false);
                    seleccion.set(anio, mes, dia, hora, minuto);
                    long instante;
                    try {
                        instante = seleccion.getTimeInMillis();
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, "La hora elegida no existe en esta fecha.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (instante > System.currentTimeMillis()) aceptar.accept(instante);
                    else Toast.makeText(this, "Elige una fecha y hora futuras.", Toast.LENGTH_SHORT).show();
                }, ahora.get(Calendar.HOUR_OF_DAY), ahora.get(Calendar.MINUTE), true).show(),
                ahora.get(Calendar.YEAR), ahora.get(Calendar.MONTH), ahora.get(Calendar.DAY_OF_MONTH));
        fecha.getDatePicker().setMinDate(ahora.getTimeInMillis());
        fecha.show();
    }

    private void resolver(TomaProgramada cita, Recordatorios.Accion accion, String texto, long aviso) {
        Recordatorios.Resultado resultado;
        try {
            resultado = new Recordatorios(this).resolver(cita.medicamento, cita.tiempo, cita.revision,
                    cita.pendiente, accion, texto, aviso);
        } catch (android.database.SQLException | IllegalArgumentException e) {
            Toast.makeText(this, "No se pudo registrar la toma.", Toast.LENGTH_LONG).show();
            return;
        }
        String mensaje;
        if (resultado == Recordatorios.Resultado.OBSOLETA) mensaje = "Revisa la cita y las existencias.";
        else if (resultado == Recordatorios.Resultado.FALTA_SINCRONIZAR)
            mensaje = "Registro guardado. Vuelve a Inicio para sincronizar los avisos.";
        else if (accion == Recordatorios.Accion.OMITIR) mensaje = "Toma registrada como omitida";
        else mensaje = texto.isEmpty() ? "Toma confirmada" : "Toma y nota registradas";
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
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
        cargarUI(null);
    }

    private void cargarUI(TomaProgramada seleccion) {
        try {
            cargarDatos(seleccion);
        } catch (android.database.SQLException e) {
            reloj.removeCallbacks(refrescar);
            Toast.makeText(this, "No se pudo actualizar Inicio.", Toast.LENGTH_LONG).show();
        }
    }

    private void cargarDatos(TomaProgramada seleccion) {
        long ahora = System.currentTimeMillis();
        SharedPreferences prefs = getSharedPreferences("VitalSyncPrefs", MODE_PRIVATE);
        tamanoExtra = prefs.getInt("tamanoExtra", 0);
        List<Medicamento> lista = controller.obtenerMedicamentos();

        tomasProgramadas = new ArrayList<>();
        indiceTomaActual = 0;

        Calendar manana = Calendar.getInstance();
        manana.setTimeInMillis(ahora);
        manana.add(Calendar.DAY_OF_MONTH, 1);
        manana.set(Calendar.HOUR_OF_DAY, 0);
        manana.set(Calendar.MINUTE, 0);
        manana.set(Calendar.SECOND, 0);
        manana.set(Calendar.MILLISECOND, 0);
        siguienteCambio = manana.getTimeInMillis();
        java.util.Map<Integer, Medicamento> activos = new java.util.HashMap<>();
        for (Medicamento m : lista) {
            if (Recordatorios.tieneToma(m)) {
                activos.put(m.getIdMedicamento(), m);
                if (m.getPospuesta() > ahora) siguienteCambio = Math.min(siguienteCambio, m.getPospuesta());
                if (m.getProxima() > ahora) {
                    siguienteCambio = Math.min(siguienteCambio, m.getProxima());
                } else if (m.getProxima() > 0 && m.getProxima() != m.getAvisada()) {
                    // Venció entre la sincronización y la lectura del inventario.
                    siguienteCambio = Math.min(siguienteCambio, ahora + 1000);
                }
                tomasProgramadas.add(new TomaProgramada(m, m.getProxima()));
            }
        }

        for (MedicamentoController.Pendiente p : controller.pendientes()) {
            Medicamento m = activos.get(p.medicamento);
            if (m == null) continue;
            TomaProgramada cita = new TomaProgramada(m, p.hora);
            if (p.hora > ahora) siguienteCambio = Math.min(siguienteCambio, p.hora);
            cita.pendiente = p.id;
            cita.revision = p.revision;
            tomasProgramadas.add(cita);
        }
        Collections.sort(tomasProgramadas);
        if (seleccion != null) {
            for (int i = 0; i < tomasProgramadas.size(); i++) {
                TomaProgramada t = tomasProgramadas.get(i);
                // Una cita fija puede haber pasado de proxima a una fila de Toma.
                if (t.medicamento.getIdMedicamento() == seleccion.medicamento.getIdMedicamento()
                        && t.revision == seleccion.revision && t.tiempo == seleccion.tiempo) {
                    indiceTomaActual = i;
                    break;
                }
            }
        }
        Intent entrada = getIntent();
        if (entrada.hasExtra("avisoId")) {
            for (int i = 0; i < tomasProgramadas.size(); i++) {
                TomaProgramada t = tomasProgramadas.get(i);
                if (t.medicamento.getIdMedicamento() == entrada.getIntExtra("avisoId", -1)
                        && t.revision == entrada.getIntExtra("avisoRevision", t.revision)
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
        java.util.Map<Integer, InventarioAdapter.Stock> existencias = new java.util.HashMap<>();
        for (Medicamento m : lista) {
            InventarioAdapter.Stock stock = new InventarioAdapter.Stock(m, tomas.getOrDefault(m.getIdMedicamento(), 0));
            existencias.put(m.getIdMedicamento(), stock);
            if (m.getActivo() == 1) {
                activas++;
                if (stock.porcentaje <= 20 || m.getStockTotal() < m.getDosis()) bajas.add(m.getNombre());
            }
        }
        valor(R.id.misMedicamentos, lista.size() > 3 ? "Medicamentos destacados" : "Mis medicamentos");
        valor(R.id.confirmadas, String.valueOf(controller.confirmadasHoy()));
        valor(R.id.activas, String.valueOf(activas));
        mostrarPrecision(dashboard.findViewById(R.id.precision), true);
        if (activas == 0) dashboard.findViewById(R.id.precision).setVisibility(View.GONE);
        valor(R.id.bajas, String.valueOf(bajas.size()));
        TextView aviso = dashboard.findViewById(R.id.aviso);
        aviso.setVisibility(bajas.isEmpty() ? View.GONE : View.VISIBLE);
        aviso.setText("Revisa las existencias de " + android.text.TextUtils.join(", ", bajas));
        if (!inventario) {
            lista.sort((a, b) -> Integer.compare(b.getActivo(), a.getActivo()));
            lista = lista.subList(0, Math.min(3, lista.size()));
        }
        lvInventario.setAdapter(new InventarioAdapter(this, lista, existencias));
    }

    private void valor(int id, String texto) {
        ((TextView) dashboard.findViewById(id)).setText(texto);
    }

    @SuppressLint("SetTextI18n")
    private void actualizarTarjetaToma() {
        reloj.removeCallbacks(refrescar);
        long ahora = System.currentTimeMillis();
        long cambio = siguienteCambio;
        TomaProgramada actual = tomasProgramadas.isEmpty() ? null : tomasProgramadas.get(indiceTomaActual);
        EstadoToma estado = actual == null ? EstadoToma.PROXIMA : EstadoToma.de(actual.tiempo, ahora);
        boolean atrasada = estado == EstadoToma.ATRASADA;
        boolean pendiente = estado == EstadoToma.PENDIENTE;
        int fondo = atrasada ? R.color.fondo_atrasada : pendiente ? R.color.fondo_pendiente : R.color.mint;
        int color = getColor(atrasada ? R.color.danger : pendiente ? R.color.ambar : R.color.accent);
        dashboard.findViewById(R.id.toma).setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(fondo)));
        TextView titulo = dashboard.findViewById(R.id.tituloToma);
        titulo.setText(atrasada ? "Toma atrasada" : pendiente ? "Toma pendiente" : "Próxima toma");
        titulo.setTextColor(color);
        ImageView icono = dashboard.findViewById(R.id.iconoToma);
        icono.setImageResource(atrasada ? R.drawable.ic_advertencia : R.drawable.ic_clock);
        icono.setColorFilter(color);
        btnCambiarToma.setColorFilter(color);
        btnCambiarToma.setVisibility(tomasProgramadas.size() > 1 ? View.VISIBLE : View.GONE);
        Button omitir = dashboard.findViewById(R.id.btnOmitirToma);
        omitir.setVisibility(pendiente || atrasada ? View.VISIBLE : View.GONE);
        omitir.setTextColor(color);
        int mostrar = actual == null ? View.GONE : View.VISIBLE;
        btnConfirmarToma.setVisibility(mostrar);
        dashboard.findViewById(R.id.hora).setVisibility(mostrar);
        TextView tiempo = dashboard.findViewById(R.id.tiempoToma);
        tiempo.setVisibility(mostrar);
        tiempo.setTextColor(color);
        tvProximaToma.setTextSize(18 + tamanoExtra);

        TextView aplazamiento = dashboard.findViewById(R.id.aplazamiento);
        aplazamiento.setVisibility(View.GONE);
        if (actual != null && actual.revision == actual.medicamento.getRevision()
                && actual.tiempo == actual.medicamento.getAvisada() && actual.medicamento.getPospuesta() > ahora) {
            aplazamiento.setText("Aviso pospuesto hasta las " + Alarma.hora(actual.medicamento.getPospuesta()));
            aplazamiento.setVisibility(View.VISIBLE);
        }

        int vencidas = 0;
        for (TomaProgramada cita : tomasProgramadas) {
            if (cita.tiempo > ahora) break;
            vencidas++;
        }
        TextView contador = dashboard.findViewById(R.id.contadorPendientes);
        contador.setVisibility(vencidas > 1 || (vencidas == 1 && indiceTomaActual > 0) ? View.VISIBLE : View.GONE);
        contador.setText(indiceTomaActual < vencidas
                ? (indiceTomaActual + 1) + " de " + vencidas + " pendientes"
                : vencidas + (vencidas == 1 ? " toma pendiente" : " tomas pendientes"));

        if (actual == null) {
            tvProximaToma.setText("No hay ninguna toma programada");
        } else {
            Medicamento m = actual.medicamento;
            valor(R.id.hora, new SimpleDateFormat("HH:mm · dd/MM", Locale.ROOT).format(actual.tiempo));
            tvProximaToma.setText(m.getNombre() + " · " + formatearDosis(m.getDosis(), m.getFormato()));
            tiempo.setText(EstadoToma.tiempo(actual.tiempo, ahora));
            // Los intervalos relativos pueden tener segundos y milisegundos.
            long resto = ((ahora - actual.tiempo) % EstadoToma.MINUTO + EstadoToma.MINUTO) % EstadoToma.MINUTO;
            if (!inventario) cambio = Math.min(cambio, ahora + EstadoToma.MINUTO - resto);
        }
        if (visible) reloj.postDelayed(refrescar, Math.max(1, cambio - System.currentTimeMillis()));
    }

    static String formatearDosis(float dosis, String formato) {
        String cantidad = (dosis == (long) dosis) ? String.format(java.util.Locale.getDefault(), "%d", (long) dosis) : String.format(java.util.Locale.getDefault(), "%s", dosis);
        if (formato == null) return cantidad;
        if (formato.toLowerCase().contains("pastilla")) {
            return dosis == 1f ? cantidad + " pastilla" : cantidad + " pastillas";
        }
        return cantidad + " " + formato;
    }

}
