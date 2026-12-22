#!/usr/bin/env python3
"""Inspect this release and optionally compare every packaged file with a clean rebuild."""
import hashlib
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
import zipfile

if len(sys.argv) not in (2, 3):
    sys.exit("Usage: python3 verify.py signed.apk [rebuilt-unsigned.apk]")

root = Path(__file__).resolve().parent
apk = Path(sys.argv[1]).resolve()
bt = Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0"
package = "Lio/github/callmebakugo/leaftranslate/"
fingerprint = "48a218842f9611e7238fd200d39dfa05549cea8b0f847daf3ed7db204e1ffb45"


def require(test, reason):
    if not test:
        sys.exit("Check failed: " + reason)


def run(name, *args):
    return subprocess.check_output([str(bt / name), *args, str(apk)], text=True)


sign = run("apksigner", "verify", "--print-certs", "--verbose")
require("Number of signers: 1" in sign and "certificate SHA-256 digest: " + fingerprint in sign,
        "unexpected signer")
require("Verified using v3 scheme (APK Signature Scheme v3): true" in sign, "signature scheme")
run("zipalign", "-c", "4")
manifest = run("aapt2", "dump", "xmltree", "--file", "AndroidManifest.xml")
permissions = re.findall(r'Raw: "(android\.permission\.[^"]+)"', manifest)
require(permissions == ["android.permission.INTERNET"], "permission set")
for flag in ("allowBackup", "debuggable", "usesCleartextTraffic", "fullBackupContent"):
    require(re.search(":" + flag + r"\(.*?\)=false", manifest), flag)
require(re.findall(r"E: (activity|service|provider|receiver|activity-alias) ", manifest) == ["activity"],
        "component list")
print("Verified signer, alignment, component, backup, debugging and cleartext flags.")
print("Permissions", permissions)

expected = {"AndroidManifest.xml", "resources.arsc", "classes.dex", "res/raw/translation.js",
            "res/mipmap-anydpi-v26/leaf.xml", "res/mipmap-anydpi-v33/leaf.xml",
            "res/xml/network.xml", "res/xml/no_backup.xml"}
expected.update("res/drawable/" + name + ".xml" for name in ("mark", "more", "refresh", "speak", "stop"))
with zipfile.ZipFile(apk) as z:
    require(len(z.namelist()) == len(expected) and set(z.namelist()) == expected, "unexpected files")
    require(z.read("res/raw/translation.js") == (root / "res/raw/translation.js").read_bytes(),
            "readback script differs from source")
    data = z.read("classes.dex")
    if len(sys.argv) == 3:
        with zipfile.ZipFile(sys.argv[2]) as rebuilt:
            require(sorted(z.namelist()) == sorted(rebuilt.namelist()), "different ZIP entries")
            for name in z.namelist():
                require(z.read(name) == rebuilt.read(name), "different payload " + name)
        print("Every signed payload entry matches the rebuild.")


# Read DEX string_ids, type_ids, method_ids and class_defs. Names checked here are ASCII.
def indexes(offset, width):
    count, pos = struct.unpack_from("<II", data, offset)
    return [struct.unpack_from("<I", data, pos + i * width)[0] for i in range(count)]


def string(pos):
    while data[pos] & 128:  # Skip unsigned LEB128 UTF-16 length
        pos += 1
    return data[pos + 1:data.index(b'\0', pos + 1)].decode(errors="replace")


strings = [string(i) for i in indexes(56, 4)]
types = [strings[i] for i in indexes(64, 4)]
classes = [types[i] for i in indexes(96, 32)]
require(all(c.startswith(package) for c in classes), "foreign class")
for t in types:
    desc = t.lstrip("[")
    if desc.startswith("L"):
        require(desc.startswith((package, "Landroid/", "Ljava/", "Ldalvik/annotation/", "Lorg/json/")),
                "unexpected reference " + desc)
methods, offset = struct.unpack_from("<II", data, 88)
names = {strings[struct.unpack_from("<I", data, offset + 8*i + 4)[0]] for i in range(methods)}
for name in ("addJavascriptInterface", "loadLibrary", "loadDex", "getDeviceId", "getAccounts",
             "getPrimaryClip", "getCookie", "requestPermissions", "getLastKnownLocation", "exec"):
    require(name not in names, "unexpected call " + name)
require("evaluateJavascript" in names and "speak" in names, "missing readback")
require([s for s in strings if "://" in s] == ["https://translate.proton.me/"], "unexpected URL")
print(len(classes), "app classes,", len(types), "DEX types,", methods, "method references")
print("Hosts", ", ".join(s for s in strings if s.endswith(".proton.me")))
print("APK SHA-256", hashlib.sha256(apk.read_bytes()).hexdigest())
print("Signing certificate SHA-256", fingerprint)
