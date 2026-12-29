package org.openbruisers.play;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** A control with its place on this screen, its pictures and the finger that holds it. */
final class Placed {
    final Layouts.Control what;
    final float x, y, rx, ry, size;
    final Bitmap idle;
    Bitmap held;
    float knobX, knobY;
    int finger = -1, dirX, dirY;
    long since;

    Placed(Layouts.Control c, Custom custom, int width, int height, float dp, int cell) {
        what = c;
        Custom.Spot s = custom.of(c, width, height, dp);
        size = s.size;
        x = s.x * width;
        y = s.y * height;
        rx = c.rx * dp * size;
        ry = c.ry * dp * size;
        int w = Math.round(2 * rx / cell), h = Math.round(2 * ry / cell);
        switch (c.kind) {
            case STICK: {
                int knob = Math.max(Math.round(w * .5f), PixelArt.textWidth(c.caption, 1) + 9);
                idle = bitmap(PixelArt.ring(w));
                held = bitmap(PixelArt.button(true, c.caption, "", PixelArt.CAPTION, knob, knob, false));
                break;
            }
            case DPAD:
                idle = bitmap(PixelArt.dpad(w, 0, 0));
                held = idle;
                break;
            default:
                boolean round = c.kind == Layouts.Kind.ROUND;
                idle = bitmap(PixelArt.button(round, c.label, c.caption, c.color, w, h, false));
                held = bitmap(PixelArt.button(round, c.label, c.caption, c.color, w, h, true));
        }
    }

    static Bitmap bitmap(PixelArt a) {
        return Bitmap.createBitmap(a.px, a.w, a.h, Bitmap.Config.ARGB_8888);
    }

    /** How far a finger is from the middle: 1 is the edge. */
    float distance(float fx, float fy) {
        float dx = (fx - x) / rx, dy = (fy - y) / ry;
        return what.kind == Layouts.Kind.PILL ? Math.max(Math.abs(dx), Math.abs(dy)) : (float) Math.hypot(dx, dy);
    }

    void draw(Canvas canvas, int cell, Paint paint) {
        if (what.kind == Layouts.Kind.STICK) {
            draw(canvas, idle, x, y, cell, paint);
            draw(canvas, held, x + knobX * rx * .55f, y + knobY * ry * .55f, cell, paint);
        } else {
            draw(canvas, finger >= 0 ? held : idle, x, y, cell, paint);
        }
    }

    private static final RectF BOX = new RectF(); // only the main thread draws

    static void draw(Canvas canvas, Bitmap b, float cx, float cy, int cell, Paint paint) {
        float left = Math.round(cx - b.getWidth() * cell / 2f), top = Math.round(cy - b.getHeight() * cell / 2f);
        BOX.set(left, top, left + b.getWidth() * cell, top + b.getHeight() * cell);
        canvas.drawBitmap(b, null, BOX, paint);
    }
}
