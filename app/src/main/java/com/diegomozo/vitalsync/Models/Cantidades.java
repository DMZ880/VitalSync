package com.diegomozo.vitalsync.Models;

import java.math.BigDecimal;

public final class Cantidades {
    private Cantidades() {}

    public static float leer(String texto, boolean admiteCero) {
        String valor = texto.trim().replace(',', '.');
        if (!valor.matches("[0-9]+([.][0-9]+)?|[.][0-9]+")) {
            throw new NumberFormatException();
        }
        BigDecimal decimal = new BigDecimal(valor);
        if (!admiteCero && decimal.signum() == 0) throw new NumberFormatException();
        return convertir(decimal);
    }

    private static float convertir(BigDecimal decimal) {
        float valor = decimal.floatValue();
        if (!Float.isFinite(valor) || decimal.compareTo(new BigDecimal(Float.toString(valor))) != 0) {
            throw new NumberFormatException();
        }
        return valor;
    }

    public static int horas(String texto) {
        int horas = Integer.parseInt(texto.trim());
        if (horas <= 0) throw new NumberFormatException();
        return horas;
    }

    public static String mostrar(float valor) {
        if (!Float.isFinite(valor)) return "";
        return new BigDecimal(Float.toString(valor)).stripTrailingZeros().toPlainString();
    }

    public static float descontar(float stock, float dosis) {
        if (!Float.isFinite(stock) || !Float.isFinite(dosis) || dosis <= 0 || stock < dosis) {
            throw new IllegalArgumentException();
        }
        // Restar los decimales visibles evita perder la última dosis por redondeo binario.
        return convertir(new BigDecimal(Float.toString(stock)).subtract(new BigDecimal(Float.toString(dosis))));
    }
}
