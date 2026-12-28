package vn.autoclick;

import org.json.JSONException;
import org.json.JSONObject;

/** Một thao tác: chạm (hoặc giữ) tại x,y; hoặc vuốt tới x2,y2. */
class Step {
    boolean swipe, together;
    int x, y, x2, y2;
    long hold = 50, delay = 500;
    int repeat = 1;

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("swipe", swipe).put("together", together)
            .put("x", x).put("y", y).put("x2", x2).put("y2", y2)
            .put("hold", hold).put("delay", delay).put("repeat", repeat);
    }

    static Step fromJson(JSONObject o) throws JSONException {
        Step s = new Step();
        s.swipe = o.getBoolean("swipe");
        s.together = o.optBoolean("together");
        s.x = o.getInt("x"); s.y = o.getInt("y");
        s.x2 = o.optInt("x2"); s.y2 = o.optInt("y2");
        s.hold = Math.max(1, Math.min(59000, o.getLong("hold")));
        s.delay = Math.max(0, o.getLong("delay"));
        s.repeat = Math.max(1, o.getInt("repeat"));
        return s;
    }
}
