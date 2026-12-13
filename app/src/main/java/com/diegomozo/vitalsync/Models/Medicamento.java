package com.diegomozo.vitalsync.Models;

public class Medicamento {
    private int idMedicamento;
    private String nombre;
    private float dosis;
    private String formato;
    private float stockTotal;
    private int frecuenciaHoras;
    private int activo;
    private String tokenAviso;
    private long pospuesta;

    public Medicamento aviso(String token, long entrega) {
        tokenAviso = token;
        pospuesta = entrega;
        return this;
    }

    public String getTokenAviso() { return tokenAviso; }
    public long getPospuesta() { return pospuesta; }

    private boolean fijo;
    private String zona;
    private int revision;

    public Medicamento modo(boolean fijo, String zona, int revision) {
        this.fijo = fijo;
        this.zona = zona;
        this.revision = revision;
        return this;
    }

    public boolean esFijo() { return fijo; }
    public String getZona() { return zona; }
    public int getRevision() { return revision; }

    public long siguienteFija(long despues) {
        return Pauta.fija(primera, frecuenciaHoras, despues, java.util.TimeZone.getTimeZone(zona));
    }

    private long primera, proxima, avisada;

    public Medicamento horario(long inicio, long siguiente, long ultimoAviso) {
        primera = inicio;
        proxima = siguiente;
        avisada = ultimoAviso;
        return this;
    }

    public long getPrimera() { return primera; }
    public long getProxima() { return proxima; }
    public long getAvisada() { return avisada; }

    public Medicamento(int idMedicamento, String nombre, float dosis, String formato, float stockTotal, int frecuenciaHoras, int activo) {
        this.idMedicamento = idMedicamento;
        this.nombre = nombre;
        this.dosis = dosis;
        this.formato = formato;
        this.stockTotal = stockTotal;
        this.frecuenciaHoras = frecuenciaHoras;
        this.activo = activo;
    }

    public int getIdMedicamento() { return idMedicamento; }
    public String getNombre() { return nombre; }
    public float getDosis() { return dosis; }
    public String getFormato() { return formato; }
    public float getStockTotal() { return stockTotal; }
    public int getFrecuenciaHoras() { return frecuenciaHoras; }
    public int getActivo() { return activo; }
}