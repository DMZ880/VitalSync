package com.diegomozo.vitalsync;

import android.content.Intent;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public abstract class Pantalla extends AppCompatActivity {
    @Override public void setContentView(int layout) {
        super.setContentView(layout);
        ViewGroup content = findViewById(android.R.id.content);
        ViewGroup root = (ViewGroup) content.getChildAt(0);
        View header = root.getChildAt(0);
        View bottom = root.getChildAt(root.getChildCount() - 1);
        int top = header.getPaddingTop();
        int base = bottom.getPaddingBottom();
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        boolean claro = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_NO;
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(claro);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            root.setPadding(bars.left, 0, bars.right, 0);
            header.setPadding(header.getPaddingLeft(), top + bars.top, header.getPaddingRight(), header.getPaddingBottom());
            bottom.setPadding(bottom.getPaddingLeft(), bottom.getPaddingTop(), bottom.getPaddingRight(), base + bars.bottom);
            return insets;
        });
        View body = root.getChildAt(1);
        body.setAlpha(0.65f);
        body.animate().alpha(1f).setDuration(180).start();
        if (findViewById(R.id.nav_add) == null) return;
        findViewById(R.id.nav_add).setOnClickListener(v -> agregar());
        findViewById(R.id.nav_home).setOnClickListener(v -> abrirInicio(false));
        findViewById(R.id.nav_box).setOnClickListener(v -> abrirInicio(true));
        findViewById(R.id.nav_notes).setOnClickListener(v -> abrir(NotasActivity.class));
        findViewById(R.id.nav_settings).setOnClickListener(v -> abrir(AjustesActivity.class));
        if (this instanceof NotasActivity) seleccionar(R.id.nav_notes);
        if (this instanceof AjustesActivity) seleccionar(R.id.nav_settings);
    }

    void agregar() {
        startActivity(new Intent(this, SegundoActivity.class));
    }

    void abrirInicio(boolean inventario) {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("inventario", inventario));
    }

    private void abrir(Class<?> destino) {
        if (destino == getClass()) return;
        startActivity(new Intent(this, destino));
        if (!(this instanceof MainActivity)) finish();
    }

    void seleccionar(int actual) {
        for (int id : new int[]{R.id.nav_home, R.id.nav_box, R.id.nav_notes, R.id.nav_settings}) {
            ViewGroup tab = findViewById(id);
            boolean activo = id == actual;
            tab.setSelected(activo);
            int color = getColor(activo ? R.color.accent : R.color.muted);
            ((ImageView) tab.getChildAt(0)).setColorFilter(color);
            TextView label = (TextView) tab.getChildAt(1);
            label.setTextColor(color);
            label.setTypeface(null, activo ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }
}
