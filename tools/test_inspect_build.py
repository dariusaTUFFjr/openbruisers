import struct
import tempfile
import unittest
from pathlib import Path

import inspect_build as ib

APRIL_16 = 1744822638


def make_game(folder, name=ib.GAME_NAME, code=3, extensions=0, bytecode=17, stamp=APRIL_16):
    text = name.encode()
    gen8 = bytearray(104)
    gen8[1] = bytecode
    struct.pack_into("<I", gen8, 100, 8 + 8 + 104 + 8 + 4)  # the text in STRG, after its length
    body = b""
    for tag, data in ((b"GEN8", bytes(gen8)), (b"STRG", struct.pack("<I", len(text)) + text),
                      (b"EXTN", struct.pack("<I", extensions)), (b"CODE", struct.pack("<I", code) if code else b"")):
        body += tag + struct.pack("<I", len(data)) + data
    Path(folder, "data.win").write_bytes(b"FORM" + struct.pack("<I", len(body)) + body)
    exe = bytearray(256)
    exe[:2] = b"MZ"
    struct.pack_into("<I", exe, 60, 128)
    exe[128:132] = b"PE\0\0"
    struct.pack_into("<I", exe, 136, stamp)
    Path(folder, "game.exe").write_bytes(exe)


class InspectTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.dir = Path(tmp.name)

    def problems(self, **changes):
        make_game(self.dir, **changes)
        return " ".join(ib.inspect(self.dir)["problems"])

    def test_known_build(self):
        self.assertEqual("", self.problems())
        self.assertEqual("2024.13.1.242", ib.inspect(self.dir)["runtime"])

    def test_problems_are_named(self):
        self.assertIn("another game", self.problems(name="Chess"))
        self.assertIn("YYC", self.problems(code=0))
        self.assertIn("bytecode version 16", self.problems(bytecode=16))
        self.assertIn("2 native extensions", self.problems(extensions=2))
        self.assertIn("not known", self.problems(stamp=0))

    def test_missing_cut_or_foreign_file(self):
        with self.assertRaisesRegex(ib.BadBuild, "no data.win"):
            ib.inspect(self.dir)
        make_game(self.dir)
        data = self.dir / "data.win"
        whole = data.read_bytes()
        data.write_bytes(whole[:-5])
        with self.assertRaisesRegex(ib.BadBuild, "cut short"):
            ib.inspect(self.dir)
        data.write_bytes(b"RIFF" + whole[4:])
        with self.assertRaisesRegex(ib.BadBuild, "not a GameMaker"):
            ib.inspect(self.dir)


if __name__ == "__main__":
    unittest.main()
