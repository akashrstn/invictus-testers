"""scripts/ios/type.py: what it sends to the simulator. It must not use a letter shortcut to
clear the field: on a French (AZERTY) simulator the key in the "A" place is Q, so Cmd+A arrived
as Cmd+Q and put the app on the home screen (run of 5 Dec 2026, persona clara, fr-FR)."""
import os
import stat
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# USB HID key codes: letters move between layouts, these do not.
LETTERS = set(range(4, 30))
CMD = "227"
V = "25"   # the same key on QWERTY, AZERTY and QWERTZ


def run_type(text, paste_ok=True):
    with tempfile.TemporaryDirectory() as tmp:
        log = Path(tmp) / "calls.log"
        for name, code in (("axe", 0), ("xcrun", 0 if paste_ok else 1)):
            tool = Path(tmp) / name
            tool.write_text(f'#!/bin/sh\necho "{name} $*" >> "{log}"\nexit {code}\n', encoding="utf-8")
            tool.chmod(tool.stat().st_mode | stat.S_IEXEC)
        env = dict(os.environ, PATH=tmp + os.pathsep + os.environ["PATH"], UDID="FAKE-UDID")
        out = subprocess.run([sys.executable, str(ROOT / "scripts/ios/type.py"), text], env=env,
                             capture_output=True, text=True, stdin=subprocess.DEVNULL, timeout=60)
        calls = [line.split() for line in log.read_text(encoding="utf-8").splitlines()]
    return out, calls


def combos(calls):
    """(modifiers, key) of every key-combo sent."""
    found = []
    for c in calls:
        if c[:2] == ["axe", "key-combo"]:
            found.append((c[c.index("--modifiers") + 1], c[c.index("--key") + 1]))
    return found


class IosType(unittest.TestCase):
    def test_no_letter_shortcut_except_paste(self):
        out, calls = run_type("gym test")
        self.assertEqual(out.returncode, 0, out.stderr)
        for mods, key in combos(calls):
            if int(key) in LETTERS:
                self.assertEqual((mods, key), (CMD, V), f"a letter shortcut other than paste: {mods}+{key}")

    def test_clears_the_field_then_pastes(self):
        out, calls = run_type("héllo")
        kinds = [c[1] for c in calls if c[0] == "axe"]
        self.assertIn("key-sequence", kinds, "backspaces clear the field")
        seq = next(c for c in calls if c[:2] == ["axe", "key-sequence"])
        codes = seq[seq.index("--keycodes") + 1].split(",")
        self.assertEqual(set(codes), {"42"})
        self.assertGreaterEqual(len(codes), 60)
        self.assertTrue(any(c[:3] == ["xcrun", "simctl", "pbcopy"] for c in calls))
        self.assertEqual(combos(calls)[-1], (CMD, V), "paste comes last")
        # The clearing comes before the paste.
        self.assertLess(calls.index(seq), max(i for i, c in enumerate(calls) if c[:2] == ["axe", "key-combo"]))
        self.assertIn("typed", out.stdout)

    def test_falls_back_to_keys_when_the_pasteboard_fails(self):
        out, calls = run_type("abc", paste_ok=False)
        self.assertTrue(any(c[:2] == ["axe", "type"] for c in calls))


if __name__ == "__main__":
    unittest.main()
