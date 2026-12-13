package com.diegomozo.vitalsync.Models;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class BaseDatosLocal extends SQLiteOpenHelper {

    private static final String NOMBRE_BD = "vitalsync.db";
    private static final int VERSION_BD = 7;
    private final Context contexto;

    public BaseDatosLocal(Context context) {
        this(context, NOMBRE_BD);
    }

    public BaseDatosLocal(Context context, String nombre) {
        super(context, nombre, null, VERSION_BD);
        contexto = context.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE Medicamento (idMedicamento INTEGER PRIMARY KEY AUTOINCREMENT, nombre TEXT NOT NULL, dosis REAL, formato TEXT, stockTotal REAL, frecuenciaHoras INTEGER NOT NULL, activo INTEGER DEFAULT 1, archivado INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE Toma (idToma INTEGER PRIMARY KEY AUTOINCREMENT, idMedicamento INTEGER, fechaHoraReal DATETIME, estado TEXT, notaClinica TEXT, FOREIGN KEY(idMedicamento) REFERENCES Medicamento(idMedicamento))");
        db.execSQL("CREATE TABLE Alarma (idAlarma INTEGER PRIMARY KEY AUTOINCREMENT, idMedicamento INTEGER, horaProgramada DATETIME, activa INTEGER, FOREIGN KEY(idMedicamento) REFERENCES Medicamento(idMedicamento))");
        horario(db);
        modos(db);
        omisiones(db);
        avisos(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE Medicamento ADD COLUMN activo INTEGER DEFAULT 1");
            } catch (Exception e) {}
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE Medicamento ADD COLUMN archivado INTEGER NOT NULL DEFAULT 0");
        }

        if (oldVersion < 4 && newVersion >= 4) {
            horario(db);
            // SQLiteOpenHelper envuelve toda la migración en una transacción.
            android.content.SharedPreferences prefs = contexto.getSharedPreferences("VitalSyncPrefs", Context.MODE_PRIVATE);
            try (android.database.Cursor filas = db.rawQuery("SELECT idMedicamento, frecuenciaHoras FROM Medicamento", null)) {
                long ahora = System.currentTimeMillis();
                while (filas.moveToNext()) {
                    int id = filas.getInt(0);
                    long hora = prefs.getLong("prox_toma_" + id, 0);
                    if (hora <= 0) hora = Pauta.relativa(ahora, filas.getInt(1));
                    db.execSQL("UPDATE Medicamento SET proxima=?, avisada=? WHERE idMedicamento=?",
                            new Object[]{hora, hora <= ahora ? hora : 0, id});
                }
            }
        }
        if (oldVersion < 5 && newVersion >= 5) modos(db);
        if (oldVersion < 6 && newVersion >= 6) omisiones(db);
        if (oldVersion < 7 && newVersion >= 7) avisos(db);
    }

    private void avisos(SQLiteDatabase db) {
        // La cita del aviso es (idMedicamento, revision, avisada).
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN pospuesta INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN tokenAviso TEXT");
        db.execSQL("CREATE TRIGGER invalidar_aviso AFTER UPDATE ON Medicamento WHEN " +
                "NEW.activo<>1 OR NEW.archivado<>0 OR NEW.stockTotal<NEW.dosis OR " +
                "NEW.revision<>OLD.revision OR NEW.nombre IS NOT OLD.nombre OR " +
                "NEW.formato IS NOT OLD.formato OR NEW.dosis IS NOT OLD.dosis OR " +
                "NEW.frecuenciaHoras<>OLD.frecuenciaHoras BEGIN " +
                "UPDATE Medicamento SET pospuesta=0, tokenAviso=NULL WHERE idMedicamento=NEW.idMedicamento " +
                "AND (pospuesta<>0 OR tokenAviso IS NOT NULL); END");
        db.execSQL("CREATE TRIGGER resolver_aviso AFTER UPDATE OF estado ON Toma WHEN NEW.estado<>'Pendiente' BEGIN " +
                "UPDATE Medicamento SET pospuesta=0, tokenAviso=NULL WHERE idMedicamento=NEW.idMedicamento " +
                "AND revision=NEW.revision AND avisada=NEW.programada; END");
    }

    private void omisiones(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE Toma ADD COLUMN omitidaEn INTEGER");
        db.execSQL("ALTER TABLE Toma ADD COLUMN motivoOmision TEXT");
    }

    private void modos(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN fijo INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN zona TEXT");
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN revision INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE Toma ADD COLUMN revision INTEGER NOT NULL DEFAULT 0");
        db.execSQL("DROP INDEX toma_unica");
        db.execSQL("CREATE UNIQUE INDEX toma_pauta ON Toma(idMedicamento, revision, programada)");
    }

    private void horario(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN primera INTEGER");
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN proxima INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE Medicamento ADD COLUMN avisada INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE Toma ADD COLUMN programada INTEGER");
        db.execSQL("CREATE UNIQUE INDEX toma_unica ON Toma(idMedicamento, programada)");
    }
}
