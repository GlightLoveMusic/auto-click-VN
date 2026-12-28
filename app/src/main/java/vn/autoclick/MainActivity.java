package vn.autoclick;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        TextView help = new TextView(this);
        help.setTextSize(16);
        help.setText("1. Bấm nút dưới, bật \"Auto Click\" trong Trợ năng.\n"
            + "2. Thanh nổi sẽ hiện ra trên màn hình.\n\n"
            + "＋ thêm điểm chạm    ↗ thêm vuốt\n● ghi thao tác    ▶ chạy / dừng\n"
            + "⚙ cài đặt chung, hồ sơ    － xóa điểm cuối\n✥ kéo thanh    ✕ ẩn thanh\n\n"
            + "Chạm vào một điểm để chỉnh riêng, kéo để di chuyển.\n"
            + "Đang chạy: bấm Giảm âm lượng để dừng khẩn cấp.");
        root.addView(help);
        button(root, "Mở cài đặt Trợ năng", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button(root, "Hiện lại thanh nổi", () -> {
            if (ClickService.instance == null) Toast.makeText(this, "Chưa bật Trợ năng", Toast.LENGTH_SHORT).show();
            else ClickService.instance.showBar();
        });
        setContentView(root);
    }

    private void button(LinearLayout root, String text, Runnable action) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setOnClickListener(v -> action.run());
        root.addView(btn);
    }
}
