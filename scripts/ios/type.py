"""Replaces the focused field's content on the iOS simulator. The text is
pasted (simulator pasteboard + Cmd+V), so accents and symbols survive and iOS
autocorrect cannot change it. Usage: python3 scripts/ios/type.py "text" """
import os, subprocess, sys, unicodedata

UDID, t = os.environ["UDID"], sys.argv[1]


def axe(*a):
    return subprocess.run(["axe", *a, "--udid", UDID], capture_output=True, text=True)


# Clears the field with keys that sit in the same place on every keyboard layout. Cmd+A is not
# one: on a French (AZERTY) simulator the key in the "A" place is Q, so it arrived as Cmd+Q and
# put the app on the home screen. Cmd+Down goes to the end of the text, then Backspace empties it.
axe("key-combo", "--modifiers", "227", "--key", "81")  # Cmd+Down arrow
axe("key-sequence", "--keycodes", ",".join(["42"] * 120), "--delay", "0.01")
paste = subprocess.run(["xcrun", "simctl", "pbcopy", UDID], input=t, text=True, capture_output=True)
r = axe("key-combo", "--modifiers", "227", "--key", "25") if paste.returncode == 0 else paste  # Cmd+V (V is in the same place on QWERTY, AZERTY and QWERTZ)
if r.returncode:  # fallback: key by key, US layout, no accents
    r = axe("type", unicodedata.normalize("NFKD", t).encode("ascii", "ignore").decode())
print("failed: " + (r.stderr or r.stdout)[-300:] if r.returncode else "typed: check it on the next screenshot")
