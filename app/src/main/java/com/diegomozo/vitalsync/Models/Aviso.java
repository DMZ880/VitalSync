package com.diegomozo.vitalsync.Models;

/** Identidad de una publicación concreta, también tras sucesivos aplazamientos. */
public final class Aviso {
    public final int id, revision;
    public final long hora, fila;
    public final String token;

    public Aviso(int id, int revision, long hora, long fila, String token) {
        this.id = id;
        this.revision = revision;
        this.hora = hora;
        this.fila = fila;
        this.token = token;
    }

    public boolean vigente(Medicamento m, long ahora) {
        return m != null && id == m.getIdMedicamento() && revision == m.getRevision()
                && hora > 0 && hora <= ahora && hora == m.getAvisada()
                && token != null && token.equals(m.getTokenAviso()) && m.getPospuesta() == 0
                && m.getActivo() == 1 && m.getDosis() > 0 && m.getStockTotal() >= m.getDosis()
                && (m.esFijo() ? fila > 0 && m.getProxima() > ahora : fila == 0 && m.getProxima() == hora);
    }

    public static long entrega(long ahora, int minutos, Medicamento m) {
        if (minutos != 5 && minutos != 10 && minutos != 15 && minutos != 30)
            throw new IllegalArgumentException("Duración no válida");
        long destino = Math.addExact(ahora, minutos * 60000L);
        return m.esFijo() && destino >= m.getProxima() ? 0 : destino;
    }
}
