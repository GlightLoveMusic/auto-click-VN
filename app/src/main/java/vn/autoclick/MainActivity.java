package vn.autoclick;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        setTheme(Ui.dark(this) ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
    }

    @Override protected void onResume() {
        super.onResume();
        build(); // cập nhật trạng thái sau khi bật Trợ năng
    }

    private void build() {
        getWindow().setStatusBarColor(Ui.background(this));
        getWindow().setNavigationBarColor(Ui.background(this));
        getWindow().getDecorView().setSystemUiVisibility(Ui.dark(this) ? 0
            : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(24), dp(16), dp(24));

        TextView title = text(root, "Auto Click VN", 28, Ui.text(this));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        text(root, "Tự động chạm và vuốt, không cần root", 14, Ui.muted(this));

        boolean on = ClickService.instance != null;
        LinearLayout status = card(root, "Trạng thái");
        text(status, on ? "● Đang hoạt động" : "● Chưa bật Trợ năng", 16, on ? 0xFF2EAF62 : 0xFFE5534B);
        button(status, on ? "Hiện thanh nổi" : "Bật trong Trợ năng", () -> {
            if (ClickService.instance != null) ClickService.instance.showBar();
            else startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });

        LinearLayout theme = card(root, "Cài đặt giao diện");
        choice(theme, "Chế độ", "theme", 0, new String[] {"Theo máy", "Sáng", "Tối"}, new int[] {0, 1, 2});
        choice(theme, "Cỡ điểm chạm", "markerSize", 40, new String[] {"Nhỏ", "Vừa", "Lớn"}, new int[] {30, 40, 56});
        choice(theme, "Độ đậm thanh nổi", "barAlpha", 100, new String[] {"50%", "75%", "100%"}, new int[] {50, 75, 100});
        choice(theme, "Hướng thanh nổi", "horizontal", 0, new String[] {"Dọc", "Ngang"}, new int[] {0, 1});
        choice(theme, "Rung khi chạy xong", "vibrate", 1, new String[] {"Tắt", "Bật"}, new int[] {0, 1});

        LinearLayout help = card(root, "Hướng dẫn");
        text(help, "▶ chạy / dừng\n＋ thêm điểm chạm\n↗ thêm vuốt\n－ xóa điểm cuối\n● ghi thao tác\n"
            + "👁 ẩn / hiện các điểm\n⚙ cài đặt chạy, hồ sơ\n✥ kéo thanh\n✕ ẩn thanh\n\n"
            + "Chạm vào một điểm để chỉnh, nhân đôi, đổi thứ tự hoặc chạy thử.\n"
            + "Nút giảm âm lượng: dừng khẩn cấp.", 14, Ui.text(this));

        String version = "?";
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            version = info.versionName + " (bản dựng " + info.versionCode + ")";
        } catch (PackageManager.NameNotFoundException ignored) { }
        LinearLayout about = card(root, "Thông tin ứng dụng");
        text(about, "Tên: Auto Click VN\nPhiên bản: " + version + "\nGói: " + getPackageName()
            + "\nMáy: " + Build.MANUFACTURER + " " + Build.MODEL
            + "\nAndroid: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
            + "\nDữ liệu chỉ lưu trên máy, app không dùng Internet.", 14, Ui.muted(this));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.background(this));
        scroll.addView(root);
        int y = getWindow().getDecorView().getTag() instanceof Integer
            ? (Integer) getWindow().getDecorView().getTag() : 0;
        setContentView(scroll);
        scroll.post(() -> scroll.scrollTo(0, y));
        scroll.setOnScrollChangeListener((v, sx, sy, ox, oy) -> getWindow().getDecorView().setTag(sy));
    }

    private int dp(int v) { return Ui.dp(this, v); }

    private LinearLayout card(LinearLayout root, String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(Ui.round(Ui.card(this), dp(16)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(14);
        root.addView(card, p);
        TextView t = text(card, title, 17, Ui.text(this));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(6));
        return card;
    }

    private TextView text(LinearLayout parent, String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        parent.addView(t);
        return t;
    }

    private TextView pill(String value, boolean selected, Runnable action) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(10), dp(8), dp(10));
        t.setTextColor(selected ? Color.WHITE : Ui.text(this));
        t.setBackground(Ui.round(selected ? Ui.ACCENT : Ui.background(this), dp(10)));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private void button(LinearLayout parent, String value, Runnable action) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        parent.addView(pill(value, true, action), p);
    }

    private void choice(LinearLayout parent, String label, String key, int fallback, String[] names, int[] values) {
        text(parent, label, 13, Ui.muted(this)).setPadding(0, dp(8), 0, dp(4));
        LinearLayout row = new LinearLayout(this);
        int current = Ui.prefs(this).getInt(key, fallback);
        for (int i = 0; i < names.length; i++) {
            int value = values[i];
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.rightMargin = dp(6);
            row.addView(pill(names[i], value == current, () -> {
                Ui.prefs(this).edit().putInt(key, value).apply();
                if (ClickService.instance != null) ClickService.instance.refresh();
                if (key.equals("theme")) recreate();
                else build();
            }), p);
        }
        parent.addView(row);
    }
}
