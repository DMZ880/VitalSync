package com.diegomozo.vitalsync;

import android.widget.EditText;
import android.widget.DatePicker;
import android.widget.TimePicker;
import java.util.Calendar;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.action.ViewActions.click;
import androidx.test.core.app.ActivityScenario;
import org.junit.Test;
import static org.junit.Assert.*;

public class FormularioTest {
    @Test public void recrearEdicionNoReponeUnaDosisConfirmada() {
        android.content.Context app = androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation().getTargetContext();
        com.diegomozo.vitalsync.Controllers.MedicamentoController datos =
                new com.diegomozo.vitalsync.Controllers.MedicamentoController(app);
        int id = (int) datos.registrarMedicamento(new com.diegomozo.vitalsync.Models.Medicamento(
                0, "Prueba de edición", 1, "mg", 5, 8, 1));
        android.content.Intent intent = new android.content.Intent(app, SegundoActivity.class)
                .putExtra("ID_MEDICAMENTO", id);
        try (ActivityScenario<SegundoActivity> escenario = ActivityScenario.launch(intent)) {
            assertTrue(datos.confirmarToma(datos.obtenerMedicamentoPorId(id), ""));
            escenario.recreate();
            escenario.onActivity(a -> a.findViewById(R.id.btnGuardarMedicamento).performClick());
            assertEquals(4, datos.obtenerMedicamentoPorId(id).getStockTotal(), 0);
        } finally {
            new Recordatorios(app).eliminar(id);
            try (android.database.sqlite.SQLiteDatabase db =
                         new com.diegomozo.vitalsync.Models.BaseDatosLocal(app).getWritableDatabase()) {
                db.delete("Toma", "idMedicamento=?", new String[]{"" + id});
                db.delete("Medicamento", "idMedicamento=?", new String[]{"" + id});
            }
        }
    }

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

    @Test public void conservaSeleccionYModoAlRecrear() {
        try (ActivityScenario<SegundoActivity> escenario = ActivityScenario.launch(SegundoActivity.class)) {
            String[] hora = new String[1];
            escenario.onActivity(a -> {
                ((EditText) a.findViewById(R.id.etFrecuenciaHoras)).setText("7");
                a.findViewById(R.id.fijo).performClick();
            });
            Calendar manana = Calendar.getInstance();
            manana.add(Calendar.DAY_OF_MONTH, 1);
            escenario.onActivity(a -> {
                android.view.View boton = a.findViewById(R.id.elegirHora);
                boton.requestRectangleOnScreen(new android.graphics.Rect(0, 0,
                        boton.getWidth(), boton.getHeight() * 2), true);
            });
            onView(withId(R.id.elegirHora)).perform(click());
            onView(isAssignableFrom(DatePicker.class)).check((vista, error) -> {
                if (error != null) throw error;
                ((DatePicker) vista).updateDate(manana.get(Calendar.YEAR), manana.get(Calendar.MONTH),
                        manana.get(Calendar.DAY_OF_MONTH));
            });
            onView(withId(android.R.id.button1)).perform(click());
            onView(isAssignableFrom(TimePicker.class)).check((vista, error) -> {
                if (error != null) throw error;
                TimePicker reloj = (TimePicker) vista;
                assertTrue(reloj.is24HourView());
                reloj.setHour(14);
                reloj.setMinute(35);
            });
            onView(withId(android.R.id.button1)).perform(click());
            escenario.onActivity(a -> {
                hora[0] = ((android.widget.Button) a.findViewById(R.id.elegirHora)).getText().toString();
                assertTrue(hora[0], hora[0].contains("14:35"));
                assertTrue(hora[0].startsWith(new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.ROOT)
                        .format(manana.getTime())));
            });
            escenario.recreate();
            escenario.onActivity(a -> {
                assertTrue(((android.widget.RadioButton) a.findViewById(R.id.fijo)).isChecked());
                assertEquals(hora[0], ((android.widget.Button) a.findViewById(R.id.elegirHora)).getText().toString());
                assertTrue(((android.widget.TextView) a.findViewById(R.id.prevision)).getText().toString()
                        .contains("Siguientes avisos"));
                a.findViewById(R.id.relativo).performClick();
                assertTrue(((android.widget.TextView) a.findViewById(R.id.prevision)).getText().toString()
                        .contains("estimados"));
            });
        }
    }

    @Test public void formularioOscuroPermiteLlegarHastaGuardar() {
        try (ActivityScenario<SegundoActivity> escenario = ActivityScenario.launch(SegundoActivity.class)) {
            escenario.onActivity(a -> a.getDelegate().setLocalNightMode(
                    androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES));
            escenario.onActivity(a -> {
                android.view.View guardar = a.findViewById(R.id.btnGuardarMedicamento);
                guardar.requestRectangleOnScreen(new android.graphics.Rect(0, 0,
                        guardar.getWidth(), guardar.getHeight()), true);
            });
            onView(withId(R.id.btnGuardarMedicamento)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                    androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
            escenario.onActivity(a -> assertEquals(android.content.res.Configuration.UI_MODE_NIGHT_YES,
                    a.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK));
        }
    }
}
