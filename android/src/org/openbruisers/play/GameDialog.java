package org.openbruisers.play;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Every message of the app and the engine, in the game's style. It has the part of AlertDialog's face that GameMaker's
 * Java code uses; tools/build_app.py puts it in AlertDialog's place.
 */
public final class GameDialog extends Dialog {
    private static final int TEXT = 0xFFE9E4DA, DIM = 0xFFA7A29A, DETAILS = 0xFF000000;

    private final float dp;
    private final int cell;

    private GameDialog(Context context) {
        super(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dp = context.getResources().getDisplayMetrics().density;
        cell = Math.max(2, Math.round(1.7f * dp));
    }

    public static final class Builder {
        private final Context context;
        private CharSequence title, message, details, yes, no;
        private OnClickListener onYes, onNo;
        private View view;
        private boolean cancelable = true;

        public Builder(Context context) { this.context = context; }

        public Builder setTitle(CharSequence t) { title = t; return this; }
        public Builder setTitle(int id) { return setTitle(context.getText(id)); }
        public Builder setMessage(CharSequence m) { message = m; return this; }
        public Builder setMessage(int id) { return setMessage(context.getText(id)); }
        public Builder setDetails(CharSequence d) { details = d; return this; }
        public Builder setIcon(int id) { return this; }
        public Builder setView(View v) { view = v; return this; }
        public Builder setCancelable(boolean c) { cancelable = c; return this; }
        public Builder setPositiveButton(CharSequence t, OnClickListener l) { yes = t; onYes = l; return this; }
        public Builder setPositiveButton(int id, OnClickListener l) { return setPositiveButton(context.getText(id), l); }
        public Builder setNegativeButton(CharSequence t, OnClickListener l) { no = t; onNo = l; return this; }
        public Builder setNegativeButton(int id, OnClickListener l) { return setNegativeButton(context.getText(id), l); }

        public GameDialog create() {
            if (message != null && details == null && Words.isError(message.toString())) {
                title = "THE GAME HIT AN ERROR";
                details = Words.tidy(message.toString());
                message = "One of the game's scripts failed, so it has to close. Start it again to go on. "
                        + "If this keeps coming back, copy the details and send them along.";
                yes = "CLOSE";
            }
            GameDialog d = new GameDialog(context);
            d.setCancelable(cancelable);
            d.fill(this);
            return d;
        }
    }

    private int px(float value) { return Math.round(value * dp); }

    private void fill(Builder b) {
        Context context = getContext();
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(new Frame(cell));
        panel.setPadding(4 * cell, 4 * cell, 4 * cell, 4 * cell);

        PixelView bar = new PixelView(context, cell);
        bar.title(b.title == null ? "BRUISERS" : b.title.toString());
        panel.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 13 * cell));

        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(px(14), px(12), px(14), px(4));
        if (b.message != null) body.addView(words(b.message, 15, TEXT));
        if (b.details != null) {
            TextView details = words(b.details, 12, DIM);
            details.setTypeface(Typeface.MONOSPACE);
            details.setBackgroundColor(DETAILS);
            details.setPadding(px(10), px(8), px(10), px(8));
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            at.topMargin = px(10);
            body.addView(details, at);
        }
        if (b.view != null) {
            if (b.view instanceof EditText) {
                EditText input = (EditText) b.view;
                input.setTextColor(TEXT);
                input.setBackgroundColor(DETAILS);
                input.setPadding(px(10), px(8), px(10), px(8));
                input.setSingleLine(true);
                input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                        | android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            }
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            at.topMargin = px(10);
            body.addView(b.view, at);
        }
        ScrollView scroll = new ScrollView(context);
        scroll.addView(body);
        panel.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, px(8), 0, px(4));
        if (b.details != null) {
            PixelView copy = button(row, "COPY DETAILS", PixelArt.CAPTION);
            copy.setOnClickListener(v -> {
                context.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("OpenBruisers", b.details));
                copy.button("COPIED!", Layouts.GREEN);
            });
        }
        if (b.no != null) button(row, b.no.toString(), Layouts.RED).setOnClickListener(v -> answer(b.onNo, BUTTON_NEGATIVE));
        button(row, b.yes == null ? "OK" : b.yes.toString(), Layouts.GREEN).setOnClickListener(v -> answer(b.onYes, BUTTON_POSITIVE));
        panel.addView(row);

        // The panel is as high as its text, up to the screen's height.
        LinearLayout middle = new LinearLayout(context);
        middle.setGravity(Gravity.CENTER);
        DisplayMetrics m = context.getResources().getDisplayMetrics();
        middle.setPadding(0, px(12), 0, px(12));
        middle.addView(panel, new LinearLayout.LayoutParams(Math.min(px(520), Math.round(m.widthPixels * .9f)), ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(middle);

        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(0xB0000000));
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private void answer(DialogInterface.OnClickListener listener, int which) {
        if (listener != null) listener.onClick(this, which);
        dismiss();
    }

    private TextView words(CharSequence text, int size, int color) {
        TextView v = new TextView(getContext());
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.15f);
        return v;
    }

    private PixelView button(LinearLayout row, String text, int color) {
        PixelView v = new PixelView(getContext(), cell);
        v.button(text, color);
        v.setContentDescription(text);
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.leftMargin = at.rightMargin = px(6);
        row.addView(v, at);
        return v;
    }

    /** A black panel with the grey rim of the game's boxes. */
    private static final class Frame extends ColorDrawable {
        private final int cell;
        private final Paint paint = new Paint();

        Frame(int cell) { this.cell = cell; }

        @Override public void draw(Canvas canvas) {
            int[] rims = {PixelArt.OUTLINE, PixelArt.RIM, PixelArt.EDGE, 0xFF101013};
            Rect r = new Rect(getBounds());
            for (int color : rims) {
                paint.setColor(color);
                canvas.drawRect(r, paint);
                r.inset(cell, cell);
            }
        }
    }

    /** Shows pixel art: the title bar, or a button. */
    private static final class PixelView extends View {
        private final int cell;
        private final Paint paint = new Paint();
        private final Rect box = new Rect();
        private Bitmap idle, held;
        private String title;

        PixelView(Context context, int cell) {
            super(context);
            this.cell = cell;
            paint.setFilterBitmap(false);
        }

        void title(String text) {
            title = text.toUpperCase(java.util.Locale.ROOT);
        }

        void button(String text, int color) {
            String up = text.toUpperCase(java.util.Locale.ROOT);
            int w = Math.max(44, PixelArt.textWidth(up, 1) + 18);
            idle = bitmap(PixelArt.button(false, up, "", color, w, 18, false));
            held = bitmap(PixelArt.button(false, up, "", color, w, 18, true));
            requestLayout();
            invalidate();
        }

        private static Bitmap bitmap(PixelArt a) {
            return Bitmap.createBitmap(a.px, a.w, a.h, Bitmap.Config.ARGB_8888);
        }

        @Override protected void onMeasure(int w, int h) {
            if (idle == null) super.onMeasure(w, h);
            else setMeasuredDimension(idle.getWidth() * cell, idle.getHeight() * cell);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (title != null) idle = bitmap(PixelArt.bar(title, Math.max(1, w / cell), Math.max(1, h / cell)));
        }

        @Override protected void onDraw(Canvas canvas) {
            box.set(0, 0, getWidth(), getHeight());
            if (idle != null) canvas.drawBitmap(isPressed() && held != null ? held : idle, null, box, paint);
        }

        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }
    }
}
