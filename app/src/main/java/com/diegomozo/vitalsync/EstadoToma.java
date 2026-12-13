package com.diegomozo.vitalsync;

enum EstadoToma {
    PROXIMA, PENDIENTE, ATRASADA;

    static final long MINUTO = 60_000L;
    // Umbral exclusivamente visual.
    static final long UMBRAL_ATRASO = 30 * MINUTO;

    static EstadoToma de(long hora, long ahora) {
        if (hora > ahora) return PROXIMA;
        return ahora - hora >= UMBRAL_ATRASO ? ATRASADA : PENDIENTE;
    }

    static String tiempo(long hora, long ahora) {
        boolean futura = hora > ahora;
        long minutos = futura ? 1 + (hora - ahora - 1) / MINUTO : (ahora - hora) / MINUTO;
        if (minutos == 0) return "Ahora";
        long dias = minutos / 1440;
        long horas = minutos / 60 % 24;
        long resto = minutos % 60;
        StringBuilder duracion = new StringBuilder();
        if (dias > 0) duracion.append(dias).append(dias == 1 ? " día" : " días");
        if (horas > 0) {
            if (dias > 0) duracion.append(" y ");
            duracion.append(horas).append(" h");
        }
        if (resto > 0 && (dias == 0 || horas == 0)) {
            if (duracion.length() > 0) duracion.append(" y ");
            duracion.append(resto).append(" min");
        }
        return (futura ? "En " : "Hace ") + duracion;
    }
}
