package org.openbruisers.play;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Run by tools/test_android.py. The width is the phone's, in dp: 20:9 and the narrowest 16:9. */
public final class LayoutsTest {
    private static final String ALL = " accept cancel action special start buttonL1 buttonR1 buttonL2 buttonR2 analogLPush analogRPush";

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static List<Layouts.Control> of(String line) {
        return Layouts.of(Layouts.State.parse(line));
    }

    private static String labels(String line) {
        StringBuilder s = new StringBuilder();
        for (Layouts.Control c : of(line)) s.append(c.kind == Layouts.Kind.DPAD ? "+" : c.label).append(' ');
        return s.toString().trim();
    }

    private static void parts(String line) {
        float[][] screens = {{800, 360}, {640, 360}};
        List<Layouts.Control> all = of(line);
        Set<Integer> keys = new HashSet<>();
        for (Layouts.Control c : all) {
            boolean button = c.kind == Layouts.Kind.ROUND || c.kind == Layouts.Kind.PILL;
            check(!button || keys.add(c.key), line + ": two buttons for one key");
            check(PixelArt.canWrite(c.label) && PixelArt.canWrite(c.caption), "no letters for " + c.label + c.caption);
            for (float[] s : screens) {
                float x = c.right ? s[0] - c.x : c.x, y = c.y >= 0 ? s[1] - c.y : -c.y;
                check(x >= c.rx && x <= s[0] - c.rx && y >= c.ry && y <= s[1] - c.ry, line + ": " + c.label + " is cut off");
                for (Layouts.Control o : all) {
                    if (o == c) continue;
                    double dx = Math.abs(x - (o.right ? s[0] - o.x : o.x)), dy = Math.abs(y - (o.y >= 0 ? s[1] - o.y : -o.y));
                    boolean round = c.kind != Layouts.Kind.PILL && o.kind != Layouts.Kind.PILL;
                    check(round ? Math.hypot(dx, dy) >= c.rx + o.rx : dx >= c.rx + o.rx || dy >= c.ry + o.ry,
                            line + ": " + c.label + " " + c.caption + " overlaps " + o.label + " " + o.caption);
                }
            }
        }
    }

    public static void main(String[] args) {
        check(Layouts.State.parse(" FIGHT 0\n").mode == Layouts.Mode.FIGHT, "spaces and case");
        check(Layouts.State.parse("no such thing").mode == Layouts.Mode.MENU, "unknown");
        check(Layouts.State.parse(null).mode == Layouts.Mode.MENU, "null");
        check(of("none 4 accept").isEmpty(), "nothing when nothing is needed");
        check(labels("start 4").equals("START"), "the opening films need start only");
        check(labels("menu 4 accept").equals("+ A"), "the main menu asks for A");
        check(labels("menu 4").equals("+ A B"), "a silent menu can be used");
        check(labels("menu 4 accept cancel buttonL1 buttonR1").equals("+ A B LB RB"), "tabs");
        check(labels("punch 0").equals("X A START") && labels("punch 4").equals("X Y START"), "the straight's button");
        check(PixelArt.fontIsWhole(), "a letter has too few pixels");
        for (Layouts.Mode m : Layouts.Mode.values()) {
            for (String scheme : new String[] {" 0", " 4", " 5"}) {
                parts(m + scheme);
                parts(m + scheme + ALL);
            }
        }
        Layouts.State edit = Layouts.State.parse("menu 4 accept edit3");
        check(edit.edits() == 3 && Layouts.State.parse("menu 4").edits() == 0, "the editor's word");
        for (Layouts.Mode m : Layouts.Mode.values()) {
            Set<String> ids = new HashSet<>();
            for (Layouts.Control c : Layouts.of(Layouts.State.full(m))) check(ids.add(c.id()), m + ": two controls named " + c.id());
        }
        check(labels("fight 4").contains("L3") && labels("fight 4").contains("R3"), "both stick buttons");
        Layouts.Control rb = null;
        for (Layouts.Control c : of("fight 4")) if (c.id().equals("RB")) rb = c;
        Custom own = Custom.parse("");
        check(Math.abs(own.of(rb, 800, 360, 1).x - (800 - rb.x) / 800) < .001, "the usual place");
        own.put(rb, .5f, .25f, 9);
        Custom.Spot back = Custom.parse(own.text() + "junk;A=1,x,2;B=1").of(rb, 800, 360, 1);
        check(Math.abs(back.x - .5f) < .001 && Math.abs(back.y - .25f) < .001 && back.size == Custom.BIGGEST, "kept, and not too big");
        own.put(rb, 1, 1, 1);
        check(own.of(rb, 800, 360, 1).x * 800 + rb.rx <= 800.01, "whole on the screen");
        own.clear();
        check(own.text().isEmpty(), "reset");
        for (String word : "FIGHTS MENUS CORNER BREAK DIALOGS PUNCH BAGS SKIP ROPE WALKING SODA LINE INTROS PREV NEXT SMALLER BIGGER OPACITY 0123456789% RESET DONE DRAG THE BUTTONS".split(" "))
            check(PixelArt.canWrite(word), "no letters for " + word);
        String error = "ERROR in action number 1\nof Create Event for object oInit:\n\n##########\nat gml_Script_x\n____________";
        check(Words.isError(error) && !Words.isError("Delete this save?"), "errors are told apart");
        check(Words.tidy(error).equals("ERROR in action number 1\nof Create Event for object oInit:\nat gml_Script_x"), "rulers are left out");
        System.out.println("OK");
    }
}
