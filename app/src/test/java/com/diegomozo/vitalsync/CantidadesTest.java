package com.diegomozo.vitalsync;

import com.diegomozo.vitalsync.Models.Cantidades;
import org.junit.Test;
import static org.junit.Assert.*;

public class CantidadesTest {
    @Test public void decimalesYStockVacio() {
        assertEquals(0.5f, Cantidades.leer("0,5", false), 0);
        assertEquals(0.5f, Cantidades.leer(".5", false), 0);
        assertEquals(0f, Cantidades.leer("0", true), 0);
        assertEquals(8, Cantidades.horas("8"));
    }

    @Test public void entradasInvalidas() {
        for (String texto : new String[]{"", "0", "-1", ".", "1,2.3", "NaN", "1e50", "123456789"}) {
            assertThrows(NumberFormatException.class, () -> Cantidades.leer(texto, false));
        }
        for (String texto : new String[]{"0", "-2", "1.5", "2147483648"}) {
            assertThrows(NumberFormatException.class, () -> Cantidades.horas(texto));
        }
    }

    @Test public void ultimaDosisDecimal() {
        float stock = 0.3f;
        for (int i = 0; i < 3; i++) stock = Cantidades.descontar(stock, 0.1f);
        assertEquals(0f, stock, 0);
        assertThrows(IllegalArgumentException.class, () -> Cantidades.descontar(0, 0.1f));
    }
}
