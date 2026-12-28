package vn.autoclick;

import static org.junit.Assert.*;
import org.json.JSONObject;
import org.junit.Test;

public class ImporterTest {
    private static JSONObject first(String text) throws Exception {
        return Importer.parse(text).getJSONArray("steps").getJSONObject(0);
    }

    @Test public void readsOtherJson() throws Exception {
        JSONObject s = first("{\"config\":{\"targets\":[{\"start_x\":10,\"startY\":20,\"endX\":30,\"endY\":40,\"Interval\":\"90\"}]}}");
        assertTrue(s.getBoolean("swipe"));
        assertEquals(10, s.getInt("x"));
        assertEquals(40, s.getInt("y2"));
        assertEquals(90, s.getLong("delay"));
    }

    @Test public void readsNestedPoint() throws Exception {
        assertEquals(7, first("[{\"position\":{\"x\":7.2,\"y\":8},\"duration\":100}]").getInt("x"));
    }

    @Test public void readsTextLines() throws Exception {
        assertEquals(250, first("# demo\n100, 200, 250\n").getLong("delay"));
    }

    @Test public void keepsOwnFormat() {
        String own = "{\"steps\":[],\"loops\":3}";
        assertEquals(3, Importer.parse(own).optInt("loops"));
    }

    @Test public void rejectsGarbage() {
        assertNull(Importer.parse("hello"));
        assertNull(Importer.parse("{\"a\":1}"));
        assertNull(Importer.parse("{broken"));
    }
}
