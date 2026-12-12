package com.diegomozo.vitalsync;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import java.util.Map;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.List;
import com.diegomozo.vitalsync.Models.Cantidades;
import com.diegomozo.vitalsync.Models.Medicamento;

public class InventarioAdapter extends ArrayAdapter<Medicamento> {

    private final Map<Integer, Integer> porcentajes;
    private int tamanoExtra;

    public InventarioAdapter(Context context, List<Medicamento> medicamentos, Map<Integer, Integer> porcentajes) {
        super(context, 0, medicamentos);
        this.porcentajes = porcentajes;
        SharedPreferences prefs = context.getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE);
        tamanoExtra = prefs.getInt("tamanoExtra", 0);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_inventario, parent, false);
        }

        Medicamento med = getItem(position);
        TextView tvNombreInv = convertView.findViewById(R.id.tvNombreInv);
        TextView tvPorcentaje = convertView.findViewById(R.id.tvPorcentaje);
        ProgressBar pbStock = convertView.findViewById(R.id.pbStock);

        TextView detalle = convertView.findViewById(R.id.detalle);
        TextView cantidad = convertView.findViewById(R.id.cantidad);
        tvNombreInv.setTextSize(18 + tamanoExtra);
        detalle.setTextSize(14 + tamanoExtra);
        cantidad.setTextSize(14 + tamanoExtra);
        int porcentaje = porcentajes.get(med.getIdMedicamento());
        boolean bajo = med.getActivo() == 1 && (porcentaje <= 20 || med.getStockTotal() < med.getDosis());
        int color = getContext().getColor(bajo ? R.color.danger : R.color.accent);
        tvNombreInv.setText(med.getNombre());
        tvPorcentaje.setText(porcentaje + " %");
        tvPorcentaje.setTextColor(color);
        detalle.setText(unidades(med.getDosis(), med.getFormato()) + " · Cada " + med.getFrecuenciaHoras() + " h");
        cantidad.setText((med.getActivo() != 1 ? "Finalizado" : bajo ? "Por reponer" : "Disponible")
                + " · " + unidades(med.getStockTotal(), med.getFormato()));
        cantidad.setTextColor(bajo ? color : getContext().getColor(R.color.muted));
        pbStock.setProgress(porcentaje);
        pbStock.setProgressTintList(ColorStateList.valueOf(color));
        return convertView;
    }

    private String unidades(float valor, String formato) {
        if (valor == 1 && (formato.equals("pastillas") || formato.equals("gotas"))) {
            formato = formato.substring(0, formato.length() - 1);
        }
        return Cantidades.mostrar(valor).replace('.', ',') + " " + formato;
    }
}
