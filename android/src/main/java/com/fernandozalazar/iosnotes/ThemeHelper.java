package com.fernandozalazar.iosnotes;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

/** Tema claro/oscuro estilo iOS Notes: acento amarillo #FFCC00. */
public final class ThemeHelper {
    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    private static final String PREFS = "settings";
    private static final String KEY_THEME = "theme_mode";

    public final boolean dark;
    public final int bg;
    public final int surface;      // segmentado / paneles
    public final int searchBg;
    public final int text;
    public final int secondary;
    public final int separator;
    public final int accent;       // #FFCC00 sólido
    public final int accentText;   // legible sobre el fondo
    public final int danger;

    private ThemeHelper(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF1C1C1E;
            surface = 0xFF2C2C2E;
            searchBg = 0xFF2C2C2E;
            text = 0xFFFFFFFF;
            secondary = 0xFF98989F;
            separator = 0xFF38383A;
            accent = 0xFFFFCC00;
            accentText = 0xFFFFCC00;
            danger = 0xFFFF453A;
        } else {
            bg = 0xFFFFFFFF;
            surface = 0xFFF2F2F7;
            searchBg = 0xFFE9E9EE;
            text = 0xFF000000;
            secondary = 0xFF8E8E93;
            separator = 0xFFE5E5EA;
            accent = 0xFFFFCC00;
            accentText = 0xFF8A6D00;
            danger = 0xFFD70015;
        }
    }

    public static ThemeHelper get(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int mode = prefs.getInt(KEY_THEME, MODE_SYSTEM);
        boolean dark;
        if (mode == MODE_DARK) {
            dark = true;
        } else if (mode == MODE_LIGHT) {
            dark = false;
        } else {
            dark = isSystemDark(ctx);
        }
        return new ThemeHelper(dark);
    }

    public static void saveMode(Context ctx, int mode) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_THEME, mode).apply();
    }

    public static boolean isSystemDark(Context ctx) {
        int mask = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    public static void applySystemBars(Activity activity, ThemeHelper theme) {
        try {
            Window window = activity.getWindow();
            window.setStatusBarColor(theme.bg);
            window.setNavigationBarColor(theme.bg);
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController controller = window.getInsetsController();
                if (controller != null) {
                    int appearance = theme.dark ? 0 : WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
                    controller.setSystemBarsAppearance(appearance,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                    int navAppearance = theme.dark ? 0 : WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    controller.setSystemBarsAppearance(navAppearance,
                            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            }
        } catch (Exception ignored) {
        }
    }

    /** Padding con las barras del sistema (edge-to-edge en Android 15/16). */
    public static void applySystemBarPadding(final View root) {
        if (Build.VERSION.SDK_INT < 30) return;
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                // Incluir el teclado (IME): en Android 15/16 edge-to-edge,
                // adjustResize no basta; sin esto la barra inferior y el
                // estado vacío quedan detrás del teclado.
                int mask = WindowInsets.Type.systemBars() | WindowInsets.Type.ime();
                android.graphics.Insets bars = insets.getInsets(mask);
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            }
        });
        root.requestApplyInsets();
    }

    public static GradientDrawable roundedBg(int color, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static int dp(Context ctx, int value) {
        return (int) (value * ctx.getResources().getDisplayMetrics().density);
    }

    public static int argbWithAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
