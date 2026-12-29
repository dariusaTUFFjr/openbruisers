package org.openbruisers.play;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** The touch buttons over the game, in pixel art. */
final class TouchControls extends View {
    private static final float REACH = 1.25f; // a finger may land a little beside a button
    private static final float DEAD = 0.18f, DPAD_DEAD = 0.25f;
    private static final int HELD_MORE = 70, FADE_MS = 120;

    private final TouchPad pad;
    private final float dp;
    private final int cell; // one drawn pixel, in the screen's pixels
    private final Paint paint = new Paint(); // no smoothing: the pixels stay sharp
    private final Saved saved;
    private Layouts.Mode shown = Layouts.Mode.NONE;
    private int idle;
    private List<Placed> placed = Collections.emptyList();
    private Layouts.State state = new Layouts.State(Layouts.Mode.NONE, 4, new HashSet<>());
    private boolean hiddenByController;

    TouchControls(Context context, TouchPad pad) {
        super(context);
        this.pad = pad;
        saved = new Saved(context);
        dp = getResources().getDisplayMetrics().density;
        cell = Math.max(2, Math.round(1.7f * dp));
        paint.setFilterBitmap(false);
        setHapticFeedbackEnabled(true);
    }

    void setState(Layouts.State next) {
        state = next;
        place();
    }

    /** The phone's Back: a short press of what goes back here. */
    void back() {
        int key = Layouts.backKey(state.mode);
        pad.key(key, true);
        postDelayed(() -> pad.key(key, false), 80);
    }

    /** A real controller is in use: get out of the way until the screen is touched. */
    void controllerUsed() {
        if (hiddenByController) return;
        hiddenByController = true;
        releaseAll();
        pad.disconnect(); // the game listens to the first controller only
        invalidate();
    }

    void releaseAll() {
        for (Placed p : placed) if (p.finger >= 0) release(p);
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        reload();
    }

    private void place() {
        if (getWidth() == 0) return;
        List<Placed> next = new ArrayList<>(), old = new ArrayList<>(placed);
        Custom custom = saved.layout(state.mode);
        if (state.mode != shown) old.clear(); // the player may have put them elsewhere there
        for (Placed p : placed) if (state.mode != shown && p.finger >= 0) release(p);
        shown = state.mode;
        idle = saved.opacity() * 255 / 100;
        for (Layouts.Control c : Layouts.of(state)) {
            Placed p = null;
            for (Placed o : old) if (o.what.same(c)) p = o;
            if (p == null) {
                p = new Placed(c, custom, getWidth(), getHeight(), dp, cell);
                p.since = SystemClock.uptimeMillis();
            }
            else old.remove(p);
            next.add(p);
        }
        for (Placed gone : old) if (gone.finger >= 0) release(gone);
        placed = next;
        invalidate();
    }

    /** After the editor: the player's places may be others now. */
    void reload() {
        releaseAll();
        placed = Collections.emptyList();
        place();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (hiddenByController) return;
        long now = SystemClock.uptimeMillis();
        boolean fading = false;
        for (Placed p : placed) {
            float shown = Math.min(1, (now - p.since) / (float) FADE_MS);
            fading |= shown < 1;
            paint.setAlpha(Math.round((p.finger >= 0 ? Math.min(255, idle + HELD_MORE) : idle) * shown));
            p.draw(canvas, cell, paint);
        }
        if (fading) postInvalidateOnAnimation();
    }

    /** Fingers that hit no button are not ours: the game gets them. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (hiddenByController) {
            hiddenByController = false;
            pad.connect();
        }
        int i = e.getActionIndex(), id = e.getPointerId(i);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                Placed p = at(e.getX(i), e.getY(i));
                if (p == null) return e.getActionMasked() != MotionEvent.ACTION_DOWN;
                p.finger = id;
                if (p.what.kind == Layouts.Kind.STICK || p.what.kind == Layouts.Kind.DPAD) move(p, e.getX(i), e.getY(i));
                else pad.key(p.what.key, true);
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                break;
            }
            case MotionEvent.ACTION_MOVE:
                for (Placed p : placed) {
                    int at = p.finger < 0 ? -1 : e.findPointerIndex(p.finger);
                    if (at >= 0) move(p, e.getX(at), e.getY(at));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                for (Placed p : placed) if (p.finger == id) release(p);
                break;
            case MotionEvent.ACTION_CANCEL:
                releaseAll();
                break;
            default:
        }
        invalidate();
        return true;
    }

    private Placed at(float x, float y) {
        Placed best = null;
        float bestDistance = REACH;
        for (Placed p : placed) {
            float d = p.distance(x, y);
            if (p.finger < 0 && d < bestDistance) {
                best = p;
                bestDistance = d;
            }
        }
        return best;
    }

    private void move(Placed p, float x, float y) {
        float dx = (x - p.x) / p.rx, dy = (y - p.y) / p.ry;
        float length = (float) Math.hypot(dx, dy);
        if (p.what.kind == Layouts.Kind.DPAD) {
            boolean flat = Math.abs(dx) > Math.abs(dy);
            boolean dead = length < DPAD_DEAD;
            turn(p, dead || !flat ? 0 : dx > 0 ? 1 : -1, dead || flat ? 0 : dy > 0 ? 1 : -1);
        } else if (p.what.kind == Layouts.Kind.STICK) {
            if (length > 1) {
                dx /= length;
                dy /= length;
            }
            p.knobX = dx;
            p.knobY = dy;
            boolean dead = length < DEAD;
            pad.stick(p.what.key, dead ? 0 : dx, dead ? 0 : dy);
        }
    }

    private void turn(Placed p, int x, int y) {
        if (p.dirX == x && p.dirY == y) return;
        if ((x != 0 || y != 0) && p.finger >= 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        p.dirX = x;
        p.dirY = y;
        p.held = x == 0 && y == 0 ? p.idle : Placed.bitmap(PixelArt.dpad(p.idle.getWidth(), x, y));
        pad.dpad(x, y);
    }

    private void release(Placed p) {
        p.finger = -1;
        p.knobX = p.knobY = 0;
        if (p.what.kind == Layouts.Kind.STICK) pad.stick(p.what.key, 0, 0);
        else if (p.what.kind == Layouts.Kind.DPAD) turn(p, 0, 0);
        else pad.key(p.what.key, false);
    }
}
