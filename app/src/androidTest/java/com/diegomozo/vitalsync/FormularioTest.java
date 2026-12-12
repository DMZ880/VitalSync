package com.diegomozo.vitalsync;

import android.widget.EditText;
import androidx.test.core.app.ActivityScenario;
import org.junit.Test;
import static org.junit.Assert.*;

public class FormularioTest {
    @Test public void validaEnElCampoSinPerderLoEscrito() {
        try (ActivityScenario<SegundoActivity> escenario = ActivityScenario.launch(SegundoActivity.class)) {
            escenario.onActivity(activity -> {
                EditText nombre = activity.findViewById(R.id.etNombreMedicamento);
                EditText dosis = activity.findViewById(R.id.etDosis);
                EditText stock = activity.findViewById(R.id.etStockTotal);
                EditText horas = activity.findViewById(R.id.etFrecuenciaHoras);
                nombre.setText("Demo");
                dosis.setText("0");
                stock.setText("0,3");
                horas.setText("2147483648");
                activity.findViewById(R.id.btnGuardarMedicamento).performClick();
                assertNotNull(dosis.getError());

                dosis.setText("0,1");
                activity.findViewById(R.id.btnGuardarMedicamento).performClick();
                assertEquals("0,1", dosis.getText().toString());
                assertNull(dosis.getError());
                assertNull(stock.getError());
                assertNotNull(horas.getError());
                assertEquals("Demo", nombre.getText().toString());
                assertFalse(activity.isFinishing());
            });
        }
    }
}
