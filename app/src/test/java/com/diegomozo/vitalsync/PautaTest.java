package com.diegomozo.vitalsync;

import com.diegomozo.vitalsync.Models.Pauta;
import java.time.LocalDateTime;
import java.util.TimeZone;
import org.junit.Test;
import static org.junit.Assert.*;

public class PautaTest {
    private static final TimeZone MADRID = TimeZone.getTimeZone("Europe/Madrid");

    private long hora(String fecha) {
        return LocalDateTime.parse(fecha).atZone(MADRID.toZoneId()).toInstant().toEpochMilli();
    }

    @Test public void validaHoyMananaYPasado() {
        long ahora = hora("2026-12-31T10:00");
        assertTrue(Pauta.valida(hora("2026-12-31T14:00"), ahora, true));
        assertTrue(Pauta.valida(hora("2027-01-01T00:00"), ahora, true));
        assertFalse(Pauta.valida(ahora, ahora, true));
        assertFalse(Pauta.valida(ahora - 1, ahora, true));
        assertTrue(Pauta.valida(ahora - 1, ahora, false));
    }

    @Test public void fijaPuntualTardiaYTrasVariosDias() {
        long inicio = hora("2026-12-31T08:00");
        long tarde = hora("2026-12-31T16:00");
        assertEquals(tarde, Pauta.fija(inicio, 8, inicio, MADRID));
        assertEquals(tarde, Pauta.fija(inicio, 8, hora("2026-12-31T08:35"), MADRID));
        assertEquals(hora("2027-01-01T00:00"), Pauta.fija(inicio, 8, tarde, MADRID));
        assertEquals(hora("2027-02-01T08:00"), Pauta.fija(inicio, 8, hora("2027-02-01T06:00"), MADRID));
        assertEquals(hora("2027-01-01T05:00"), Pauta.fija(inicio, 7, tarde + 7 * 3600000, MADRID));
    }

    @Test public void relativaTardia() {
        assertEquals(hora("2026-12-31T16:35"), Pauta.relativa(hora("2026-12-31T08:35"), 8));
        assertEquals(hora("2027-01-01T00:50"), Pauta.relativa(hora("2026-12-31T16:50"), 8));
    }

    @Test public void veranoInviernoYHoraInexistente() {
        for (String dia : new String[]{"2026-03-28", "2026-10-24"}) {
            long inicio = hora(dia + "T08:00");
            long fin = Pauta.fija(inicio, 24, inicio, MADRID);
            assertEquals(8, java.time.Instant.ofEpochMilli(fin).atZone(MADRID.toZoneId()).getHour());
            assertEquals(dia.contains("-03-") ? 23 : 25, (fin - inicio) / 3600000);
            assertEquals(24, (Pauta.relativa(inicio, 24) - inicio) / 3600000);
        }
        long base = hora("2026-03-28T02:30");
        long salto = Pauta.fija(base, 24, base, MADRID);
        assertEquals(hora("2026-03-29T03:30"), salto);
        assertEquals(hora("2026-03-30T02:30"), Pauta.fija(base, 24, salto, MADRID));
        base = hora("2026-10-24T02:30");
        long repetida = Pauta.fija(base, 24, base, MADRID);
        assertEquals(25, (repetida - base) / 3600000);
        assertEquals(hora("2026-10-26T02:30"), Pauta.fija(base, 24, repetida, MADRID));
    }
}
