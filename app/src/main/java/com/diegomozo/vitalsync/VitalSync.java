package com.diegomozo.vitalsync;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;

public class VitalSync extends Application {
    @Override public void onCreate() {
        super.onCreate();
        aplicarTema(getSharedPreferences("VitalSyncPrefs", MODE_PRIVATE).getBoolean("oscuro", false));
    }

    static void aplicarTema(boolean oscuro) {
        AppCompatDelegate.setDefaultNightMode(oscuro
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }
}
