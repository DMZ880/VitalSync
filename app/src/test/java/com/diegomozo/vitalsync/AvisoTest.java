package com.diegomozo.vitalsync;

import com.diegomozo.vitalsync.Models.Aviso;
import com.diegomozo.vitalsync.Models.Medicamento;
import org.junit.Test;
import static org.junit.Assert.*;

public class AvisoTest {
    private final long hora = 86_300_000L;
    private final Medicamento m = new Medicamento(1, "A", 1, "ml", 2, 8, 1)
            .horario(hora, hora, hora).aviso("a", 0);
    private final Aviso a = new Aviso(1, 0, hora, 0, "a");

    @Test public void duracionesDesdeSeleccionInclusoAlCruzarMedianoche() {
        for (int min : new int[]{5, 10, 15, 30})
            assertEquals(hora + 12345 + min * 60000L, Aviso.entrega(hora + 12345, min, m));
        assertEquals(hora, m.getProxima());
    }

    @Test(expected = IllegalArgumentException.class) public void rechazaOtraDuracion() {
        Aviso.entrega(hora, 20, m);
    }

    @Test public void fijaExcluyeIgualdadYEntregaTardia() {
        m.modo(true, "UTC", 0).horario(hora, hora + 600000, hora);
        assertEquals(0, Aviso.entrega(hora, 10, m));
        assertEquals(0, Aviso.entrega(hora, 15, m));
        assertEquals(hora + 599999, Aviso.entrega(hora + 299999, 5, m));
        assertFalse(a.vigente(m, hora));
        Aviso fijo = new Aviso(1, 0, hora, 3, "a");
        assertTrue(fijo.vigente(m, hora));
        assertFalse(fijo.vigente(m, m.getProxima()));
    }

    @Test public void generacionYReferenciaExacta() {
        assertTrue(a.vigente(m, hora));
        assertFalse(new Aviso(2, 0, hora, 0, "a").vigente(m, hora));
        assertFalse(new Aviso(1, 1, hora, 0, "a").vigente(m, hora));
        assertFalse(new Aviso(1, 0, hora - 1, 0, "a").vigente(m, hora));
        assertFalse(a.vigente(m.aviso("a", hora + 1), hora));
        assertFalse(a.vigente(m.aviso("b", 0), hora));
    }
}
