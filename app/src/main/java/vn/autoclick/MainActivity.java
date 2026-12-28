package vn.autoclick;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    private static final int EXPORT = 1, IMPORT = 2;
    private static final String[] ICONS = {"blue", "dark", "light", "purple", "green", "red"};
    private static final int[] ICON_RES = {R.mipmap.icon_blue, R.mipmap.icon_dark, R.mipmap.icon_light,
        R.mipmap.icon_purple, R.mipmap.icon_green, R.mipmap.icon_red};

    private int tab, scrollY;
    private LinearLayout page;

    @Override protected void onCreate(Bundle b) {
        setTheme(Ui.dark(this) ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        if (b != null) {
            tab = b.getInt("tab");
            scrollY = b.getInt("scroll");
        }
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("tab", tab);
        b.putInt("scroll", scrollY);
        b.putString("export", exportData);
    }

    @Override protected void onRestoreInstanceState(Bundle b) {
        super.onRestoreInstanceState(b);
        exportData = b.getString("export");
    }

    @Override protected void onResume() {
        super.onResume();
        build();
    }

    // ---------- khung ----------

    private void build() {
        getWindow().setStatusBarColor(Ui.background(this));
        getWindow().setNavigationBarColor(Ui.background(this));
        getWindow().getDecorView().setSystemUiVisibility(Ui.dark(this) ? 0
            : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.background(this));

        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(20), dp(16), dp(104)); // chừa chỗ cho thanh nổi
        if (tab == 0) home();
        else if (tab == 1) macros();
        else settings();

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        int y = scrollY;
        scroll.post(() -> scroll.scrollTo(0, y));
        scroll.setOnScrollChangeListener((v, sx, sy, ox, oy) -> scrollY = sy);

        LinearLayout nav = new LinearLayout(this);
        nav.setBackground(Ui.round(Ui.card(this), dp(30)));
        nav.setElevation(dp(10));
        nav.setPadding(dp(8), dp(6), dp(8), dp(6));
        navItem(nav, 0, R.drawable.ic_home, "Chính");
        navItem(nav, 1, R.drawable.ic_list, "Macro");
        navItem(nav, 2, R.drawable.ic_tune, "Cài đặt");
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        np.setMargins(dp(24), 0, dp(24), dp(14));
        root.addView(nav, np);
        setContentView(root);
    }

    private void navItem(LinearLayout nav, int index, int icon, String label) {
        boolean selected = index == tab;
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setColorFilter(selected ? Ui.onAccent(this) : Ui.muted(this));
        if (selected) image.setBackground(Ui.round(Ui.accent(this), dp(16)));
        image.setPadding(dp(18), dp(4), dp(18), dp(4));
        item.addView(image, new LinearLayout.LayoutParams(dp(60), dp(32)));
        TextView t = text(item, label, 12, selected ? Ui.text(this) : Ui.muted(this));
        t.setGravity(Gravity.CENTER);
        item.setOnClickListener(v -> { tab = index; scrollY = 0; build(); });
        nav.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
    }

    // ---------- tab Chính ----------

    private void home() {
        header("Auto Click VN", "Tự động chạm và vuốt, không cần root");
        boolean on = ClickService.instance != null;
        LinearLayout status = card("Trạng thái");
        text(status, on ? "● Đang hoạt động" : "● Chưa bật Trợ năng", 16, on ? 0xFF2EAF62 : 0xFFE5484D);
        button(status, on ? "Hiện thanh nổi" : "Bật trong Trợ năng", () -> {
            if (ClickService.instance != null) ClickService.instance.showBar();
            else startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });

        LinearLayout quick = card("Macro đang dùng");
        JSONObject current = Importer.parse(Ui.prefs(this).getString("current", null));
        text(quick, count(current) + " điểm", 24, Ui.text(this)).setTypeface(Typeface.DEFAULT_BOLD);
        choice(quick, "Tốc độ phát", "speed", 100, new String[] {"0.5×", "1×", "2×", "4×"}, new int[] {50, 100, 200, 400});

        LinearLayout help = card("Hướng dẫn");
        legend(help, R.drawable.ic_play, "Chạy / dừng");
        legend(help, R.drawable.ic_add, "Thêm điểm chạm");
        legend(help, R.drawable.ic_swipe, "Thêm vuốt");
        legend(help, R.drawable.ic_remove, "Xóa điểm cuối");
        legend(help, R.drawable.ic_record, "Ghi thao tác");
        legend(help, R.drawable.ic_eye, "Ẩn / hiện điểm");
        legend(help, R.drawable.ic_tune, "Cài đặt chạy, hồ sơ");
        legend(help, R.drawable.ic_more, "Thu gọn / mở rộng thanh");
        legend(help, R.drawable.ic_move, "Kéo để di chuyển thanh");
        legend(help, R.drawable.ic_close, "Ẩn thanh");
        text(help, "\nChạm vào một điểm để chỉnh riêng. Nút giảm âm lượng: dừng khẩn cấp.", 13, Ui.muted(this));
    }

    private void legend(LinearLayout parent, int icon, String label) {
        LinearLayout row = row(parent);
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setColorFilter(Ui.text(this));
        row.addView(image, new LinearLayout.LayoutParams(dp(20), dp(20)));
        text(row, label, 14, Ui.text(this)).setPadding(dp(12), 0, 0, 0);
    }

    // ---------- tab Macro ----------

    private void macros() {
        header("Macro", "Lưu, mở, xuất và nhập");
        LinearLayout tools = card("Công cụ");
        button(tools, "Lưu macro đang dùng", () -> {
            String current = Ui.prefs(this).getString("current", null);
            if (count(Importer.parse(current)) == 0) { toast("Chưa có điểm nào để lưu"); return; }
            ask("Tên macro", "", name -> { put(name, current); build(); });
        });
        outline(tools, "Nhập từ file", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            open(i, IMPORT);
        });
        outline(tools, "Sao lưu tất cả ra file", () -> {
            try {
                JSONObject all = new JSONObject();
                for (String key : names()) all.put(key.substring(2), new JSONObject(Ui.prefs(this).getString(key, "{}")));
                if (all.length() == 0) { toast("Chưa có macro đã lưu"); return; }
                export("autoclick-backup.json", new JSONObject().put("macros", all).toString(2));
            } catch (JSONException e) { toast("Có macro bị hỏng"); }
        });

        List<String> keys = names();
        if (keys.isEmpty()) text(card("Đã lưu"), "Chưa có macro nào.", 14, Ui.muted(this));
        for (String key : keys) {
            String name = key.substring(2);
            String data = Ui.prefs(this).getString(key, "");
            LinearLayout box = card(name);
            text(box, count(Importer.parse(data)) + " điểm", 13, Ui.muted(this));
            LinearLayout first = row(box);
            small(first, "Dùng", () -> { use(data); toast("Đã mở " + name); tab = 0; build(); });
            small(first, "Xuất file", () -> export(name.replaceAll("[\\\\/:*?\"<>|]", "_") + ".json", data));
            small(first, "Chia sẻ", () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, data), "Chia sẻ macro")));
            LinearLayout second = row(box);
            small(second, "Đổi tên", () -> ask("Tên mới", name, n -> {
                if (n.equals(name)) return;
                put(n, data);
                Ui.prefs(this).edit().remove(key).apply();
                build();
            }));
            small(second, "Xóa", () -> new AlertDialog.Builder(this).setMessage("Xóa macro \"" + name + "\"?")
                .setPositiveButton("Xóa", (d, w) -> { Ui.prefs(this).edit().remove(key).apply(); build(); })
                .setNegativeButton("Hủy", null).show());
        }
    }

    private List<String> names() {
        List<String> keys = new ArrayList<>();
        for (String k : new TreeSet<>(Ui.prefs(this).getAll().keySet())) if (k.startsWith("p:")) keys.add(k);
        return keys;
    }

    /** Lưu dưới tên chưa dùng để không ghi đè macro cũ. */
    private void put(String name, String data) {
        String key = "p:" + name;
        for (int i = 2; Ui.prefs(this).contains(key); i++) key = "p:" + name + " (" + i + ")";
        Ui.prefs(this).edit().putString(key, data).apply();
    }

    private void use(String data) {
        Ui.prefs(this).edit().putString("current", data).apply();
        if (ClickService.instance != null) ClickService.instance.reload();
    }

    private static int count(JSONObject o) {
        JSONArray a = o == null ? null : o.optJSONArray("steps");
        return a == null ? 0 : a.length();
    }

    private String exportData;

    private void export(String fileName, String data) {
        exportData = data;
        open(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json").putExtra(Intent.EXTRA_TITLE, fileName), EXPORT);
    }

    private void open(Intent intent, int request) {
        try { startActivityForResult(intent, request); }
        catch (ActivityNotFoundException e) { toast("Máy không có trình chọn file"); }
    }

    @Override protected void onActivityResult(int request, int result, Intent intent) {
        if (result != RESULT_OK || intent == null || intent.getData() == null) return;
        Uri uri = intent.getData();
        try {
            if (request == EXPORT && exportData != null) {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(exportData.getBytes(StandardCharsets.UTF_8));
                }
                toast("Đã xuất file");
            } else if (request == IMPORT) {
                importFile(uri);
                build();
            }
        } catch (IOException | SecurityException e) { toast("Lỗi đọc/ghi file"); }
    }

    private void importFile(Uri uri) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            byte[] chunk = new byte[8192];
            for (int n; (n = in.read(chunk)) > 0; ) {
                bytes.write(chunk, 0, n);
                if (bytes.size() > 2_000_000) { toast("File quá lớn"); return; }
            }
        }
        String text = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        try {
            JSONObject all = new JSONObject(text).getJSONObject("macros");
            int added = 0;
            for (Iterator<String> it = all.keys(); it.hasNext(); ) {
                String name = it.next();
                JSONObject m = Importer.parse(String.valueOf(all.opt(name)));
                if (m != null) { put(name, m.toString()); added++; }
            }
            toast("Đã khôi phục " + added + " macro");
            return;
        } catch (JSONException notABackup) { /* là file một macro */ }
        JSONObject macro = Importer.parse(text);
        if (macro == null) { toast("Không đọc được định dạng này"); return; }
        String name = "Macro đã nhập";
        try (Cursor c = getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null)
                name = c.getString(0).replaceAll("\\.[^.]*$", "");
        }
        put(name, macro.toString());
        toast("Đã nhập " + count(macro) + " điểm");
    }

    // ---------- tab Cài đặt ----------

    private void settings() {
        header("Cài đặt", "Giao diện, biểu tượng và thông tin");
        LinearLayout theme = card("Giao diện");
        choice(theme, "Chế độ", "theme", 0, new String[] {"Theo máy", "Sáng", "Tối"}, new int[] {0, 1, 2});
        label(theme, "Màu chủ đạo");
        LinearLayout swatches = row(theme);
        int[] colors = {0xFF4F6BFF, 0xFF8B5CF6, 0xFFEC4899, 0xFFE5484D, 0xFFF59E0B, 0xFF16A36A, 0xFF06B6D4};
        for (int color : colors) {
            TextView dot = new TextView(this);
            dot.setGravity(Gravity.CENTER);
            dot.setText(color == Ui.accent(this) ? "✓" : "");
            dot.setTextColor(Color.WHITE);
            dot.setBackground(Ui.round(color, dp(17)));
            dot.setOnClickListener(v -> setAccent(color));
            LinearLayout cell = new LinearLayout(this);
            cell.setGravity(Gravity.CENTER);
            cell.addView(dot, new LinearLayout.LayoutParams(dp(34), dp(34)));
            swatches.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        outline(theme, "Nhập mã màu riêng", () -> ask("Mã màu, ví dụ #FF8800",
            String.format("#%06X", Ui.accent(this) & 0xFFFFFF), value -> {
                if (value.matches("#?[0-9a-fA-F]{6}")) setAccent(0xFF000000 | Integer.parseInt(value.replace("#", ""), 16));
                else toast("Mã màu không hợp lệ");
            }));

        LinearLayout floating = card("Thanh nổi");
        choice(floating, "Cỡ điểm chạm", "markerSize", 40, new String[] {"Nhỏ", "Vừa", "Lớn"}, new int[] {30, 40, 56});
        choice(floating, "Độ đậm", "barAlpha", 100, new String[] {"50%", "75%", "100%"}, new int[] {50, 75, 100});
        choice(floating, "Hướng", "horizontal", 0, new String[] {"Dọc", "Ngang"}, new int[] {0, 1});
        choice(floating, "Rung khi chạy xong", "vibrate", 1, new String[] {"Tắt", "Bật"}, new int[] {0, 1});

        LinearLayout icons = card("Biểu tượng ứng dụng");
        String[] iconNames = {"Xanh", "Tối", "Sáng", "Tím", "Lục", "Đỏ"};
        LinearLayout line = null;
        for (int i = 0; i < ICONS.length; i++) {
            if (i % 3 == 0) line = row(icons);
            int index = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, dp(8), 0, dp(8));
            boolean selected = Ui.prefs(this).getString("icon", "blue").equals(ICONS[i]);
            if (selected) cell.setBackground(Ui.round(Ui.background(this), dp(14)));
            ImageView image = new ImageView(this);
            image.setImageResource(ICON_RES[i]);
            cell.addView(image, new LinearLayout.LayoutParams(dp(52), dp(52)));
            text(cell, (selected ? "✓ " : "") + iconNames[i], 12, Ui.text(this)).setGravity(Gravity.CENTER);
            cell.setOnClickListener(v -> setIcon(index));
            line.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        text(icons, "Màn hình chính có thể cần vài giây để đổi; lối tắt cũ có thể bị gỡ.", 12, Ui.muted(this));

        String version = "?";
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            version = info.versionName + " (bản dựng " + info.versionCode + ")";
        } catch (PackageManager.NameNotFoundException ignored) { }
        LinearLayout about = card("Thông tin ứng dụng");
        text(about, "Phiên bản: " + version + "\nGói: " + getPackageName()
            + "\nMáy: " + Build.MANUFACTURER + " " + Build.MODEL
            + "\nAndroid: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
            + "\nDữ liệu chỉ lưu trên máy, app không dùng Internet.", 14, Ui.muted(this));

        LinearLayout credit = card("Credit");
        person(credit, "avatar", "G", "Glight", "Ý tưởng, chủ dự án");
        person(credit, null, "C", "Claude", "AI của Anthropic, viết mã và thiết kế giao diện");

        LinearLayout social = card("Social");
        outline(social, "TikTok  @glight_777", () -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tiktok.com/@glight_777"))); }
            catch (ActivityNotFoundException e) { toast("Không mở được liên kết"); }
        });
    }

    /** Dùng res/drawable/<avatar> nếu có, không thì hiện chữ cái. */
    private void person(LinearLayout parent, String avatar, String letter, String name, String role) {
        LinearLayout line = row(parent);
        int res = avatar == null ? 0 : getResources().getIdentifier(avatar, "drawable", getPackageName());
        View face;
        if (res != 0) {
            ImageView image = new ImageView(this);
            image.setImageResource(res);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackground(Ui.round(Ui.card(this), dp(24)));
            image.setClipToOutline(true);
            face = image;
        } else {
            TextView t = new TextView(this);
            t.setText(letter);
            t.setTextSize(20);
            t.setGravity(Gravity.CENTER);
            t.setTextColor(Ui.onAccent(this));
            t.setBackground(Ui.round(Ui.accent(this), dp(24)));
            face = t;
        }
        line.addView(face, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(12), 0, 0, 0);
        text(info, name, 16, Ui.text(this)).setTypeface(Typeface.DEFAULT_BOLD);
        text(info, role, 13, Ui.muted(this));
        line.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void setAccent(int color) {
        Ui.prefs(this).edit().putInt("accent", color).apply();
        if (ClickService.instance != null) ClickService.instance.refresh();
        build();
    }

    private void setIcon(int chosen) {
        PackageManager pm = getPackageManager();
        // bật icon mới trước để app không lúc nào mất khỏi màn hình chính
        enable(pm, chosen, true);
        for (int i = 0; i < ICONS.length; i++) if (i != chosen) enable(pm, i, false);
        Ui.prefs(this).edit().putString("icon", ICONS[chosen]).apply();
        build();
    }

    private void enable(PackageManager pm, int i, boolean on) {
        pm.setComponentEnabledSetting(new ComponentName(getPackageName(), "vn.autoclick.Icon_" + ICONS[i]),
            on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP);
    }

    // ---------- thành phần chung ----------

    private int dp(int v) { return Ui.dp(this, v); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private interface Answer { void accept(String value); }

    private void ask(String title, String initial, Answer answer) {
        EditText input = new EditText(this);
        input.setSingleLine();
        input.setText(initial);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
            .setPositiveButton("OK", (d, w) -> {
                String value = input.getText().toString().trim();
                if (!value.isEmpty()) answer.accept(value);
            })
            .setNegativeButton("Hủy", null).show();
    }

    private void header(String title, String subtitle) {
        text(page, title, 28, Ui.text(this)).setTypeface(Typeface.DEFAULT_BOLD);
        text(page, subtitle, 14, Ui.muted(this));
    }

    private LinearLayout card(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(Ui.round(Ui.card(this), dp(20)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(12);
        page.addView(card, p);
        TextView t = text(card, title, 16, Ui.text(this));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(6));
        return card;
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        parent.addView(row, p);
        return row;
    }

    private TextView text(LinearLayout parent, String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        parent.addView(t);
        return t;
    }

    private void label(LinearLayout parent, String value) {
        text(parent, value, 13, Ui.muted(this)).setPadding(0, dp(8), 0, 0);
    }

    private TextView pill(String value, boolean filled, Runnable action) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(11), dp(8), dp(11));
        t.setTextColor(filled ? Ui.onAccent(this) : Ui.text(this));
        t.setBackground(Ui.round(filled ? Ui.accent(this) : Ui.background(this), dp(14)));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private void button(LinearLayout parent, String value, Runnable action) {
        row(parent).addView(pill(value, true, action), new LinearLayout.LayoutParams(-1, -2));
    }

    private void outline(LinearLayout parent, String value, Runnable action) {
        row(parent).addView(pill(value, false, action), new LinearLayout.LayoutParams(-1, -2));
    }

    private void small(LinearLayout row, String value, Runnable action) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.rightMargin = dp(6);
        row.addView(pill(value, false, action), p);
    }

    private void choice(LinearLayout parent, String name, String key, int fallback, String[] names, int[] values) {
        label(parent, name);
        LinearLayout row = row(parent);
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
    }
}
