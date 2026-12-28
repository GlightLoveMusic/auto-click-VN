package vn.autoclick;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.List;

/** Vẽ dải vuốt từ điểm đầu (đậm, to) tới điểm cuối (mũi tên). Không nhận chạm. */
class RibbonView extends View {
    private final List<Step> steps;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] origin = new int[2];

    RibbonView(Context c, List<Step> steps) {
        super(c);
        this.steps = steps;
    }

    @Override protected void onDraw(Canvas canvas) {
        getLocationOnScreen(origin);
        canvas.translate(-origin[0], -origin[1]);
        int rgb = Ui.accent(getContext()) & 0x00FFFFFF;
        float width = Ui.dp(getContext(), 22);
        for (Step s : steps) {
            if (!s.swipe) continue;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(width);
            // đầu nhạt dần về đậm để nhìn ra hướng vuốt
            paint.setShader(new LinearGradient(s.x, s.y, s.x2 + 0.1f, s.y2 + 0.1f,
                rgb | 0x40000000, rgb | 0xC0000000, Shader.TileMode.CLAMP));
            canvas.drawLine(s.x, s.y, s.x2, s.y2, paint);
            paint.setShader(null);

            float length = (float) Math.hypot(s.x2 - s.x, s.y2 - s.y);
            if (length < width * 3) continue;
            paint.setColor(0xFFFFFFFF);
            paint.setStrokeWidth(Ui.dp(getContext(), 2));
            float ux = (s.x2 - s.x) / length, uy = (s.y2 - s.y) / length, a = width / 4;
            for (float d = width * 1.5f; d < length - width; d += width * 1.5f) {
                float x = s.x + ux * d, y = s.y + uy * d;
                canvas.drawLine(x - ux * a - uy * a, y - uy * a + ux * a, x, y, paint);
                canvas.drawLine(x - ux * a + uy * a, y - uy * a - ux * a, x, y, paint);
            }
        }
    }
}
