"""Take the roster and the Holiday Pack out of Tae's Enhanced Bruiser2D, to join them with other mods.

The mod by Tae is a Windows launcher that patches one exact data.win, byte for byte, which no longer fits once other
mods are in. So: make the author's own data.win, see which scripts differ from the clean game, and merge only those
differences into the scripts of the game with its other mods. Nothing of the mod is part of OpenBruisers.
"""
import base64
import gzip
import hashlib
import io
import json
import re
import struct
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROSTER_LOOP = "for (var i = 0; i < (global.proFighterNum - 1); i++)"
BOXERS = ("Tae_Real_Boxers_60.json", "Examples/Kimbo_Slice_Created.json", "Examples/Jake_Paul_Created.json",
          "Examples/Santa_Claus.json", "Examples/The_Grinch.json")


class RosterError(Exception):
    pass


class Pack:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)
        found = [n for n in self.zip.namelist() if n.endswith("/resources/known-build.json")]
        if len(found) != 1:
            raise RosterError("not the zip of Tae's Enhanced Bruiser2D: %s" % path)
        self.root = found[0][:-len("known-build.json")]
        self.build = self.json("known-build.json")
        self.version = self.text("mod-version.txt").strip()

    def text(self, name):
        return self.zip.read(self.root + name).decode("utf-8-sig")

    def json(self, name):
        return json.loads(self.text(name))

    def names(self):
        return {r["original"]: r["gameName"] for r in self.json("roster-names.json")}

    def boxers(self):
        out = []
        for name in BOXERS:
            made = self.json(name)
            out += made if isinstance(made, list) else [made]
        return out

    def apply(self, data):
        """The author's data.win with roster and Holiday Pack, from the clean one. Checked by the author's sums."""
        def check(data, name):
            if hashlib.sha256(data).hexdigest().upper() != self.build[name]:
                raise RosterError("the roster mod does not fit this data.win (%s)" % name)

        check(data, "originalSHA256")
        data = bytearray(data)
        for p in self.build["patches"]:
            new = base64.b64decode(p["bytes"])
            data[p["offset"]:p["offset"] + len(new)] = new
        check(data, "patchedSHA256")
        z = gzip.GzipFile(fileobj=io.BytesIO(base64.b64decode(self.text("HolidayPack.txt"))))

        def number():
            return struct.unpack("<i", z.read(4))[0]

        for _ in range(3):  # its name and two sums, checked here by the sums in known-build.json
            size = shift = 0
            while True:
                byte = z.read(1)[0]
                size |= (byte & 127) << shift
                shift += 7
                if byte < 128:
                    break
            z.read(size)
        number()
        out = bytearray()
        while True:
            op = z.read(1)[0]
            if op == 2:
                break
            if op == 0:
                out += z.read(number())
            else:
                at = number()
                out += data[at:at + number()]
        check(out, "holidayPatchedSHA256")
        return out


def bracket(text):
    """Put brackets around each `a ?? b`: the tool writes scripts without them, and then reads them differently."""
    def left(i):  # start of the name, call or index that ends at i
        while i > 0:
            if text[i - 1] in ")]":
                depth = 0
                while True:
                    i -= 1
                    depth += (text[i] in ")]") - (text[i] in "([")
                    if not depth:
                        break
            elif text[i - 1].isalnum() or text[i - 1] in "_.@$#":
                i -= 1
            else:
                break
        return i

    def right(i):
        while text[i] in "-!":
            i += 1
        if text[i] == '"':
            return re.compile(r'"(?:[^"\\]|\\.)*"').match(text, i).end()
        while i < len(text):
            if text[i] in "([":
                depth = 0
                while True:
                    depth += (text[i] in "([") - (text[i] in ")]")
                    i += 1
                    if not depth:
                        break
            elif text[i].isalnum() or text[i] in "_.@$#":
                i += 1
            else:
                break
        return i

    at = text.rfind(" ?? ")
    while at >= 0:
        if text[at + 4:].lstrip().startswith("{"):  # a whole struct: nothing can follow it
            at = text.rfind(" ?? ", 0, at)
            continue
        a, b = left(at), right(at + 4)
        if a == at or b == at + 4:
            raise RosterError("cannot read: " + text[max(0, at - 60):at + 40])
        text = text[:a] + "(" + text[a:b] + ")" + text[b:]
        at = text.rfind(" ?? ", 0, at + 1)  # one further, for the new bracket
    return text


def readable(name, text):
    """A script as the tool can read it back."""
    if name == "gml_GlobalScript_Callouts":  # `then` is a word of the language; only this script uses the field
        text = re.sub(r"(\bsceneFadeDown\.|\n\s+)then(;|:)", r"\1thenDo\2", text)
    return bracket(text)


def merge_text(base, theirs, ours):
    with tempfile.TemporaryDirectory() as tmp:
        paths = []
        for name, text in (("ours", ours), ("base", base), ("theirs", theirs)):
            paths.append(Path(tmp, name))
            paths[-1].write_text(text, encoding="utf-8", newline="\n")
        done = subprocess.run(["git", "merge-file", "-p", "-q", *map(str, paths)], capture_output=True)
    return done.returncode, done.stdout.decode("utf-8")


def career_look(base, theirs, ours):
    """Four pictures on the career screen are drawn by the mod's own functions, which take the same arguments."""
    for picture, function in (("faceSpriteIdle", "tae_char_face"), ("tattooSpriteIdle", "tae_char_tattoo"),
                              ("faceSpriteJab", "tae_char_face_jab"), ("tattooSpriteJab", "tae_char_tattoo_jab")):
        ours, n = re.subn(r"draw_sprite_ext\(((?:ModsTattooSprite\()?global\.%s\[global\.fighterPlayer\.)" % picture,
                          function + r"(\1", ours)
        base = re.sub(r"draw_sprite_ext\((global\.%s\[global\.fighterPlayer\.)" % picture, function + r"(\1", base)
        if n != 1 or function not in theirs:
            raise RosterError("the career screen has changed (%s)" % picture)
    # What is left of the difference in these lines is only how white is written.
    return base, "\n".join(l.replace("16777215", "c_white") if "tae_char_" in l else l for l in theirs.split("\n")), ours


def quick_look(base, theirs, ours):
    """Santa and the Grinch on the quick fight screen: after the hair, at the size that the other mods give a boxer."""
    lines = []
    for line in ours.split("\n"):
        lines.append(line)
        m = re.match(r"(\s*)draw_sprite_ext\(global\.hairSpriteIdle\[global\.existingFighter\[(global\.quickPlayer[12])\]"
                     r"\.hairStyle\], timer, (\(global\.GUIWidth \* 0\.[27]5\) [-+] xoff1), (.*), 0, global\.hairCol", line)
        if m:
            lines.append("%stae_stand_look(global.existingFighter[%s], %s, %s, timer);" % m.groups())
    if len(lines) != ours.count("\n") + 3:
        raise RosterError("the quick fight screen has changed")
    kept = [l for l in theirs.split("\n") if "tae_stand_look" not in l]
    return base, "\n".join(kept), "\n".join(lines)


def default_roster(base, theirs, ours):
    """A new career's opponents are the 60 real boxers. The mod wrote this over the loop's own code, unreadably."""
    order = re.search(r"var first = array_get\((\[[0-9, ]+\]), i\);", theirs)
    colour = re.search(r"global\.skinCol\[6\] = .*;", theirs)
    if not order or not colour or ours.count(ROSTER_LOOP) != 1 or "global.skinCol[6]" in ours:
        raise RosterError("the start of the game has changed")
    head, tail = ours.split(ROSTER_LOOP)
    at = "    global.rosterFighterBootsCol[i] ="
    if tail.count(at) != 1 or head.count("global.skinColCount = array_length(global.skinCol);") != 1:
        raise RosterError("the start of the game has changed")
    count = "global.skinColCount = array_length(global.skinCol);"
    head = head.replace(count, colour.group() + "\n" + count)
    tail = tail.replace(at, """    var _real = %s;
    if (i < array_length(_real))
    {
        global.rosterFighter[i] = variable_clone(global.existingFighter[_real[i]]);
        global.rosterFighter[i].ranking = i;
        global.rosterFighter[i].rankingBK = i;
    }
%s""" % (order.group(1), at))
    return base, base, head + ROSTER_LOOP + tail


SPECIAL = {"gml_Object_oCareer_Draw_0": career_look, "gml_Object_oQuickGame_Draw_0": quick_look,
           "gml_Object_oGame_Create_0": default_roster}


def merge(base_dir, theirs_dir, ours_dir, out_dir, names):
    """Write the merged scripts and the names to out_dir. Returns the names of the scripts."""
    back = {new: old for old, new in names.items()}
    out_dir.mkdir()
    done = []
    for path in sorted(theirs_dir.glob("*.gml")):
        theirs = re.sub(r'"((?:[^"\\]|\\.)*)"', lambda m: '"%s"' % back.get(m[1], m[1]), path.read_text(encoding="utf-8"))
        base = base_dir / path.name
        if base.is_file():
            base = base.read_text(encoding="utf-8")
            if base == theirs:
                continue
            ours = (ours_dir / path.name).read_text(encoding="utf-8")
            if path.stem in SPECIAL:
                base, theirs, ours = SPECIAL[path.stem](base, theirs, ours)
            conflicts, theirs = merge_text(base, theirs, ours)
            if conflicts:
                raise RosterError("the roster mod and another mod change the same lines of " + path.stem)
        elif (ours_dir / path.name).exists():
            raise RosterError("two mods have a script named " + path.stem)
        (out_dir / path.name).write_text(readable(path.stem, theirs), encoding="utf-8", newline="\n")
        done.append(path.stem)
    (out_dir / "names.tsv").write_text("".join("%s\t%s\n" % i for i in names.items()), encoding="utf-8", newline="\n")
    return done


def label(texts, version):
    """Name the mod beside the version number in the main menu, as its launcher does."""
    raw = texts.read_bytes().decode("utf-8")
    line = re.search(r"^UI_Menu_Version\t[^\r\n]*", raw, re.M)
    if not line:
        raise RosterError("the menu's version text is missing")
    key, comment, *cells = line.group().split("\t")
    new = "\t".join([key, comment] + [c + " | Tae's Enhanced Bruiser2D v" + version if c.strip() else c for c in cells])
    texts.write_bytes((raw[:line.start()] + new + raw[line.end():]).encode("utf-8"))
