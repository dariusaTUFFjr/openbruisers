package org.openbruisers.play;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Which touch controls are shown, by what the game is doing. Knows nothing of Android's views, so it can be tested. */
final class Layouts {
    enum Mode { NONE, START, MENU, FIGHT, CORNER, PUNCH, TAP, TIMING, WALK, LINE }

    enum Kind { ROUND, PILL, STICK, DPAD }

    static final int GREEN = 0xFF35B34A, RED = 0xFFE0402F, BLUE = 0xFF5B84FF, YELLOW = 0xFFFFCB2E, WHITE = 0xFFF2F2F2;

    /** What the game last said: the mode, the player's control scheme and the buttons that its prompts name. */
    static final class State {
        final Mode mode;
        final int scheme;
        final Set<String> prompts;

        State(Mode mode, int scheme, Set<String> prompts) {
            this.mode = mode; this.scheme = scheme; this.prompts = prompts;
        }

        /** The number of the "edit" word: it goes up each time the player opens the editor in the game's options. */
        int edits() {
            for (String w : prompts) if (w.matches("edit\\d+")) return Integer.parseInt(w.substring(4));
            return 0;
        }

        /** Everything a mode can show, for the editor. */
        static State full(Mode mode) {
            return parse(mode + " " + DEFAULT_SCHEME + " accept cancel action special start buttonL1 buttonR1 buttonL2"
                    + " buttonR2 analogLPush analogRPush");
        }

        /** Such as "menu 4 accept cancel". */
        static State parse(String line) {
            String[] words = line == null ? new String[0] : line.trim().split("\\s+");
            Mode mode = Mode.MENU; // anything unknown can still be left and confirmed
            int scheme = DEFAULT_SCHEME;
            if (words.length > 0) {
                for (Mode m : Mode.values()) if (m.name().equalsIgnoreCase(words[0])) mode = m;
            }
            if (words.length > 1 && words[1].matches("\\d")) scheme = Integer.parseInt(words[1]);
            Set<String> prompts = new HashSet<>();
            if (words.length > 2) prompts.addAll(Arrays.asList(words).subList(2, words.length));
            return new State(mode, scheme, prompts);
        }
    }

    /** Where a control hangs: x from the given side, y from the bottom (or the top, if negative). In dp. */
    static final class Control {
        final Kind kind;
        final String label, caption; // the name on a controller, and what it does now
        final int color, key;        // the key is the stick's number for a stick
        final boolean right;
        final float x, y, rx, ry;

        Control(Kind kind, String label, String caption, int color, int key, boolean right, float x, float y, float rx, float ry) {
            this.kind = kind; this.label = label; this.caption = caption; this.color = color; this.key = key;
            this.right = right; this.x = x; this.y = y; this.rx = rx; this.ry = ry;
        }

        /** The name under which the player's own place for it is kept. */
        String id() {
            return kind == Kind.STICK ? "stick" + key : kind == Kind.DPAD ? "dpad" : label;
        }

        /** The same picture and place, so that a finger may stay on it when the layout changes. */
        boolean same(Control o) {
            return kind == o.kind && label.equals(o.label) && caption.equals(o.caption) && right == o.right
                    && x == o.x && y == o.y && rx == o.rx;
        }
    }

    private static final int DEFAULT_SCHEME = 4;

    private Layouts() {}

    static List<Control> of(State s) {
        List<Control> c = new ArrayList<>();
        Set<String> p = s.prompts;
        boolean straightIsA = s.scheme == 0 || s.scheme == 2;
        switch (s.mode) {
            case START:
                start(c, true);
                break;
            case FIGHT: {
                boolean named = s.scheme == DEFAULT_SCHEME; // in other schemes the buttons do other things
                stick(c, 0, "", false, 84, 122, 56);
                pill(c, "LT", named ? "PLANT" : "", TouchPad.L2, false, 48, -30, 30);
                pill(c, "LB", named ? "DUCK" : "", TouchPad.L1, false, 122, -30, 30);
                round(c, "X", named ? "JAB" : "", BLUE, TouchPad.X, true, 142, 130, 28);
                round(c, "Y", named ? "CROSS" : "", YELLOW, TouchPad.Y, true, 90, 182, 28);
                round(c, "A", named ? "L HOOK" : "", GREEN, TouchPad.A, true, 90, 78, 28);
                round(c, "B", named ? "R HOOK" : "", RED, TouchPad.B, true, 38, 130, 28);
                pill(c, "RT", named ? "BLOCK" : "", TouchPad.R2, true, 48, -30, 30);
                pill(c, "RB", named ? "OVER" : "", TouchPad.R1, true, 122, -30, 30);
                stick(c, 1, "SLIP", true, 206, 48, 30);
                if (named) {
                    pill(c, "CLINCH", "", TouchPad.LEFT, false, 182, 78, 32);
                    pill(c, "PUSH", "", TouchPad.RIGHT, false, 182, 122, 32);
                    pill(c, "BUTT", "", TouchPad.UP, false, 182, 166, 32);
                } else {
                    dpad(c, "", false, 190, 84, 34);
                }
                round(c, "L3", "", WHITE, TouchPad.L3, false, 36, 34, 26);
                round(c, "R3", named ? "WIPE" : "", WHITE, TouchPad.R3, true, 36, 34, 26);
                start(c, false);
                break;
            }
            case PUNCH:
                round(c, "X", "LEFT", BLUE, TouchPad.X, false, 72, 84, 44);
                if (straightIsA) round(c, "A", "RIGHT", GREEN, TouchPad.A, true, 72, 84, 44);
                else round(c, "Y", "RIGHT", YELLOW, TouchPad.Y, true, 72, 84, 44);
                start(c, false);
                break;
            case TIMING:
                pill(c, "RB", "GO", TouchPad.R1, true, 72, 84, 50);
                start(c, false);
                break;
            case TAP:
                round(c, "A", "", GREEN, TouchPad.A, true, 60, 64, 34);
                if (p.contains("start")) start(c, false);
                break;
            case CORNER:
                stick(c, 0, "", false, 84, 122, 56);
                round(c, "X", "USE", BLUE, TouchPad.X, true, 142, 130, 28);
                round(c, "Y", "", YELLOW, TouchPad.Y, true, 90, 182, 28);
                pill(c, "LB", "", TouchPad.L1, false, 48, -30, 26);
                pill(c, "RB", "", TouchPad.R1, true, 48, -30, 26);
                start(c, false);
                break;
            case WALK:
                stick(c, 0, "", false, 84, 122, 56);
                round(c, "A", "", GREEN, TouchPad.A, true, 60, 64, 34);
                start(c, false);
                break;
            case LINE:
                stick(c, 0, "", false, 84, 122, 56);
                pill(c, "LB", "", TouchPad.L1, false, 48, -30, 30);
                pill(c, "RB", "", TouchPad.R1, true, 48, -30, 30);
                pill(c, "LT", "CAP", TouchPad.L2, true, 122, 120, 30);
                pill(c, "RT", "FILL", TouchPad.R2, true, 48, 120, 30);
                start(c, false);
                break;
            case MENU: {
                // Without prompts there is no telling, so what every menu knows stays: choose, confirm and go back.
                boolean silent = !p.contains("accept") && !p.contains("cancel");
                dpad(c, "", false, 72, 130, 56);
                if (silent || p.contains("accept")) round(c, "A", "", GREEN, TouchPad.A, true, 84, 92, 28);
                if (silent || p.contains("cancel")) round(c, "B", "", RED, TouchPad.B, true, 36, 140, 28);
                if (p.contains("action")) round(c, "X", "", BLUE, TouchPad.X, true, 132, 140, 28);
                if (p.contains("special")) round(c, "Y", "", YELLOW, TouchPad.Y, true, 84, 188, 28);
                if (p.contains("buttonL1")) pill(c, "LB", "", TouchPad.L1, false, 36, -28, 26);
                if (p.contains("buttonR1")) pill(c, "RB", "", TouchPad.R1, true, 36, -28, 26);
                if (p.contains("buttonL2")) pill(c, "LT", "", TouchPad.L2, false, 36, -70, 26);
                if (p.contains("buttonR2")) pill(c, "RT", "", TouchPad.R2, true, 36, -70, 26);
                if (p.contains("analogLPush")) round(c, "L3", "", WHITE, TouchPad.L3, false, 36, 34, 22);
                if (p.contains("analogRPush")) round(c, "R3", "", WHITE, TouchPad.R3, true, 36, 34, 22);
                if (p.contains("start")) start(c, false);
                break;
            }
            default:
        }
        return c;
    }

    /** What the phone's own Back does. It also gets the player out where the game names no button. */
    static int backKey(Mode mode) {
        return mode == Mode.MENU ? TouchPad.B : mode == Mode.TAP ? TouchPad.A : TouchPad.START;
    }

    private static void round(List<Control> c, String label, String caption, int color, int key, boolean right, float x, float y, float r) {
        c.add(new Control(Kind.ROUND, label, caption, color, key, right, x, y, r, r));
    }

    private static void pill(List<Control> c, String label, String caption, int key, boolean right, float x, float y, float rx) {
        c.add(new Control(Kind.PILL, label, caption, WHITE, key, right, x, y, rx, caption.isEmpty() ? 18 : 21));
    }

    private static void stick(List<Control> c, int stick, String caption, boolean right, float x, float y, float r) {
        c.add(new Control(Kind.STICK, "", caption, WHITE, stick, right, x, y, r, r));
    }

    private static void dpad(List<Control> c, String caption, boolean right, float x, float y, float r) {
        c.add(new Control(Kind.DPAD, "", caption, WHITE, 0, right, x, y, r, r));
    }

    private static void start(List<Control> c, boolean alone) {
        if (alone) c.add(new Control(Kind.PILL, "START", "", WHITE, TouchPad.START, true, 64, 44, 46, 20));
        else c.add(new Control(Kind.PILL, "START", "", WHITE, TouchPad.START, true, 206, -24, 36, 16));
    }
}
