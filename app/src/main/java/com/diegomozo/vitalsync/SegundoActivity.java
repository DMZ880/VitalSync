package com.diegomozo.vitalsync;

import android.os.Bundle;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import java.util.Calendar;
import java.text.SimpleDateFormat;
import java.util.Locale;
import android.widget.TextView;
import com.diegomozo.vitalsync.Models.Cantidades;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;

import com.diegomozo.vitalsync.Controllers.MedicamentoController;
import com.diegomozo.vitalsync.Models.Medicamento;

public class SegundoActivity extends Pantalla {

    private EditText etNombre, etDosis, etStock, etFrecuencia;
    private Spinner spFormato;
    private Button btnGuardar;
    private ImageView btnVolver;
    private MedicamentoController controller;
    private Medicamento original;
    private long seleccion;
    private Button elegir;
    private TextView prevision;
    private int idModificar = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.segundo_activity);

        controller = new MedicamentoController(this);

        etNombre = findViewById(R.id.etNombreMedicamento);
        etDosis = findViewById(R.id.etDosis);
        spFormato = findViewById(R.id.spinnerFormato);
        etStock = findViewById(R.id.etStockTotal);
        etFrecuencia = findViewById(R.id.etFrecuenciaHoras);
        btnGuardar = findViewById(R.id.btnGuardarMedicamento);
        btnVolver = findViewById(R.id.btnVolverSecundario);

        String[] formatos = {"mg", "ml", "pastillas", "gotas", "g"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_item, formatos);
        adapter.setDropDownViewResource(R.layout.spinner_item);
        spFormato.setAdapter(adapter);

        if (getIntent().hasExtra("ID_MEDICAMENTO")) {
            idModificar = getIntent().getIntExtra("ID_MEDICAMENTO", -1);
            Medicamento m = controller.obtenerMedicamentoPorId(idModificar);
            if (m == null) {
                Toast.makeText(this, "El medicamento ya no existe", Toast.LENGTH_LONG).show();
                finish();
                return;
            } else {
                original = m;
                TextView titulo = findViewById(R.id.tituloMedicamento);
                titulo.setText("Editar medicamento");
                btnGuardar.setText("Guardar cambios");
                etNombre.setText(m.getNombre());
                etDosis.setText(Cantidades.mostrar(m.getDosis()));
                etStock.setText(Cantidades.mostrar(m.getStockTotal()));
                etFrecuencia.setText(String.valueOf(m.getFrecuenciaHoras()));
                for (int i = 0; i < formatos.length; i++) {
                    if (formatos[i].equals(m.getFormato())) {
                        spFormato.setSelection(i);
                        break;
                    }
                }
            }
        }

        elegir = findViewById(R.id.elegirHora);
        prevision = findViewById(R.id.prevision);
        TextView inicio = findViewById(R.id.inicio);
        inicio.setText(original == null ? "Primera toma" : "Próxima toma");
        seleccion = original == null ? propuesta() : original.getProxima();
        if (savedInstanceState != null) seleccion = savedInstanceState.getLong("seleccion", seleccion);
        elegir.setOnClickListener(v -> elegirFecha());
        mostrarHorario();
        btnVolver.setOnClickListener(v -> finish());
        btnGuardar.setOnClickListener(v -> guardarDatos());
    }

    private static long propuesta() {
        return (System.currentTimeMillis() / 60000 + 60) * 60000;
    }

    private static String fecha(long instante) {
        return new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.ROOT).format(instante);
    }

    private void mostrarHorario() {
        elegir.setText(fecha(seleccion) + " · Cambiar");
        String inicio = original != null && original.getPrimera() > 0
                ? "Inicio de la pauta actual: " + fecha(original.getPrimera()) + "\n" : "";
        prevision.setText(inicio + "Android puede retrasar los avisos si no permite alarmas exactas.");
    }

    private void elegirFecha() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(seleccion > System.currentTimeMillis() ? seleccion : propuesta());
        DatePickerDialog fecha = new DatePickerDialog(this, (vista, anio, mes, dia) ->
                new TimePickerDialog(this, (reloj, hora, minuto) -> {
                    c.clear();
                    c.setLenient(false);
                    c.set(anio, mes, dia, hora, minuto);
                    try {
                        seleccion = c.getTimeInMillis();
                        mostrarHorario();
                    } catch (IllegalArgumentException ex) {
                        Toast.makeText(this, "Esa hora no existe en tu zona horaria", Toast.LENGTH_LONG).show();
                    }
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show(),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        fecha.getDatePicker().setMinDate(System.currentTimeMillis());
        fecha.show();
    }

    @Override protected void onSaveInstanceState(Bundle estado) {
        estado.putLong("seleccion", seleccion);
        super.onSaveInstanceState(estado);
    }

    private void guardarDatos() {
        etNombre.setError(null);
        etDosis.setError(null);
        etStock.setError(null);
        etFrecuencia.setError(null);
        String nombre = etNombre.getText().toString().trim();
        String dosisStr = etDosis.getText().toString().trim();
        String stockStr = etStock.getText().toString().trim();
        String frecuenciaStr = etFrecuencia.getText().toString().trim();

        if (nombre.isEmpty()) {
            error(etNombre, "Escribe el nombre del medicamento");
            return;
        }
        float dosis, stock;
        int frecuencia;
        try {
            dosis = Cantidades.leer(dosisStr, false);
        } catch (NumberFormatException e) {
            error(etDosis, "Introduce una dosis válida mayor que cero");
            return;
        }
        try {
            stock = Cantidades.leer(stockStr, true);
            if (stock >= dosis) Cantidades.descontar(stock, dosis);
        } catch (NumberFormatException e) {
            error(etStock, "Usa cero o una cantidad positiva con menos cifras");
            return;
        }
        try {
            frecuencia = Cantidades.horas(frecuenciaStr);
        } catch (NumberFormatException e) {
            error(etFrecuencia, "Introduce un número entero de horas mayor que cero");
            return;
        }

        String formato = spFormato.getSelectedItem().toString();
        Medicamento med = new Medicamento(idModificar, nombre, dosis, formato, stock, frecuencia, 1);
        boolean editar = idModificar != -1;
        boolean reiniciar = !editar || seleccion != original.getProxima()
                || frecuencia != original.getFrecuenciaHoras();
        if (reiniciar && seleccion <= System.currentTimeMillis()) {
            elegir.requestFocus();
            Toast.makeText(this, "Elige una fecha y hora futuras para iniciar la pauta", Toast.LENGTH_LONG).show();
            return;
        }
        if (reiniciar) med.horario(seleccion, seleccion, 0);
        try {
            int idGuardado;
            if (editar) {
                idGuardado = idModificar;
                if (!controller.actualizarMedicamento(med)) {
                    error(etNombre, "El medicamento ya no existe");
                    return;
                }
            } else {
                long id = controller.registrarMedicamento(med);
                if (id == -1) {
                    Toast.makeText(this, "No se pudo guardar el medicamento", Toast.LENGTH_LONG).show();
                    return;
                }
                idGuardado = (int) id;
            }
            Medicamento guardado = controller.obtenerMedicamentoPorId(idGuardado);
            if (guardado != null) new Recordatorios(this).actualizar(guardado, reiniciar);
        } catch (android.database.SQLException e) {
            Toast.makeText(this, "No se pudo guardar el medicamento", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, editar ? "Cambios guardados" : "Medicamento guardado", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void error(EditText campo, String mensaje) {
        campo.requestFocus();
        campo.setError(mensaje);
    }
}
