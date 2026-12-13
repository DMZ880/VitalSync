package com.diegomozo.vitalsync.Controllers;

import android.content.ContentValues;
import com.diegomozo.vitalsync.Models.Aviso;
import java.util.UUID;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import com.diegomozo.vitalsync.Models.BaseDatosLocal;
import com.diegomozo.vitalsync.Models.Pauta;
import com.diegomozo.vitalsync.Models.Medicamento;
import com.diegomozo.vitalsync.Models.Cantidades;

public class MedicamentoController {

    private final BaseDatosLocal dbHelper;

    public MedicamentoController(Context context) {
        this(new BaseDatosLocal(context));
    }

    public MedicamentoController(BaseDatosLocal helper) {
        dbHelper = helper;
    }

    private static void guardarHorario(ContentValues values, Medicamento m) {
        values.put("fijo", m.esFijo());
        values.put("zona", m.getZona());
        values.put("revision", m.getRevision());
        values.put("primera", m.getPrimera());
        values.put("proxima", m.getProxima());
        values.put("avisada", 0);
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

        if (medicamento.getProxima() == 0) {
            long inicio = Pauta.relativa(System.currentTimeMillis(), medicamento.getFrecuenciaHoras());
            medicamento.horario(inicio, inicio, 0);
        }
        guardarHorario(values, medicamento);
        long id = db.insert("Medicamento", null, values);
        db.close();
        return id;
    }

    public List<Medicamento> obtenerMedicamentos() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        List<Medicamento> lista = new ArrayList<>();
        Cursor cursor = db.rawQuery("SELECT * FROM Medicamento WHERE archivado=0", null);

        while (cursor.moveToNext()) lista.add(leer(cursor));
        cursor.close();
        db.close();
        return lista;
    }

    public Medicamento obtenerMedicamentoPorId(int id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM Medicamento WHERE idMedicamento=? AND archivado=0", new String[]{String.valueOf(id)});
        Medicamento med = cursor.moveToFirst() ? leer(cursor) : null;
        cursor.close();
        db.close();
        return med;
    }

    private static Medicamento leer(Cursor c) {
        return new Medicamento(c.getInt(c.getColumnIndexOrThrow("idMedicamento")),
                c.getString(c.getColumnIndexOrThrow("nombre")), c.getFloat(c.getColumnIndexOrThrow("dosis")),
                c.getString(c.getColumnIndexOrThrow("formato")), c.getFloat(c.getColumnIndexOrThrow("stockTotal")),
                c.getInt(c.getColumnIndexOrThrow("frecuenciaHoras")), c.getInt(c.getColumnIndexOrThrow("activo")))
                .horario(c.getLong(c.getColumnIndexOrThrow("primera")), c.getLong(c.getColumnIndexOrThrow("proxima")),
                        c.getLong(c.getColumnIndexOrThrow("avisada")))
                .aviso(c.getString(c.getColumnIndexOrThrow("tokenAviso")), c.getLong(c.getColumnIndexOrThrow("pospuesta")))
                .modo(c.getInt(c.getColumnIndexOrThrow("fijo")) == 1, c.getString(c.getColumnIndexOrThrow("zona")),
                        c.getInt(c.getColumnIndexOrThrow("revision")));
    }

    // Una sentencia preparada para toda la recuperación, también al cambiar de pauta.
    private static long conservarVencidas(SQLiteDatabase db, Medicamento m, long ahora) {
        long hora = m.getProxima();
        java.util.TimeZone zona = m.esFijo() ? java.util.TimeZone.getTimeZone(m.getZona()) : null;
        try (android.database.sqlite.SQLiteStatement insertar = db.compileStatement(
                "INSERT OR IGNORE INTO Toma(idMedicamento,revision,programada,estado) VALUES(?,?,?,'Pendiente')")) {
            insertar.bindLong(1, m.getIdMedicamento());
            insertar.bindLong(2, m.getRevision());
            while (true) {
                insertar.bindLong(3, hora);
                insertar.executeInsert();
                if (!m.esFijo()) return hora;
                long siguiente = Pauta.fija(m.getPrimera(), m.getFrecuenciaHoras(), hora, zona);
                if (siguiente > ahora) return hora;
                hora = siguiente;
            }
        }
    }

    // Consumir el aviso y avanzar el reloj fijo es una sola operación, incluso sin permiso.
    public boolean vencer(Medicamento m, long ahora) {
        long hora = m.getProxima();
        if (hora <= 0 || hora > ahora || hora == m.getAvisada()) return false;
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            db.beginTransaction();
            try {
                ContentValues values = new ContentValues();
                if (m.esFijo()) {
                    hora = conservarVencidas(db, m, ahora);
                    values.put("proxima", m.siguienteFija(hora));
                }
                values.put("avisada", hora);
                values.put("pospuesta", 0);
                values.put("tokenAviso", UUID.randomUUID().toString());
                if (db.update("Medicamento", values,
                        "idMedicamento=? AND revision=? AND proxima=? AND avisada<>proxima AND activo=1 AND stockTotal>=dosis",
                        new String[]{String.valueOf(m.getIdMedicamento()), String.valueOf(m.getRevision()),
                                String.valueOf(m.getProxima())}) != 1) return false;
                db.setTransactionSuccessful();
                return true;
            } finally {
                db.endTransaction();
            }
        }
    }

    public long filaAviso(Medicamento m) {
        if (!m.esFijo()) return 0;
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery("SELECT idToma FROM Toma WHERE idMedicamento=? AND revision=? " +
                     "AND programada=? AND estado='Pendiente'", new String[]{String.valueOf(m.getIdMedicamento()),
                     String.valueOf(m.getRevision()), String.valueOf(m.getAvisada())})) {
            return c.moveToFirst() ? c.getLong(0) : -1;
        }
    }

    public void invalidarAviso(int id) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            db.execSQL("UPDATE Medicamento SET pospuesta=0,tokenAviso=NULL WHERE idMedicamento=? " +
                    "AND (tokenAviso IS NOT NULL OR pospuesta<>0)", new Object[]{id});
        }
    }

    // Comparar y sustituir dentro de una única sentencia. La fila relativa aún no existe.
    public boolean cambiarEntrega(Aviso a, long anterior, long entrega, String token) {
        ContentValues cambios = new ContentValues();
        cambios.put("pospuesta", entrega);
        cambios.put("tokenAviso", token);
        long limite = Math.max(System.currentTimeMillis(), entrega);
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            return db.update("Medicamento", cambios, "idMedicamento=? AND revision=? AND avisada=? " +
                    "AND tokenAviso=? AND pospuesta=? AND activo=1 AND archivado=0 AND stockTotal>=dosis AND dosis>0 " +
                    "AND ((fijo=0 AND proxima=avisada AND ?='0') OR (fijo=1 AND proxima>? AND EXISTS " +
                    "(SELECT 1 FROM Toma t WHERE t.idToma=? AND t.idMedicamento=Medicamento.idMedicamento " +
                    "AND t.revision=Medicamento.revision AND t.programada=Medicamento.avisada AND t.estado='Pendiente')))",
                    new String[]{"" + a.id, "" + a.revision, "" + a.hora, a.token, "" + anterior,
                            "" + a.fila, "" + limite, "" + a.fila}) == 1;
        }
    }

    public static final class Pendiente {
        public final long id, hora;
        public final int medicamento, revision;
        Pendiente(Cursor c) {
            id = c.getLong(0);
            hora = c.getLong(1);
            medicamento = c.getInt(2);
            revision = c.getInt(3);
        }
    }

    public List<Pendiente> pendientes() {
        List<Pendiente> resultado = new ArrayList<>();
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery("SELECT idToma, programada, idMedicamento, revision FROM Toma WHERE estado='Pendiente'", null)) {
            while (c.moveToNext()) resultado.add(new Pendiente(c));
        }
        return resultado;
    }

    public boolean actualizarMedicamento(Medicamento m) {
        return actualizarMedicamento(m, obtenerMedicamentoPorId(m.getIdMedicamento()));
    }

    public boolean actualizarMedicamento(Medicamento m, Medicamento anterior) {
        if (anterior == null) return false;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("nombre", m.getNombre());
        values.put("dosis", m.getDosis());
        values.put("formato", m.getFormato());
        values.put("stockTotal", m.getStockTotal());
        values.put("frecuenciaHoras", m.getFrecuenciaHoras());
        db.beginTransaction();
        try {
            String[] args = {String.valueOf(m.getIdMedicamento())};
            Medicamento actual;
            try (Cursor c = db.rawQuery("SELECT * FROM Medicamento WHERE idMedicamento=? AND archivado=0", args)) {
                if (!c.moveToFirst()) return false;
                actual = leer(c);
            }
            if (actual.getStockTotal() != anterior.getStockTotal()
                    || actual.getRevision() != anterior.getRevision()) return false;
            long ahora = System.currentTimeMillis();
            if (m.getProxima() > 0) {
                if (actual.getActivo() == 1 && actual.getStockTotal() >= actual.getDosis()
                        && actual.getProxima() > 0 && actual.getProxima() <= ahora)
                    conservarVencidas(db, actual, ahora);
                guardarHorario(values, m);
                values.put("revision", actual.getRevision() + 1);
            } else if (actual.getStockTotal() < actual.getDosis() && m.getStockTotal() >= m.getDosis()) {
                reanudar(values, actual, ahora);
            }
            if (db.update("Medicamento", values, "idMedicamento=?", args) != 1) return false;
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
            db.close();
        }
    }

    private static void reanudar(ContentValues values, Medicamento m, long ahora) {
        if (m.getProxima() > ahora || m.getProxima() == m.getAvisada()) return;
        values.put("proxima", m.esFijo() ? m.siguienteFija(ahora) : Pauta.relativa(ahora, m.getFrecuenciaHoras()));
    }

    public void cambiarEstadoPrescripcion(int id, int activo) {
        Medicamento m = obtenerMedicamentoPorId(id);
        if (m == null) return;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        if (activo == 1) reanudar(values, m, System.currentTimeMillis());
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
        return confirmarToma(seleccionado, seleccionado.getProxima(), 0, nota);
    }

    public boolean confirmarToma(Medicamento seleccionado, long hora, long idPendiente, String nota) {
        return resolver(seleccionado, hora, idPendiente, false, nota, 0, null);
    }

    public boolean confirmarAviso(Medicamento seleccionado, Aviso aviso) {
        return resolver(seleccionado, aviso.hora, aviso.fila, false, null, 0, aviso);
    }

    public boolean omitirToma(Medicamento seleccionado, long hora, long idPendiente,
                              String motivo, long siguienteAviso) {
        return resolver(seleccionado, hora, idPendiente, true, motivo, siguienteAviso, null);
    }

    private boolean resolver(Medicamento seleccionado, long hora, long idPendiente,
                             boolean omitir, String texto, long siguienteAviso, Aviso aviso) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String[] args = {String.valueOf(seleccionado.getIdMedicamento())};
        db.beginTransaction();
        try {
            // El inventario y la generación se comprueban dentro de la misma transacción.
            try (Cursor fila = db.rawQuery("SELECT * FROM Medicamento WHERE idMedicamento=? " +
                    "AND activo=1 AND archivado=0 AND stockTotal>=dosis AND dosis>0", args)) {
                if (!fila.moveToFirst()) return false;
                Medicamento actual = leer(fila);
                if (aviso != null && !aviso.vigente(actual, System.currentTimeMillis())) return false;
                if (actual.getStockTotal() != seleccionado.getStockTotal()
                        || actual.getDosis() != seleccionado.getDosis()
                        || !seleccionado.getNombre().equals(actual.getNombre())
                        || !java.util.Objects.equals(seleccionado.getFormato(), actual.getFormato())
                        || actual.getRevision() != seleccionado.getRevision()
                        || actual.getFrecuenciaHoras() != seleccionado.getFrecuenciaHoras()) return false;
                // El receptor pudo vencer la cita mientras el diálogo estaba abierto.
                if (idPendiente == 0 && actual.getProxima() != hora) {
                    try (Cursor c = db.rawQuery("SELECT idToma FROM Toma WHERE idMedicamento=? AND revision=? " +
                            "AND programada=? AND estado='Pendiente'", new String[]{args[0],
                            String.valueOf(seleccionado.getRevision()), String.valueOf(hora)})) {
                        if (!c.moveToFirst()) return false;
                        idPendiente = c.getLong(0);
                    }
                }
            }

            long ahora = System.currentTimeMillis();
            boolean relativaVigente = idPendiente == 0 && !seleccionado.esFijo();
            if (omitir && (hora > ahora || (relativaVigente
                    ? siguienteAviso <= ahora : siguienteAviso != 0))) return false;

            ContentValues cambios = new ContentValues();
            if (idPendiente == 0) {
                long siguiente = seleccionado.esFijo() ? seleccionado.siguienteFija(hora)
                        : omitir ? siguienteAviso : Pauta.relativa(ahora, seleccionado.getFrecuenciaHoras());
                cambios.put("proxima", siguiente);
                if (relativaVigente) {
                    cambios.put("revision", seleccionado.getRevision() + 1);
                    cambios.put("avisada", 0);
                }
            }
            if (!omitir) cambios.put("stockTotal",
                    Cantidades.descontar(seleccionado.getStockTotal(), seleccionado.getDosis()));
            if (cambios.size() > 0 && db.update("Medicamento", cambios, "idMedicamento=?", args) != 1)
                return false;

            ContentValues toma = new ContentValues();
            toma.put("idMedicamento", seleccionado.getIdMedicamento());
            toma.put("programada", hora);
            if (omitir) {
                toma.put("estado", "Omitida");
                toma.put("omitidaEn", ahora);
                if (texto != null && !texto.trim().isEmpty()) toma.put("motivoOmision", texto.trim());
            } else {
                toma.put("fechaHoraReal", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(ahora)));
                toma.put("estado", "Confirmada");
                toma.put("notaClinica", texto);
            }
            if (idPendiente == 0) {
                toma.put("revision", seleccionado.getRevision());
                db.insertOrThrow("Toma", null, toma);
            } else if (db.update("Toma", toma,
                    "idToma=? AND idMedicamento=? AND programada=? AND estado='Pendiente'" +
                            (aviso == null ? "" : " AND revision=" + aviso.revision),
                    new String[]{String.valueOf(idPendiente), args[0], String.valueOf(hora)}) != 1) return false;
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

    public static final class Omision {
        public final String nombre, motivo;
        public final long programada, omitidaEn;

        Omision(Cursor c) {
            nombre = c.getString(0);
            programada = c.getLong(1);
            omitidaEn = c.getLong(2);
            motivo = c.getString(3);
        }
    }

    public List<Omision> omisiones() {
        List<Omision> lista = new ArrayList<>();
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor c = db.rawQuery("SELECT m.nombre, t.programada, t.omitidaEn, t.motivoOmision " +
                     "FROM Toma t JOIN Medicamento m ON t.idMedicamento=m.idMedicamento " +
                     "WHERE t.estado='Omitida' ORDER BY t.omitidaEn DESC, t.idToma DESC", null)) {
            while (c.moveToNext()) lista.add(new Omision(c));
        }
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
