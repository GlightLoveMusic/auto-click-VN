package vn.autoclick;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import org.json.*;
import java.util.*;

public class ClickService extends AccessibilityService {
    static ClickService instance;

    private WindowManager wm;
    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final List<Step> steps = new ArrayList<>();
    private final List<View> markers = new ArrayList<>();
    private LinearLayout bar;
    private View panel, recorder;
    private RibbonView ribbon;
    private ImageView playButton;

    // cài đặt chung
    private int loops = 0, jitter = 0, randomDelay = 0, countdown = 0, minutes = 0;

    private boolean running, hidden;
    private int index, done, loopCount, run;

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { stop(); }
    };

    @Override protected void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("auto", MODE_PRIVATE);
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        load(prefs.getString("current", null));
        showBar();
    }

    @Override public void onDestroy() {
        if (instance == this) {
            stop();
            hideAll();
            unregisterReceiver(screenOff);
            instance = null;
        }
        super.onDestroy();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { stop(); }

    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (running && e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN) {
            stop();
            return true;
        }
        return false;
    }

    // ---------- cửa sổ nổi ----------

    private WindowManager.LayoutParams params(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 28)
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return p;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private ImageView barButton(int icon, String description, Runnable action) {
        ImageView v = new ImageView(this);
        v.setImageResource(icon);
        v.setColorFilter(Ui.text(this));
        v.setContentDescription(description);
        v.setPadding(dp(8), dp(8), dp(8), dp(8));
        v.setOnClickListener(x -> action.run());
        boolean horizontal = prefs.getInt("horizontal", 0) == 1;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(horizontal ? 36 : 40), dp(40));
        p.setMargins(dp(1), dp(1), dp(1), dp(1));
        bar.addView(v, p);
        return v;
    }

    void showBar() {
        if (bar != null) return;
        bar = new LinearLayout(this);
        boolean horizontal = prefs.getInt("horizontal", 0) == 1;
        boolean collapsed = prefs.getBoolean("collapsed", false);
        bar.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        bar.setBackground(round(Ui.card(this), dp(24)));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        bar.setElevation(dp(6));
        bar.setAlpha(prefs.getInt("barAlpha", 100) / 100f);
        playButton = barButton(running ? R.drawable.ic_stop : R.drawable.ic_play, "Chạy hoặc dừng",
            () -> { if (running) stop(); else start(); });
        playButton.setBackground(round(Ui.accent(this), dp(20)));
        playButton.setColorFilter(Ui.onAccent(this));
        if (!collapsed) {
            barButton(R.drawable.ic_add, "Thêm điểm", () -> add(false));
            barButton(R.drawable.ic_swipe, "Thêm vuốt", () -> add(true));
            barButton(R.drawable.ic_remove, "Xóa điểm cuối", this::removeLast);
            barButton(R.drawable.ic_record, "Ghi thao tác", this::record).setColorFilter(0xFFE5484D);
            barButton(R.drawable.ic_eye, "Ẩn hiện điểm", this::toggleMarkers);
            barButton(R.drawable.ic_tune, "Cài đặt chạy", this::settings);
        }
        barButton(R.drawable.ic_more, "Thu gọn hoặc mở rộng", () -> {
            prefs.edit().putBoolean("collapsed", !collapsed).apply();
            refresh();
        });
        ImageView move = barButton(R.drawable.ic_move, "Di chuyển", () -> { });
        if (!collapsed) barButton(R.drawable.ic_close, "Ẩn thanh", () -> { stop(); save(); hideAll(); });
        WindowManager.LayoutParams p = params(-2, -2);
        p.x = dp(4);
        p.y = dp(120);
        drag(move, bar, p, null, null);
        wm.addView(bar, p);
        drawMarkers();
    }

    /** Nạp lại macro đang chọn sau khi app thay đổi nó. */
    void reload() {
        stop();
        closePanel();
        load(prefs.getString("current", null));
        drawMarkers();
    }

    private void hideAll() {
        closePanel();
        if (recorder != null) { wm.removeView(recorder); recorder = null; }
        clearMarkers();
        if (bar != null) { wm.removeView(bar); bar = null; }
    }

    /** Kéo handle để di chuyển window; chạm nhẹ thì gọi tap. */
    private void drag(View handle, View window, WindowManager.LayoutParams p, Runnable tap, Runnable moved) {
        final float[] down = new float[4];
        final boolean[] dragging = new boolean[1];
        handle.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = e.getRawX(); down[1] = e.getRawY(); down[2] = p.x; down[3] = p.y;
                dragging[0] = false;
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
                if (Math.hypot(dx, dy) > dp(6)) dragging[0] = true;
                if (dragging[0]) {
                    p.x = (int) (down[2] + dx);
                    p.y = (int) (down[3] + dy);
                    wm.updateViewLayout(window, p);
                    if (v.getTag() instanceof Runnable) ((Runnable) v.getTag()).run();
                }
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                if (dragging[0] && moved != null) moved.run();
                else if (!dragging[0] && tap != null) tap.run();
            }
            return true;
        });
    }

    // ---------- điểm chạm ----------

    private void clearMarkers() {
        for (View v : markers) wm.removeView(v);
        markers.clear();
        if (ribbon != null) { wm.removeView(ribbon); ribbon = null; }
    }

    private void drawMarkers() {
        clearMarkers();
        if (bar == null) return;
        // thêm trước để nằm dưới các điểm đánh dấu
        ribbon = new RibbonView(this, steps);
        Point screen = new Point();
        wm.getDefaultDisplay().getRealSize(screen);
        WindowManager.LayoutParams rp = params(screen.x, screen.y);
        rp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        wm.addView(ribbon, rp);
        // thanh nổi luôn nằm trên dải vuốt
        WindowManager.LayoutParams bp = (WindowManager.LayoutParams) bar.getLayoutParams();
        if (bar.isAttachedToWindow()) { wm.removeView(bar); wm.addView(bar, bp); }
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            marker(s, String.valueOf(i + 1), false);
            if (s.swipe) marker(s, (i + 1) + " ⚑", true);
        }
        setTouchable(!running);
    }

    private void marker(Step s, String label, boolean end) {
        int size = dp(prefs.getInt("markerSize", 40));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = round(end ? 0xEEFFFFFF : (Ui.accent(this) & 0x00FFFFFF) | (s.swipe ? 0xFF000000 : 0xAA000000), size / 2);
        bg.setStroke(dp(end ? 3 : 2), end ? Ui.accent(this) : Color.WHITE);
        if (end) t.setTextColor(0xFF1B1C22);
        t.setBackground(bg);
        WindowManager.LayoutParams p = params(size, size);
        p.x = (end ? s.x2 : s.x) - size / 2;
        p.y = (end ? s.y2 : s.y) - size / 2;
        drag(t, t, p, () -> editStep(s), () -> {
            if (end) { s.x2 = p.x + size / 2; s.y2 = p.y + size / 2; }
            else { s.x = p.x + size / 2; s.y = p.y + size / 2; }
            save();
        });
        t.setTag((Runnable) () -> {
            if (end) { s.x2 = p.x + size / 2; s.y2 = p.y + size / 2; }
            else { s.x = p.x + size / 2; s.y = p.y + size / 2; }
            if (ribbon != null) ribbon.invalidate();
        });
        wm.addView(t, p);
        markers.add(t);
    }

    /** Khi đang chạy, điểm đánh dấu phải cho cú chạm đi xuyên qua. */
    private void setTouchable(boolean touchable) {
        if (ribbon != null) {
            ribbon.setAlpha(touchable ? 1f : 0.35f);
            ribbon.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
            ribbon.invalidate();
        }
        for (View v : markers) {
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) v.getLayoutParams();
            if (touchable) p.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            else p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            v.setAlpha(touchable ? 1f : 0.35f);
            v.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
            wm.updateViewLayout(v, p);
        }
    }

    private void add(boolean swipe) {
        if (running) return;
        hidden = false;
        Point size = new Point();
        wm.getDefaultDisplay().getRealSize(size);
        Step s = new Step();
        s.swipe = swipe;
        s.x = size.x / 2 + dp(12) * (steps.size() % 5);
        s.y = size.y / 2 + dp(12) * (steps.size() % 5);
        if (swipe) { s.x2 = s.x; s.y2 = s.y - dp(160); s.hold = 300; }
        steps.add(s);
        drawMarkers();
        save();
    }

    private void removeLast() {
        if (running || steps.isEmpty()) return;
        steps.remove(steps.size() - 1);
        drawMarkers();
        save();
    }

    // ---------- chạy ----------

    private void start() {
        if (steps.isEmpty()) { toast("Chưa có điểm nào"); return; }
        closePanel();
        running = true;
        index = done = loopCount = 0;
        int id = ++run;
        playButton.setImageResource(R.drawable.ic_stop);
        setTouchable(false);
        if (countdown > 0) toast("Bắt đầu sau " + countdown + " giây");
        if (minutes > 0)
            handler.postDelayed(() -> { if (id == run) finish(); }, countdown * 1000L + minutes * 60000L);
        handler.postDelayed(() -> next(id), countdown * 1000L + 100);
    }

    private void stop() {
        if (!running) return;
        running = false;
        run++;
        if (playButton != null) playButton.setImageResource(R.drawable.ic_play);
        setTouchable(true);
    }

    private Path path(Step s) {
        int jx = jitter > 0 ? random.nextInt(2 * jitter + 1) - jitter : 0;
        int jy = jitter > 0 ? random.nextInt(2 * jitter + 1) - jitter : 0;
        Path p = new Path();
        p.moveTo(Math.max(0, s.x + jx), Math.max(0, s.y + jy));
        if (s.swipe) p.lineTo(Math.max(0, s.x2 + jx), Math.max(0, s.y2 + jy));
        return p;
    }

    private void next(int id) {
        if (id != run) return;
        // gom các bước "cùng lúc" thành một cử chỉ nhiều ngón
        int end = index + 1;
        while (end < steps.size() && steps.get(end).together
                && end - index < GestureDescription.getMaxStrokeCount()) end++;
        GestureDescription.Builder g = new GestureDescription.Builder();
        for (int i = index; i < end; i++)
            g.addStroke(new GestureDescription.StrokeDescription(path(steps.get(i)), 0, steps.get(i).hold));
        final int groupEnd = end;
        boolean ok = dispatchGesture(g.build(), new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) { advance(id, groupEnd); }
            @Override public void onCancelled(GestureDescription d) { advance(id, groupEnd); }
        }, handler);
        if (!ok) { stop(); toast("Máy không thực hiện được thao tác"); }
    }

    private void advance(int id, int groupEnd) {
        if (id != run) return;
        Step s = steps.get(index);
        long wait = s.delay * 100 / prefs.getInt("speed", 100) + (randomDelay > 0 ? random.nextInt(randomDelay + 1) : 0);
        if (++done >= s.repeat) {
            done = 0;
            index = groupEnd;
            if (index >= steps.size()) {
                index = 0;
                if (loops > 0 && ++loopCount >= loops) { finish(); return; }
            }
        }
        handler.postDelayed(() -> next(id), Math.max(1, wait));
    }

    // ---------- ghi thao tác ----------

    private void record() {
        if (running || recorder != null) return;
        closePanel();
        clearMarkers();
        steps.clear();
        TextView t = new TextView(this);
        t.setText("\nĐANG GHI\nChạm / vuốt trên màn hình.\nChạm góc trên bên trái để kết thúc.");
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setBackgroundColor(0x55FF0000);
        final float[] down = new float[2];
        final long[] time = new long[2]; // lúc đặt ngón, lúc nhấc ngón trước
        t.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = e.getRawX(); down[1] = e.getRawY(); time[0] = e.getEventTime();
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                if (down[0] < dp(80) && down[1] < dp(80)) { finishRecord(); return true; }
                if (!steps.isEmpty()) steps.get(steps.size() - 1).delay = time[0] - time[1];
                time[1] = e.getEventTime();
                Step s = new Step();
                s.x = (int) down[0]; s.y = (int) down[1];
                s.x2 = (int) e.getRawX(); s.y2 = (int) e.getRawY();
                s.swipe = Math.hypot(s.x2 - s.x, s.y2 - s.y) > dp(20);
                s.hold = Math.max(1, Math.min(59000, e.getEventTime() - time[0]));
                steps.add(s);
                toast("Đã ghi " + steps.size());
            }
            return true;
        });
        recorder = t;
        wm.addView(t, params(-1, -1));
    }

    private void finishRecord() {
        wm.removeView(recorder);
        recorder = null;
        drawMarkers();
        save();
    }

    // ---------- bảng cài đặt ----------

    private LinearLayout openPanel(String title) {
        closePanel();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(18);
        t.setTextColor(Ui.text(this));
        box.addView(t);
        ScrollView scroll = new ScrollView(ui());
        scroll.setBackground(round(Ui.card(this), dp(16)));
        scroll.addView(box);
        WindowManager.LayoutParams p = params(dp(300), dp(420));
        p.flags = 0; // cho phép gõ bàn phím
        p.gravity = Gravity.CENTER;
        panel = scroll;
        wm.addView(panel, p);
        return box;
    }

    private void closePanel() {
        if (panel != null) { wm.removeView(panel); panel = null; }
    }

    private Context ui() { return Ui.themed(this); }

    private EditText field(LinearLayout box, String label, long value) {
        TextView t = new TextView(ui());
        t.setText(label);
        box.addView(t);
        EditText e = new EditText(ui());
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(value));
        box.addView(e);
        return e;
    }

    private void button(LinearLayout box, String text, Runnable action) {
        Button b = new Button(ui());
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
    }

    private static int number(EditText e, int min, int max) {
        try { return (int) Math.max(min, Math.min(max, Long.parseLong(e.getText().toString()))); }
        catch (NumberFormatException x) { return min; }
    }

    private void editStep(Step s) {
        int i = steps.indexOf(s);
        LinearLayout box = openPanel((s.swipe ? "Vuốt " : "Điểm ") + (i + 1));
        EditText delay = field(box, "Chờ sau thao tác (ms)", s.delay);
        EditText hold = field(box, s.swipe ? "Thời gian vuốt (ms)" : "Thời gian giữ (ms)", s.hold);
        EditText repeat = field(box, "Lặp lại (lần)", s.repeat);
        CheckBox together = new CheckBox(ui());
        together.setText("Bấm cùng lúc với điểm trước");
        together.setChecked(s.together);
        if (i > 0) box.addView(together);
        button(box, "Lưu", () -> {
            s.delay = number(delay, 0, 3600000);
            s.hold = number(hold, 1, 59000);
            s.repeat = number(repeat, 1, 1000000);
            s.together = together.isChecked();
            save();
            closePanel();
        });
        button(box, "Chạy thử điểm này", () -> {
            closePanel();
            setTouchable(false);
            GestureDescription.Builder g = new GestureDescription.Builder();
            g.addStroke(new GestureDescription.StrokeDescription(path(s), 0, number(hold, 1, 59000)));
            handler.postDelayed(() -> {
                dispatchGesture(g.build(), null, null);
                handler.postDelayed(() -> { if (!running) setTouchable(true); }, number(hold, 1, 59000) + 200L);
            }, 200);
        });
        button(box, "Nhân đôi", () -> {
            try {
                Step copy = Step.fromJson(s.toJson());
                copy.x += dp(24); copy.y += dp(24); copy.x2 += dp(24); copy.y2 += dp(24);
                steps.add(steps.indexOf(s) + 1, copy);
            } catch (JSONException e) { throw new IllegalStateException(e); }
            closePanel(); drawMarkers(); save();
        });
        if (i > 0) button(box, "Đưa lên trước", () -> move(i, i - 1));
        if (i < steps.size() - 1) button(box, "Đưa ra sau", () -> move(i, i + 1));
        button(box, "Xóa điểm này", () -> { steps.remove(s); closePanel(); drawMarkers(); save(); });
        button(box, "Đóng", this::closePanel);
    }

    private void settings() {
        if (running) return;
        LinearLayout box = openPanel("Cài đặt chung");
        EditText l = field(box, "Số vòng lặp (0 = vô hạn)", loops);
        EditText m = field(box, "Tự dừng sau (phút, 0 = tắt)", minutes);
        EditText c = field(box, "Đếm ngược trước khi chạy (giây)", countdown);
        EditText j = field(box, "Lệch vị trí ngẫu nhiên (pixel)", jitter);
        EditText r = field(box, "Cộng thêm độ trễ ngẫu nhiên (ms)", randomDelay);
        Runnable apply = () -> {
            loops = number(l, 0, 1000000000);
            minutes = number(m, 0, 100000);
            countdown = number(c, 0, 3600);
            jitter = number(j, 0, 500);
            randomDelay = number(r, 0, 600000);
            save();
        };
        button(box, "Lưu", () -> { apply.run(); closePanel(); });
        button(box, "Tốc độ nhanh (chờ 100 ms)", () -> speed(100));
        button(box, "Tốc độ vừa (chờ 500 ms)", () -> speed(500));
        button(box, "Tốc độ chậm (chờ 2 giây)", () -> speed(2000));
        button(box, "Xóa tất cả điểm", () -> { steps.clear(); closePanel(); drawMarkers(); save(); });

        TextView t = new TextView(ui());
        t.setText("\nHồ sơ (ví dụ: tên game)");
        box.addView(t);
        EditText name = new EditText(ui());
        name.setSingleLine();
        box.addView(name);
        button(box, "Lưu thành hồ sơ", () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { toast("Nhập tên hồ sơ"); return; }
            apply.run();
            prefs.edit().putString("p:" + n, toJson()).apply();
            settings();
        });
        for (String key : new TreeSet<>(prefs.getAll().keySet())) {
            if (!key.startsWith("p:")) continue;
            button(box, "Mở: " + key.substring(2), () -> {
                load(prefs.getString(key, null)); save(); closePanel(); drawMarkers();
            });
            button(box, "Xóa: " + key.substring(2), () -> { prefs.edit().remove(key).apply(); settings(); });
        }
        ClipboardManager clip = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        button(box, "Sao chép cấu hình", () -> {
            apply.run();
            clip.setPrimaryClip(ClipData.newPlainText("autoclick", toJson()));
            toast("Đã sao chép");
        });
        button(box, "Dán cấu hình", () -> {
            ClipData d = clip.getPrimaryClip();
            if (d != null && load(String.valueOf(d.getItemAt(0).getText()))) {
                save(); closePanel(); drawMarkers();
            } else toast("Không đọc được cấu hình");
        });
        button(box, "Đóng", this::closePanel);
    }

    // ---------- tiện ích ----------

    /** Vẽ lại thanh nổi sau khi đổi giao diện. */
    void refresh() {
        if (bar == null || recorder != null) return;
        closePanel();
        WindowManager.LayoutParams old = (WindowManager.LayoutParams) bar.getLayoutParams();
        int x = old.x, y = old.y;
        wm.removeView(bar);
        bar = null;
        showBar();
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) bar.getLayoutParams();
        p.x = x; p.y = y;
        wm.updateViewLayout(bar, p);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        refresh();
    }

    private void toggleMarkers() {
        hidden = !hidden;
        setTouchable(!running);
        toast(hidden ? "Đã ẩn các điểm" : "Đã hiện các điểm");
    }

    private void finish() {
        stop();
        toast("Đã chạy xong");
        if (prefs.getInt("vibrate", 1) == 1)
            ((Vibrator) getSystemService(VIBRATOR_SERVICE))
                .vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    private void move(int from, int to) {
        Collections.swap(steps, from, to);
        closePanel(); drawMarkers(); save();
    }

    private void speed(long delay) {
        for (Step s : steps) s.delay = delay;
        save();
        closePanel();
        toast("Đã đặt cho " + steps.size() + " điểm");
    }

    // ---------- lưu / tải ----------

    private String toJson() {
        try {
            JSONArray a = new JSONArray();
            for (Step s : steps) a.put(s.toJson());
            return new JSONObject().put("steps", a).put("loops", loops).put("minutes", minutes)
                .put("countdown", countdown).put("jitter", jitter).put("randomDelay", randomDelay).toString();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    private boolean load(String json) {
        if (json == null) return false;
        try {
            JSONObject o = new JSONObject(json);
            JSONArray a = o.getJSONArray("steps");
            List<Step> loaded = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) loaded.add(Step.fromJson(a.getJSONObject(i)));
            steps.clear();
            steps.addAll(loaded);
            loops = o.optInt("loops"); minutes = o.optInt("minutes"); countdown = o.optInt("countdown");
            jitter = o.optInt("jitter"); randomDelay = o.optInt("randomDelay");
            return true;
        } catch (JSONException e) { return false; }
    }

    private void save() { prefs.edit().putString("current", toJson()).apply(); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
