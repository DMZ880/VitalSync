package com.diegomozo.vitalsync.Controllers;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import com.diegomozo.vitalsync.Models.BaseDatosLocal;
import com.diegomozo.vitalsync.Models.Medicamento;
import com.diegomozo.vitalsync.Models.Cantidades;

public class MedicamentoController {

    private final BaseDatosLocal dbHelper;

    public MedicamentoController(Context context) {
        this(new BaseDatosLocal(context));
    }

    public MedicamentoController(BaseDatosLocal helper) {
        dbHelper = helper;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        try {
            db.execSQL("ALTER TABLE Medicamento ADD COLUMN activo INTEGER DEFAULT 1");
        } catch (Exception e) {}
        db.close();
    }

    public long registrarMedicamento(Medicamento medicamento) {
        if (medicamento.getNombre() == null || medicamento.getNombre().trim().isEmpty()) return -1;
        if (medicamento.getFrecuenciaHoras() <= 0) return -1;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("nombre", medicamento.getNombre());
        values.put("dosis", medicamento.getDosis());
        values.put("formato", medicamento.getFormato());
        values.put("stockTotal", medicamento.getStockTotal());
        values.put("frecuenciaHoras", medicamento.getFrecuenciaHoras());
        values.put("activo", medicamento.getActivo());

        long id = db.insert("Medicamento", null, values);
        db.close();
        return id;
    }

    public List<Medicamento> obtenerMedicamentos() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        List<Medicamento> lista = new ArrayList<>();
        Cursor cursor = db.rawQuery("SELECT * FROM Medicamento WHERE archivado=0", null);

        if (cursor.moveToFirst()) {
            do {
                Medicamento med = new Medicamento(
                        cursor.getInt(cursor.getColumnIndexOrThrow("idMedicamento")),
                        cursor.getString(cursor.getColumnIndexOrThrow("nombre")),
                        cursor.getFloat(cursor.getColumnIndexOrThrow("dosis")),
                        cursor.getString(cursor.getColumnIndexOrThrow("formato")),
                        cursor.getFloat(cursor.getColumnIndexOrThrow("stockTotal")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("frecuenciaHoras")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("activo"))
                );
                lista.add(med);
            } while (cursor.moveToNext());
        }
        cursor.close();
        db.close();
        return lista;
    }

    public Medicamento obtenerMedicamentoPorId(int id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM Medicamento WHERE idMedicamento=? AND archivado=0", new String[]{String.valueOf(id)});
        Medicamento med = null;
        if (cursor.moveToFirst()) {
            med = new Medicamento(
                    cursor.getInt(cursor.getColumnIndexOrThrow("idMedicamento")),
                    cursor.getString(cursor.getColumnIndexOrThrow("nombre")),
                    cursor.getFloat(cursor.getColumnIndexOrThrow("dosis")),
                    cursor.getString(cursor.getColumnIndexOrThrow("formato")),
                    cursor.getFloat(cursor.getColumnIndexOrThrow("stockTotal")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("frecuenciaHoras")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("activo"))
            );
        }
        cursor.close();
        db.close();
        return med;
    }

    public boolean actualizarMedicamento(Medicamento m) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("nombre", m.getNombre());
        values.put("dosis", m.getDosis());
        values.put("formato", m.getFormato());
        values.put("stockTotal", m.getStockTotal());
        values.put("frecuenciaHoras", m.getFrecuenciaHoras());
        // El estado solo cambia al finalizar o restablecer la receta.
        try {
            return db.update("Medicamento", values, "idMedicamento=? AND archivado=0",
                    new String[]{String.valueOf(m.getIdMedicamento())}) == 1;
        } finally {
            db.close();
        }
    }

    public void cambiarEstadoPrescripcion(int id, int activo) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("activo", activo);
        db.update("Medicamento", values, "idMedicamento=? AND archivado=0", new String[]{String.valueOf(id)});
        db.close();
    }

    public boolean eliminarDeLista(int id) {
        ContentValues values = new ContentValues();
        values.put("archivado", 1);
        values.put("activo", 0);
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            return db.update("Medicamento", values,
                    "idMedicamento=? AND archivado=0 AND (activo=0 OR stockTotal<=0)",
                    new String[]{String.valueOf(id)}) == 1;
        }
    }

    public boolean confirmarToma(Medicamento seleccionado, String nota) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String[] args = {String.valueOf(seleccionado.getIdMedicamento())};
        db.beginTransaction();
        try {
            // El inventario puede haber cambiado mientras estaba abierto el diálogo.
            try (Cursor fila = db.rawQuery("SELECT stockTotal, dosis, nombre, formato, frecuenciaHoras " +
                    "FROM Medicamento WHERE idMedicamento=? AND activo=1", args)) {
                if (!fila.moveToFirst() || fila.getFloat(0) != seleccionado.getStockTotal()
                        || fila.getFloat(1) != seleccionado.getDosis()
                        || !seleccionado.getNombre().equals(fila.getString(2))
                        || !seleccionado.getFormato().equals(fila.getString(3))
                        || fila.getInt(4) != seleccionado.getFrecuenciaHoras()) return false;
            }

            ContentValues stock = new ContentValues();
            stock.put("stockTotal", Cantidades.descontar(seleccionado.getStockTotal(), seleccionado.getDosis()));
            if (db.update("Medicamento", stock, "idMedicamento=?", args) != 1) return false;

            ContentValues toma = new ContentValues();
            toma.put("idMedicamento", seleccionado.getIdMedicamento());
            toma.put("fechaHoraReal", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date()));
            toma.put("estado", "Confirmada");
            toma.put("notaClinica", nota);
            if (db.insertOrThrow("Toma", null, toma) == -1) return false;
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
            db.close();
        }
    }

    public int confirmadasHoy() {
        String hoy = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM Toma WHERE estado='Confirmada' AND fechaHoraReal LIKE ?",
                     new String[]{hoy + " %"})) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    public java.util.Map<Integer, Integer> tomasPorMedicamento() {
        java.util.Map<Integer, Integer> totales = new java.util.HashMap<>();
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor cursor = db.rawQuery("SELECT idMedicamento, COUNT(*) FROM Toma " +
                     "WHERE estado='Confirmada' GROUP BY idMedicamento", null)) {
            while (cursor.moveToNext()) totales.put(cursor.getInt(0), cursor.getInt(1));
        }
        return totales;
    }

    public java.util.List<com.diegomozo.vitalsync.Models.Nota> obtenerListaNotas() {
        java.util.List<com.diegomozo.vitalsync.Models.Nota> lista = new java.util.ArrayList<>();
        android.database.sqlite.SQLiteDatabase db = dbHelper.getReadableDatabase();
        android.database.Cursor cursor = db.rawQuery("SELECT m.idMedicamento, m.nombre, t.fechaHoraReal, t.notaClinica FROM Toma t JOIN Medicamento m ON t.idMedicamento = m.idMedicamento WHERE t.notaClinica != '' ORDER BY t.fechaHoraReal DESC", null);
        if (cursor.moveToFirst()) {
            do {
                lista.add(new com.diegomozo.vitalsync.Models.Nota(cursor.getInt(0), cursor.getString(1), cursor.getString(2), cursor.getString(3)));
            } while (cursor.moveToNext());
        }
        cursor.close();
        db.close();
        return lista;
    }

    public void borrarNota(int idMedicamento, String fechaHora) {
        android.database.sqlite.SQLiteDatabase db = dbHelper.getWritableDatabase();
        android.content.ContentValues values = new android.content.ContentValues();
        values.put("notaClinica", "");
        db.update("Toma", values, "idMedicamento = ? AND fechaHoraReal = ?", new String[]{String.valueOf(idMedicamento), fechaHora});
        db.close();
    }
}
