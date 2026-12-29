import subprocess
import tempfile
import unittest
from pathlib import Path

ANDROID = Path(__file__).resolve().parent.parent / "android"
# TouchPad needs the runner; the layouts only need its key numbers.
STUB = "package org.openbruisers.play; final class TouchPad { static final int %s; }" % ", ".join(
    "%s = %d" % (n, i + 1) for i, n in enumerate("A B X Y L1 R1 L2 R2 L3 R3 START UP LEFT RIGHT".split()))


class AndroidTest(unittest.TestCase):
    def test_layouts(self):
        with tempfile.TemporaryDirectory() as tmp:
            stub = Path(tmp, "TouchPad.java")
            stub.write_text(STUB)
            subprocess.run(["javac", "-d", tmp, str(stub), *(str(ANDROID / "src/org/openbruisers/play" / (n + ".java")) for n in ("Layouts", "PixelArt", "Words", "Custom")),
                            str(ANDROID / "test/LayoutsTest.java")], check=True)
            out = subprocess.run(["java", "-cp", tmp, "org.openbruisers.play.LayoutsTest"], capture_output=True, text=True)
            self.assertEqual((0, "OK"), (out.returncode, out.stdout.strip()), out.stderr)


if __name__ == "__main__":
    unittest.main()
