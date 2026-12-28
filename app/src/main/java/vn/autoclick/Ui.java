package vn.autoclick;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;

/** Màu sắc và tiện ích giao diện dùng chung. */
class Ui {
    static int accent(Context c) { return prefs(c).getInt("accent", 0xFF4F6BFF); }

    /** Màu chữ/biểu tượng đọc được trên nền màu nhấn. */
    static int onAccent(Context c) {
        int a = accent(c);
        int light = (((a >> 16) & 255) * 299 + ((a >> 8) & 255) * 587 + (a & 255) * 114) / 1000;
        return light > 160 ? 0xFF1B1C22 : 0xFFFFFFFF;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("auto", Context.MODE_PRIVATE); }

    static boolean dark(Context c) {
        int mode = prefs(c).getInt("theme", 0); // 0 theo máy, 1 sáng, 2 tối
        if (mode != 0) return mode == 2;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
    }

    static int background(Context c) { return dark(c) ? 0xFF121318 : 0xFFF2F3F8; }
    static int card(Context c) { return dark(c) ? 0xFF1E2028 : 0xFFFFFFFF; }
    static int text(Context c) { return dark(c) ? 0xFFECEDF2 : 0xFF1B1C22; }
    static int muted(Context c) { return dark(c) ? 0xFF9A9DAB : 0xFF676A78; }

    static Context themed(Context c) {
        return new ContextThemeWrapper(c, dark(c)
            ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
    }

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }
}
