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

    static final class Stock {
        final int porcentaje;
        final String referencia;

        Stock(Medicamento m, int confirmadas) {
            java.math.BigDecimal disponible = new java.math.BigDecimal(Float.toString(m.getStockTotal()));
            java.math.BigDecimal dosis = new java.math.BigDecimal(Float.toString(m.getDosis()));
            java.math.BigDecimal total = disponible.add(dosis.multiply(java.math.BigDecimal.valueOf(confirmadas)));
            referencia = total.stripTrailingZeros().toPlainString().replace('.', ',');
            porcentaje = total.signum() > 0 ? disponible.movePointRight(2)
                    .divide(total, 0, java.math.RoundingMode.HALF_UP).intValue() : 0;
        }
    }

    private final Map<Integer, Stock> existencias;
    private int tamanoExtra;

    public InventarioAdapter(Context context, List<Medicamento> medicamentos, Map<Integer, Stock> existencias) {
        super(context, 0, medicamentos);
        this.existencias = existencias;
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
        Stock stock = existencias.get(med.getIdMedicamento());
        int porcentaje = stock.porcentaje;
        boolean bajo = med.getActivo() == 1 && (porcentaje <= 20 || med.getStockTotal() < med.getDosis());
        boolean finalizada = med.getActivo() != 1;
        int color = getContext().getColor(finalizada ? R.color.texto_finalizada : bajo ? R.color.danger : R.color.accent);
        convertView.setBackgroundTintList(finalizada
                ? ColorStateList.valueOf(getContext().getColor(R.color.finalizada)) : null);
        android.widget.ImageView icono = convertView.findViewById(R.id.iconoReceta);
        icono.setImageTintList(ColorStateList.valueOf(color));
        tvNombreInv.setTextColor(finalizada ? color : getContext().getColor(R.color.ink));
        detalle.setTextColor(finalizada ? color : getContext().getColor(R.color.muted));
        tvNombreInv.setText(med.getNombre());
        tvPorcentaje.setText(porcentaje + " %");
        tvPorcentaje.setTextColor(color);
        detalle.setText(unidades(med.getDosis(), med.getFormato()) + " · Cada " + med.getFrecuenciaHoras() + " h");
        cantidad.setText((finalizada ? "Receta finalizada" : bajo ? "Por reponer" : "Disponible")
                + " · " + Cantidades.mostrar(med.getStockTotal()).replace('.', ',') + " de "
                + stock.referencia + " " + med.getFormato());
        cantidad.setTextColor(finalizada || bajo ? color : getContext().getColor(R.color.muted));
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
