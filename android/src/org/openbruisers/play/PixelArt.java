package org.openbruisers.play;

/**
 * Small pictures drawn pixel by pixel, to be shown enlarged without smoothing. Our own drawings in the style of the
 * game's: black outline, grey metal rim, dark face, a thick lower edge. Needs nothing of Android, so a PC can draw them.
 */
final class PixelArt {
    static final int OUTLINE = 0xFF000000, RIM = 0xFF6E6E74, RIM_LIGHT = 0xFFA9A9B0, EDGE = 0xFF3A3A40;
    static final int FACE = 0xFF17171A, FACE_HELD = 0xFF3B1210, SHADE = 0xFF0B0B0D, CAPTION = 0xFFC9C9CF;
    private static final int GAP = 2; // between a label and what it does
    static final int DEPTH = 2; // the lower edge; a held button sinks by it

    /** Rows of five or three pixels, top to bottom, '#' set. Letters are five high. */
    private static final String[] FONT = {
        "A.#.#.#####.##.#", "B##.#.###.#.###.", "C.###..#..#...##", "D##.#.##.##.###.", "E####..##.#..###",
        "F####..##.#..#..", "G.###..#.##.#.##", "H#.##.#####.##.#", "I###.#..#..#.###", "J..#..#..##.#.#.",
        "K#.##.###.#.##.#", "L#..#..#..#..###", "O####.##.##.####", "P##.#.###.#..#..", "Q.#.#.##.#.#..##",
        "R##.#.###.#.##.#", "S.###...#...###.", "T###.#..#..#..#.", "U#.##.##.##.####", "V#.##.##.##.#.#.",
        "X#.##.#.#.#.##.#", "Y#.##.#.#..#..#.", "Z###..#.#.#..###", "/..#..#.#.#..#..", "3###..#.##..####",
        "1.#.##..#..#.###", "2##...#.#.#..###", "!.#..#..#.....#.", "..............#.", "0####.##.##.####",
        "4#.##.####..#..#", "5####..##...###.", "6.###..####.####", "7###..#.#..#..#.", "8####.#####.####", "9####.####..###.",
        "%#.#..#.#.#..#.#",
        "-......###......", ":....#.....#....", "'.#..#..........", "?###..#.#.....#.",
        "M#...###.###.#.##...##...#", "N#..###.##.###..##..#", "W#...##...##.#.###.###...#",
    };

    final int w, h;
    final int[] px;

    PixelArt(int w, int h) {
        this.w = w; this.h = h;
        px = new int[w * h];
    }

    void set(int x, int y, int color) {
        if (x >= 0 && y >= 0 && x < w && y < h) px[y * w + x] = color;
    }

    int get(int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h ? px[y * w + x] : 0;
    }

    private static String glyph(char ch) {
        for (String g : FONT) if (g.charAt(0) == ch) return g.substring(1);
        return null;
    }

    /** Every glyph's rows are as wide as its pattern is long, over five rows. */
    private static int glyphWidth(char ch) {
        String g = glyph(ch);
        return g == null ? 2 : (g.length() + 4) / 5;
    }

    static int textWidth(String text, int scale) {
        int width = 0;
        for (char ch : text.toCharArray()) width += (glyphWidth(ch) + 1) * scale;
        return Math.max(0, width - scale);
    }

    /** Every glyph fills its five rows. */
    static boolean fontIsWhole() {
        for (String g : FONT) if ((g.length() - 1) % 5 != 0) return false;
        return true;
    }

    static boolean canWrite(String text) {
        for (char ch : text.toCharArray()) if (ch != ' ' && glyph(ch) == null) return false;
        return true;
    }

    void text(String text, int x, int y, int scale, int color) {
        for (char ch : text.toCharArray()) {
            String g = glyph(ch);
            int gw = glyphWidth(ch);
            for (int i = 0; g != null && i < g.length(); i++) {
                if (g.charAt(i) != '#') continue;
                for (int d = 0; d < scale * scale; d++) {
                    set(x + (i % gw) * scale + d % scale, y + (i / gw) * scale + d / scale, color);
                }
            }
            x += (gw + 1) * scale;
        }
    }

    private void centred(String text, int cx2, int y, int scale, int color) {
        int x = (cx2 - textWidth(text, scale)) / 2;
        text(text, x + 1, y + 1, scale, OUTLINE);
        text(text, x, y, scale, color);
    }

    private interface Shape { boolean has(double x, double y, double shrink); }

    /** The body of a button: outline, rim with light from above, face, and the lower edge under it. */
    private void body(Shape shape, int height, boolean held) {
        int sink = held ? DEPTH : 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double cx = x + .5, cy = y + .5 - sink;
                if (shape.has(cx, cy, 3)) set(x, y, held ? FACE_HELD : cy > height * .72 ? SHADE : FACE);
                else if (shape.has(cx, cy, 1)) set(x, y, cy < height * .42 ? RIM_LIGHT : RIM);
                else if (shape.has(cx, cy, 0)) set(x, y, OUTLINE);
                else if (!held) {
                    if (shape.has(cx, cy - DEPTH + 1, 1)) set(x, y, EDGE);
                    else if (shape.has(cx, cy - DEPTH, 0)) set(x, y, OUTLINE);
                }
            }
        }
    }

    private static Shape ellipse(int w, int h) {
        return (x, y, s) -> {
            double dx = (x - w / 2.0) / (w / 2.0 - s), dy = (y - h / 2.0) / (h / 2.0 - s);
            return dx * dx + dy * dy <= 1;
        };
    }

    private static Shape rounded(int w, int h) {
        double corner = Math.min(w, h) * .32;
        return (x, y, s) -> {
            double left = Math.min(x, w - x) - s, top = Math.min(y, h - y) - s;
            return left >= 0 && top >= 0 && left + top >= Math.max(1, corner - s * .6);
        };
    }

    private static Shape cross(int size) {
        double arm = size * .18;
        return (x, y, s) -> {
            double dx = Math.abs(x - size / 2.0), dy = Math.abs(y - size / 2.0), end = size / 2.0 - s;
            return dx <= end && dy <= end && (dx <= arm - s + 1 || dy <= arm - s + 1);
        };
    }

    /** Whether the text at this size keeps clear of the rim, at the corners of its lines too. */
    private static boolean fits(boolean round, String label, String caption, int w, int h, int scale) {
        double halfTall = (5 * scale + (caption.isEmpty() ? 0 : GAP + 5)) / 2.0, margin = 5;
        double half = textWidth(label, scale) / 2.0, small = textWidth(caption, 1) / 2.0;
        if (!round) return halfTall <= h / 2.0 - margin + 1 && Math.max(half, small) <= w / 2.0 - margin - 1;
        double r = Math.min(w, h) / 2.0 - margin + 1;
        return Math.hypot(half, halfTall) <= r + 1 && Math.hypot(small, caption.isEmpty() ? 0 : halfTall) <= r + 1;
    }

    /** A button of w by h pixels, and the lower edge below them. */
    static PixelArt button(boolean round, String label, String caption, int color, int w, int h, boolean held) {
        int scale = 1;
        int most = caption.isEmpty() || w >= 45 ? 4 : 2; // so that the four punches look alike
        while (scale < most && fits(round, label, caption, w, h, scale + 1)) scale++;
        int tall = 5 * scale + (caption.isEmpty() ? 0 : GAP + 5);
        // An even picture cannot have an odd text in its middle, so the button gives way by a pixel.
        if ((w - textWidth(label, scale)) % 2 != 0) w--;
        if ((h - tall) % 2 != 0) h--;
        PixelArt a = new PixelArt(w, h + DEPTH);
        a.body(round ? ellipse(w, h) : rounded(w, h), h, held);
        int y = (h - tall) / 2 + (held ? DEPTH : 0);
        a.centred(label, w, y, scale, color);
        if (!caption.isEmpty()) a.centred(caption, w, y + 5 * scale + GAP, 1, CAPTION);
        return a;
    }

    /** The red bar over a message. */
    static PixelArt bar(String title, int w, int h) {
        PixelArt a = new PixelArt(w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) a.set(x, y, y == 0 ? 0xFFB23A2C : y >= h - 1 ? 0xFF3A0B08 : 0xFF7A1D14);
        a.centred(title, w, (h - 5) / 2, 1, Layouts.WHITE);
        return a;
    }

    /** A line of text on nothing. */
    static PixelArt line(String text, int w, int h) {
        PixelArt a = new PixelArt(w, h);
        a.centred(text, w, (h - 6) / 2, 1, Layouts.WHITE);
        return a;
    }

    /** The d-pad; the held direction is lit. */
    static PixelArt dpad(int size, int dx, int dy) {
        PixelArt a = new PixelArt(size, size + DEPTH);
        a.body(cross(size), size, false);
        int far = Math.round(size * .36f), tip = Math.max(2, size / 14);
        int[][] ways = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        for (int[] way : ways) {
            boolean lit = way[0] != 0 ? way[0] == dx : way[1] == dy;
            for (int row = 0; row <= tip; row++) {
                for (int side = -row; side <= row; side++) {
                    int along = far - row;
                    a.set(size / 2 + way[0] * along + (way[0] == 0 ? side : 0),
                            size / 2 + way[1] * along + (way[1] == 0 ? side : 0), lit ? Layouts.YELLOW : 0xFFE4E4E8);
                }
            }
        }
        return a;
    }

    /** The ring that a stick moves in. */
    static PixelArt ring(int size) {
        PixelArt a = new PixelArt(size, size);
        Shape s = ellipse(size, size);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double cx = x + .5, cy = y + .5;
                if (s.has(cx, cy, 3)) a.set(x, y, 0x66101012);
                else if (s.has(cx, cy, 1)) a.set(x, y, cy < size * .42 ? RIM_LIGHT : RIM);
                else if (s.has(cx, cy, 0)) a.set(x, y, OUTLINE);
            }
        }
        return a;
    }
}
