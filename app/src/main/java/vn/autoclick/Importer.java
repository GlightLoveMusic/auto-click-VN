package vn.autoclick;

import java.util.Iterator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.*;

/** Đọc macro của app này, và cố đoán định dạng của app khác (JSON hoặc dòng "x,y,delay"). */
class Importer {
    private static final int MAX = 1000;
    private static final Pattern LINE =
        Pattern.compile("^\\s*(\\d{1,5})\\s*[,; \\t]\\s*(\\d{1,5})(?:\\s*[,; \\t]\\s*(\\d{1,7}))?\\s*$");

    /** Trả về cấu hình chuẩn {"steps":[...]} hoặc null nếu không đọc được. */
    static JSONObject parse(String text) {
        if (text == null) return null;
        text = text.replace("\uFEFF", "").trim();
        try {
            JSONArray steps = new JSONArray();
            if (text.startsWith("{") || text.startsWith("[")) {
                Object root = new JSONTokener(text).nextValue();
                if (isOwn(root)) return (JSONObject) root;
                walk(root, steps, 0);
            } else {
                for (String line : text.split("\\r?\\n")) {
                    Matcher m = LINE.matcher(line);
                    if (!m.matches() || steps.length() >= MAX) continue;
                    steps.put(step(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)))
                        .put("delay", m.group(3) == null ? 500 : Long.parseLong(m.group(3))));
                }
            }
            return steps.length() == 0 ? null : new JSONObject().put("steps", steps);
        } catch (JSONException e) { return null; }
    }

    private static boolean isOwn(Object root) {
        if (!(root instanceof JSONObject)) return false;
        JSONArray a = ((JSONObject) root).optJSONArray("steps");
        if (a == null) return false;
        for (int i = 0; i < a.length(); i++) {
            JSONObject s = a.optJSONObject(i);
            if (s == null || !s.has("swipe") || !s.has("x") || !s.has("y")
                || !s.has("hold") || !s.has("delay") || !s.has("repeat")) return false;
        }
        return true;
    }

    private static JSONObject step(int x, int y) throws JSONException {
        return new JSONObject().put("swipe", false).put("x", x).put("y", y)
            .put("hold", 50).put("delay", 500).put("repeat", 1);
    }

    /** Tìm giá trị theo nhiều tên khóa, không phân biệt hoa thường và dấu gạch dưới. */
    private static Object get(JSONObject o, String... names) {
        for (String name : names)
            for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                String key = it.next();
                if (key.replace("_", "").toLowerCase(Locale.ROOT).equals(name)) return o.opt(key);
            }
        return null;
    }

    private static Double num(Object v) {
        if (v == null) return null;
        try {
            double d = Double.parseDouble(v.toString());
            return Double.isNaN(d) || Double.isInfinite(d) ? null : d;
        } catch (NumberFormatException e) { return null; }
    }

    private static int[] point(Object v) {
        if (!(v instanceof JSONObject)) return null;
        JSONObject o = (JSONObject) v;
        return pair(num(get(o, "x", "posx", "positionx")), num(get(o, "y", "posy", "positiony")));
    }

    private static int[] pair(Double x, Double y) {
        if (x == null || y == null || x < 0 || y < 0 || x > 20000 || y > 20000) return null;
        return new int[] {(int) Math.round(x), (int) Math.round(y)};
    }

    private static void walk(Object node, JSONArray out, int depth) throws JSONException {
        if (depth > 20 || out.length() >= MAX) return;
        if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) walk(a.opt(i), out, depth + 1);
            return;
        }
        if (!(node instanceof JSONObject)) return;
        JSONObject o = (JSONObject) node;

        int[] from = pair(num(get(o, "x", "posx", "positionx", "startx", "x1", "fromx")),
                          num(get(o, "y", "posy", "positiony", "starty", "y1", "fromy")));
        int[] to = pair(num(get(o, "endx", "x2", "tox")), num(get(o, "endy", "y2", "toy")));
        if (from == null) {
            from = point(get(o, "start", "from", "position", "point"));
            if (to == null) to = point(get(o, "end", "to"));
        }
        if (from == null) {
            Object path = get(o, "points", "path");
            if (path instanceof JSONArray && ((JSONArray) path).length() > 0) {
                JSONArray a = (JSONArray) path;
                from = point(a.opt(0));
                if (a.length() > 1) to = point(a.opt(a.length() - 1));
            }
        }
        if (from == null) {
            for (Iterator<String> it = o.keys(); it.hasNext(); ) walk(o.opt(it.next()), out, depth + 1);
            return;
        }
        JSONObject s = step(from[0], from[1]);
        if (to != null && (to[0] != from[0] || to[1] != from[1]))
            s.put("swipe", true).put("x2", to[0]).put("y2", to[1]).put("hold", 300);
        Double delay = num(get(o, "delay", "interval", "delayafter", "postdelay", "delayms", "wait"));
        Double hold = num(get(o, "duration", "hold", "holdtime", "pressduration", "swipeduration"));
        Double repeat = num(get(o, "repeat", "repeatcount", "count", "times"));
        if (delay != null) s.put("delay", Math.max(0, delay.longValue()));
        if (hold != null) s.put("hold", Math.max(1, Math.min(59000, hold.longValue())));
        if (repeat != null) s.put("repeat", Math.max(1, Math.min(1000000, repeat.intValue())));
        out.put(s);
    }
}
