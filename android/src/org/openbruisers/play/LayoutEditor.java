package org.openbruisers.play;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Move and resize the touch buttons. The game's options open it. */
final class LayoutEditor extends View {
    private static final Layouts.Mode[] SCREENS = {Layouts.Mode.FIGHT, Layouts.Mode.MENU, Layouts.Mode.CORNER,
        Layouts.Mode.TAP, Layouts.Mode.PUNCH, Layouts.Mode.TIMING, Layouts.Mode.WALK, Layouts.Mode.LINE, Layouts.Mode.START};
    private static final String[] NAMES = {"FIGHTS", "MENUS", "CORNER BREAK", "DIALOGS", "PUNCH BAGS", "SKIP ROPE",
        "WALKING", "SODA LINE", "INTROS"};
    private static final int WIDE = 100, GAP = 4, TALL = 18, BAR = 13, SLIDER = 21; // the panel, in drawn pixels

    private static final int LEAST_SEEN = 40; // here even unseen buttons can be found

    /** A button of the panel in the middle. */
    private static final class Tool {
        final String name;
        final Bitmap idle, held;
        final RectF box = new RectF();
        final Runnable action;

        Tool(String name, int color, Runnable action) {
            this.name = name;
            this.action = action;
            int w = (WIDE - 3 * GAP) / 2;
            idle = Placed.bitmap(PixelArt.button(false, name, "", color, w, TALL, false));
            held = Placed.bitmap(PixelArt.button(false, name, "", color, w, TALL, true));
        }
    }

    private final Saved saved;
    private final Runnable done;
    private final float dp;
    private final int cell;
    private final Paint paint = new Paint(), plain = new Paint();
    private final List<Tool> tools = new ArrayList<>();
    private List<Placed> placed = new ArrayList<>();
    private Custom custom;
    private int screen;
    private String chosen;
    private Tool pressed;
    private Placed dragged;
    private float grabX, grabY;
    private Bitmap title, hint, strength;
    private final RectF slider = new RectF();
    private boolean sliding;
    private int opacity;

    LayoutEditor(Context context, Runnable done) {
        super(context);
        this.done = done;
        saved = new Saved(context);
        opacity = saved.opacity();
        dp = getResources().getDisplayMetrics().density;
        cell = Math.max(2, Math.round(1.7f * dp));
        paint.setFilterBitmap(false);
        tools.add(new Tool("PREV", Layouts.WHITE, () -> turn(-1)));
        tools.add(new Tool("NEXT", Layouts.WHITE, () -> turn(1)));
        tools.add(new Tool("SMALLER", Layouts.YELLOW, () -> resize(-.1f)));
        tools.add(new Tool("BIGGER", Layouts.YELLOW, () -> resize(.1f)));
        tools.add(new Tool("RESET", Layouts.RED, this::reset));
        tools.add(new Tool("DONE", Layouts.GREEN, done));
        turn(0);
    }

    private void turn(int step) {
        screen = (screen + step + SCREENS.length) % SCREENS.length;
        custom = saved.layout(SCREENS[screen]);
        chosen = null;
        title = Placed.bitmap(PixelArt.bar(NAMES[screen], WIDE, BAR));
        hint = Placed.bitmap(PixelArt.bar("DRAG THE BUTTONS", WIDE, 9));
        place();
    }

    private void slide(float x) {
        float from = slider.left + 3 * cell, to = slider.right - 3 * cell;
        opacity = Math.round(100 * Math.max(0, Math.min(1, (x - from) / (to - from))));
        strength = null;
    }

    private void reset() {
        custom.clear();
        chosen = null;
        saved.layout(SCREENS[screen], custom);
        place();
    }

    private void resize(float by) {
        for (Placed p : placed) {
            if (!p.what.id().equals(chosen)) continue;
            custom.put(p.what, p.x / getWidth(), p.y / getHeight(), p.size + by);
            saved.layout(SCREENS[screen], custom);
        }
        place();
    }

    private void place() {
        if (getWidth() == 0) return;
        placed = new ArrayList<>();
        for (Layouts.Control c : Layouts.of(Layouts.State.full(SCREENS[screen]))) {
            placed.add(new Placed(c, custom, getWidth(), getHeight(), dp, cell));
        }
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        int rows = (tools.size() + 1) / 2, step = TALL + PixelArt.DEPTH + 2;
        int all = BAR + 9 + 2 + rows * step + SLIDER;
        float left = (w - WIDE * cell) / 2f, top = (h - all * cell) / 2f + (BAR + 9 + 2) * cell;
        for (int i = 0; i < tools.size(); i++) {
            Tool t = tools.get(i);
            float x = left + (GAP + i % 2 * ((WIDE - 3 * GAP) / 2 + GAP)) * cell, y = top + i / 2 * step * cell;
            t.box.set(x, y, x + t.idle.getWidth() * cell, y + t.idle.getHeight() * cell);
        }
        slider.set(left + GAP * cell, top + (rows * step + 9) * cell, left + (WIDE - GAP) * cell, top + (rows * step + SLIDER - 2) * cell);
        place();
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xC8000000);
        for (Placed p : placed) {
            paint.setAlpha(Math.max(LEAST_SEEN, opacity * 255 / 100));
            p.draw(canvas, cell, paint);
            if (p.what.id().equals(chosen)) frame(canvas, p);
        }
        paint.setAlpha(255);
        float middle = getWidth() / 2f, top = tools.get(0).box.top - (BAR + 9 + 2) * cell;
        plain.setColor(0xF0101013);
        canvas.drawRect(middle - (WIDE / 2f + 2) * cell, top - 2 * cell, middle + (WIDE / 2f + 2) * cell,
                slider.bottom + 3 * cell, plain);
        Placed.draw(canvas, title, middle, top + BAR * cell / 2f, cell, paint);
        Placed.draw(canvas, hint, middle, top + (BAR + 4.5f) * cell, cell, paint);
        for (Tool t : tools) {
            boolean off = chosen == null && (t.name.equals("SMALLER") || t.name.equals("BIGGER"));
            paint.setAlpha(off ? 90 : 255);
            Placed.draw(canvas, t == pressed ? t.held : t.idle, t.box.centerX(), t.box.centerY(), cell, paint);
        }
        paint.setAlpha(255);
        drawSlider(canvas);
    }

    private void drawSlider(Canvas canvas) {
        if (strength == null) strength = Placed.bitmap(PixelArt.line("OPACITY " + opacity + "%", WIDE, 7));
        Placed.draw(canvas, strength, slider.centerX(), slider.top - 5 * cell, cell, paint);
        float middle = slider.centerY(), knob = slider.left + 3 * cell + (slider.width() - 6 * cell) * opacity / 100;
        block(canvas, slider.left, middle - 2 * cell, slider.right, middle + 2 * cell, PixelArt.RIM);
        block(canvas, slider.left + cell, middle - cell, slider.right - cell, middle + cell, PixelArt.SHADE);
        block(canvas, slider.left + cell, middle - cell, knob, middle + cell, Layouts.YELLOW);
        block(canvas, knob - 3 * cell, slider.top, knob + 3 * cell, slider.bottom, PixelArt.OUTLINE);
        block(canvas, knob - 2 * cell, slider.top + cell, knob + 2 * cell, slider.bottom - cell, sliding ? Layouts.WHITE : PixelArt.RIM_LIGHT);
    }

    private void block(Canvas canvas, float l, float t, float r, float b, int color) {
        plain.setColor(color);
        canvas.drawRect(l, t, r, b, plain);
    }

    private void frame(Canvas canvas, Placed p) {
        plain.setColor(Layouts.YELLOW);
        float l = p.x - p.rx - 2 * cell, r = p.x + p.rx + 2 * cell, t = p.y - p.ry - 2 * cell, b = p.y + p.ry + 3 * cell;
        canvas.drawRect(l, t, r, t + cell, plain);
        canvas.drawRect(l, b - cell, r, b, plain);
        canvas.drawRect(l, t, l + cell, b, plain);
        canvas.drawRect(r - cell, t, r, b, plain);
    }

    /** One finger at a time; nothing gets through to the game. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                for (Tool t : tools) if (t.box.contains(x, y)) pressed = t;
                if (pressed != null) break;
                if (slider.contains(x, y) || slider.contains(x, y - 5 * cell) || slider.contains(x, y + 5 * cell)) {
                    sliding = true;
                    slide(x);
                    break;
                }
                for (Placed p : placed) {
                    if (p.distance(x, y) < 1.2f && (dragged == null || p.distance(x, y) < dragged.distance(x, y))) dragged = p;
                }
                chosen = dragged == null ? null : dragged.what.id();
                if (dragged != null) {
                    grabX = x - dragged.x;
                    grabY = y - dragged.y;
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (sliding) slide(x);
                if (dragged == null || e.getPointerCount() > 1) break;
                custom.put(dragged.what, (x - grabX) / getWidth(), (y - grabY) / getHeight(), dragged.size);
                Placed moved = new Placed(dragged.what, custom, getWidth(), getHeight(), dp, cell);
                placed.set(placed.indexOf(dragged), moved);
                dragged = moved;
                break;
            case MotionEvent.ACTION_UP: {
                if (sliding) saved.opacity(opacity);
                sliding = false;
                if (dragged != null) saved.layout(SCREENS[screen], custom);
                dragged = null;
                Tool t = pressed;
                pressed = null;
                if (t != null && t.box.contains(x, y)) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    t.action.run();
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                if (sliding) saved.opacity(opacity);
                sliding = false;
                pressed = null;
                dragged = null;
                break;
            default:
        }
        invalidate();
        return true;
    }
}
