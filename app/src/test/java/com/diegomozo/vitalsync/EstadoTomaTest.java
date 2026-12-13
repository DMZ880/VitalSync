package com.diegomozo.vitalsync;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class EstadoTomaTest {
    @Test public void limitesAlMilisegundo() {
        long hora = 123456789L;
        assertEquals(EstadoToma.PROXIMA, EstadoToma.de(hora, hora - 1));
        assertEquals(EstadoToma.PENDIENTE, EstadoToma.de(hora, hora));
        assertEquals(EstadoToma.PENDIENTE, EstadoToma.de(hora, hora + 1799999));
        assertEquals(EstadoToma.ATRASADA, EstadoToma.de(hora, hora + 1800000));
    }

    @Test public void tiemposAlrededorDeLaCita() {
        assertEquals("En 2 h y 30 min", EstadoToma.tiempo(9000000, 0));
        assertEquals("En 1 min", EstadoToma.tiempo(1, 0));
        assertEquals("Ahora", EstadoToma.tiempo(0, 59999));
        assertEquals("Hace 1 min", EstadoToma.tiempo(0, 60000));
        assertEquals("Hace 2 h y 15 min", EstadoToma.tiempo(0, 8100000));
        assertEquals("Hace 1 día y 3 h", EstadoToma.tiempo(0, 97200000));
    }
}
