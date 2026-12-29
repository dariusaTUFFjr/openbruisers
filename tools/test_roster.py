import tempfile
import unittest
from pathlib import Path

import roster

LOOP = "global.skinColCount = array_length(global.skinCol);\n%s\n{\n    make();\n    global.rosterFighterBootsCol[i] = 1;\n}\n" % roster.ROSTER_LOOP
QUICK = "\n".join(
    "    draw_sprite_ext(global.hairSpriteIdle[global.existingFighter[global.quickPlayer%d].hairStyle], timer, "
    "(global.GUIWidth * 0.%d5) %s xoff1, 90, %s, 0, global.hairCol[1], 1);" % p for p in ((1, 2, "-", "%s"), (2, 7, "+", "%s"))) + "\n"


class RosterTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.dir = Path(tmp.name)

    def merge(self, base, theirs, ours, names=None):
        for folder, files in (("base", base), ("theirs", theirs), ("ours", ours)):
            (self.dir / folder).mkdir()
            for name, text in files.items():
                (self.dir / folder / (name + ".gml")).write_text(text, encoding="utf-8")
        out = self.dir / "out"
        done = roster.merge(self.dir / "base", self.dir / "theirs", self.dir / "ours", out, names or {})
        return {n: (out / (n + ".gml")).read_text(encoding="utf-8") for n in done}

    def test_both_changes_are_kept(self):
        made = self.merge({"a": "1\n2\n3\n4\n5\n", "same": "x"}, {"a": "1\n2\n3\n4\nT\n", "same": "x", "new": "n"},
                          {"a": "U\n2\n3\n4\n5\n", "same": "y"})
        self.assertEqual({"a": "U\n2\n3\n4\nT\n", "new": "n"}, made)

    def test_names_alone_are_no_change_of_a_script(self):
        self.assertEqual({}, self.merge({"a": 'f("Old Name");'}, {"a": 'f("New Name");'}, {"a": 'g("Old Name");'},
                                        {"Old Name": "New Name"}))
        self.assertEqual("Old Name\tNew Name\n", (self.dir / "out" / "names.tsv").read_text(encoding="utf-8"))

    def test_same_lines_are_refused(self):
        with self.assertRaisesRegex(roster.RosterError, "same lines of a"):
            self.merge({"a": "1\n"}, {"a": "2\n"}, {"a": "3\n"})

    def test_same_new_script_is_refused(self):
        with self.assertRaisesRegex(roster.RosterError, "named a"):
            self.merge({}, {"a": "2\n"}, {"a": "3\n"})

    def test_quick_fight_uses_the_size_of_the_other_mod(self):
        _, _, ours = roster.quick_look("", "", QUICK % ("big(1), big(2)", "big(3), big(4)"))
        self.assertIn("tae_stand_look(global.existingFighter[global.quickPlayer1], (global.GUIWidth * 0.25) - xoff1, 90, "
                      "big(1), big(2), timer);", ours)
        self.assertEqual(2, ours.count("tae_stand_look"))
        with self.assertRaises(roster.RosterError):
            roster.quick_look("", "", "nothing")

    def test_default_roster(self):
        theirs = "global.skinCol[6] = green;\nvar first = array_get([17, 14], i);"
        _, _, ours = roster.default_roster("", theirs, LOOP)
        self.assertLess(ours.index("make();"), ours.index("_real = [17, 14];"))
        self.assertLess(ours.index("_real = [17, 14];"), ours.index("rosterFighterBootsCol"))
        self.assertLess(ours.index("green"), ours.index("skinColCount"))
        for bad in ("", LOOP.replace("BootsCol", "X")):
            with self.assertRaises(roster.RosterError):
                roster.default_roster("", theirs, bad)

    def test_brackets(self):
        for text, want in (("if (f(a, g(b)) ?? false && c)", "if ((f(a, g(b)) ?? false) && c)"),
                           ("a == x.y[1] ?? -1;", "a == (x.y[1] ?? -1);"),
                           ("p ?? q ?? 0", "(p ?? (q ?? 0))"),
                           ("f(a ?? 1) ?? !g(2)", "(f((a ?? 1)) ?? !g(2))"),
                           ('x ?? "a) b" + 1', '(x ?? "a) b") + 1'),
                           ("a = b ?? 0 + b ?? \n{\n};", "a = (b ?? 0) + b ?? \n{\n};"),
                           ("no", "no")):
            self.assertEqual(want, roster.bracket(text))

    def test_label(self):
        texts = self.dir / "loc.tsv"
        texts.write_bytes("Keys\t$D\tEnglish\tX\r\nUI_Menu_Version\tnote\tver. 1\t\r\nB\tb\tc\td\r\n".encode())
        roster.label(texts, "9")
        self.assertEqual(b"Keys\t$D\tEnglish\tX\r\nUI_Menu_Version\tnote\tver. 1 | Tae's Enhanced Bruiser2D v9\t\r\nB\tb\tc\td\r\n",
                         texts.read_bytes())


if __name__ == "__main__":
    unittest.main()
