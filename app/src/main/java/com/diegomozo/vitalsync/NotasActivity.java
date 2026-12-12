package com.diegomozo.vitalsync;

import androidx.appcompat.app.AlertDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import com.diegomozo.vitalsync.Controllers.MedicamentoController;
import com.diegomozo.vitalsync.Models.Nota;
import java.util.List;


public class NotasActivity extends Pantalla {

    private MedicamentoController controller;
    private ListView lvNotas;
    private List<Nota> listaNotas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notas);

        controller = new MedicamentoController(this);
        lvNotas = findViewById(R.id.lvNotas);


        lvNotas.setEmptyView(findViewById(R.id.emptyNotes));
        findViewById(R.id.emptyAction).setOnClickListener(v -> abrirInicio(false));
        cargarNotas();

        lvNotas.setOnItemClickListener((parent, view, position, id) -> {
            Nota nota = listaNotas.get(position);
            mostrarDetalleNota(nota);
        });
    }

    private void cargarNotas() {
        listaNotas = controller.obtenerListaNotas();
        ArrayAdapter<Nota> adapter = new ArrayAdapter<>(this, R.layout.item_lista_nota, listaNotas) {
            @Override public android.view.View getView(int position, android.view.View view, android.view.ViewGroup parent) {
                if (view == null) view = getLayoutInflater().inflate(R.layout.item_lista_nota, parent, false);
                Nota nota = getItem(position);
                ((TextView) view.findViewById(R.id.fechaNota)).setText(nota.fechaVisible());
                ((TextView) view.findViewById(R.id.nombreNota)).setText(nota.getNombreMedicamento());
                ((TextView) view.findViewById(R.id.textoNota)).setText(nota.getTextoNota());
                return view;
            }
        };
        lvNotas.setAdapter(adapter);
    }

    private void mostrarDetalleNota(Nota nota) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(nota.getNombreMedicamento());
        builder.setMessage(nota.fechaVisible() + "\n\n" + nota.getTextoNota());
        builder.setPositiveButton("Borrar Nota", (dialog, which) -> {
            controller.borrarNota(nota.getIdMedicamento(), nota.getFechaHora());
            cargarNotas();
        });

        builder.setNegativeButton("Cerrar", null);

        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(getColor(R.color.danger));
    }
}
