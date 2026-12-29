package org.openbruisers.play;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** The player's own places and sizes for one screen's controls. Knows nothing of Android, so it can be tested. */
final class Custom {
    static final float SMALLEST = 0.6f, BIGGEST = 2f;

    /** The middle, as a part of the screen's width and height, so that it fits other screens too. */
    static final class Spot {
        float x, y, size = 1;
    }

    private final Map<String, Spot> spots = new TreeMap<>();

    /** Such as "RB=0.9,0.1,1.2;stick0=...". What cannot be read is left out. */
    static Custom parse(String text) {
        Custom c = new Custom();
        for (String part : text.split(";")) {
            String[] sides = part.split("=");
            String[] n = sides.length == 2 ? sides[1].split(",") : new String[0];
            if (n.length != 3) continue;
            try {
                Spot s = new Spot();
                s.x = within(Float.parseFloat(n[0]), 0, 1);
                s.y = within(Float.parseFloat(n[1]), 0, 1);
                s.size = within(Float.parseFloat(n[2]), SMALLEST, BIGGEST);
                c.spots.put(sides[0], s);
            } catch (NumberFormatException e) {
                // keep the usual place
            }
        }
        return c;
    }

    String text() {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, Spot> e : spots.entrySet()) {
            Spot s = e.getValue();
            out.append(String.format(Locale.ROOT, "%s=%.4f,%.4f,%.2f;", e.getKey(), s.x, s.y, s.size));
        }
        return out.toString();
    }

    /** Where a control is on a screen of w by h pixels, whole on the screen. */
    Spot of(Layouts.Control c, float w, float h, float dp) {
        Spot own = spots.get(c.id()), s = new Spot();
        if (own == null) {
            s.x = (c.right ? w - c.x * dp : c.x * dp) / w;
            s.y = (c.y >= 0 ? h - c.y * dp : -c.y * dp) / h;
        } else {
            s.x = own.x;
            s.y = own.y;
            s.size = own.size;
        }
        float rx = c.rx * dp * s.size / w, ry = c.ry * dp * s.size / h;
        s.x = within(s.x, rx, 1 - rx);
        s.y = within(s.y, ry, 1 - ry);
        return s;
    }

    void put(Layouts.Control c, float x, float y, float size) {
        Spot s = new Spot();
        s.x = within(x, 0, 1);
        s.y = within(y, 0, 1);
        s.size = within(size, SMALLEST, BIGGEST);
        spots.put(c.id(), s);
    }

    void clear() {
        spots.clear();
    }

    private static float within(float v, float low, float high) {
        return Float.isNaN(v) ? low : Math.max(low, Math.min(high, v));
    }
}
