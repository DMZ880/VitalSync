package com.diegomozo.vitalsync.Models;

import java.util.TimeZone;

/** Instantes en milisegundos UTC. Compatible con API 24 sin java.time. */
public final class Pauta {
    private static final long HORA = 3600000L;

    private Pauta() {}

    public static boolean valida(long hora, long ahora, boolean cambia) {
        return !cambia || hora > ahora;
    }

    public static long relativa(long confirmacion, int horas) {
        return confirmacion + horas * HORA;
    }

    // Sumar en el reloj civil de la zona original, sin reiniciar a medianoche.
    public static long fija(long inicio, int horas, long despues, TimeZone zona) {
        if (horas <= 0) throw new IllegalArgumentException();
        if (despues < inicio) return inicio;
        long paso = horas * HORA;
        long base = inicio + zona.getOffset(inicio);
        long local = despues + zona.getOffset(despues);
        long indice = Math.max(1, (local - base) / paso);
        while (true) {
            long pared = base + indice++ * paso;
            // En una hora repetida se elige la segunda aparición. En un salto
            // se desplaza solo esa cita por el hueco, sin mover el ancla.
            int antes = zona.getOffset(pared - 36 * HORA);
            int despuesDelCambio = zona.getOffset(pared + 36 * HORA);
            long candidato = pared - despuesDelCambio;
            if (zona.getOffset(candidato) != despuesDelCambio) candidato = pared - antes;
            if (candidato > despues) return candidato;
        }
    }
}
