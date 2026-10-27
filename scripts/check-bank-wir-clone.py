"""Check the built clone with Android's independent APK inspector."""
import re
import subprocess
import sys
from pathlib import Path
from zipfile import ZipFile

aapt, clone_name = sys.argv[1:]
clone = Path(clone_name)
original = Path("extracted-apks/bank-wir/base.apk")
package = "ch.wir.ebanking.morphetest"


def dump(apk, kind, *args):
    return subprocess.check_output([aapt, "dump", kind, str(apk), *args], text=True)


original_manifest = dump(original, "xmltree", "AndroidManifest.xml")
manifest = dump(clone, "xmltree", "AndroidManifest.xml")
badging = dump(clone, "badging")
assert f"package: name='{package}'" in badging, "Clone package not changed"
assert "application-label:'Bank WIR Test'" in badging, "Clone label not changed"
assert "requiredSplitTypes" not in manifest, "Standalone clone still requires config splits"
assert "isSplitRequired" not in manifest or "isSplitRequired(0x01010591)=(type 0x12)0x0" in manifest
authorities_pattern = r'android:authorities\([^)]*\)="([^"]+)"'
before = set(re.findall(authorities_pattern, original_manifest))
after = set(re.findall(authorities_pattern, manifest))
assert before and len(before) == len(after), "Provider count changed"
assert not before & after, "Provider authorities collide with original"
assert after == {name.replace("ch.wir.ebanking.", package + ".", 1) for name in before}
permission = "DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
assert f'"ch.wir.ebanking.{permission}"' not in manifest
assert manifest.count(f'"{package}.{permission}"') == 4, "Private permission not renamed consistently"
assert f"name={package}\n" in dump(clone, "resources"), "Resource namespace not renamed"

with ZipFile(clone) as output:
    for source in Path("extracted-apks/bank-wir").glob("*.apk"):
        with ZipFile(source) as apk:
            for name in apk.namelist():
                if name.startswith(("assets/", "lib/")) and not name.endswith("/"):
                    assert apk.read(name) == output.read(name), f"Missing or altered asset/library: {name}"
    assert any(b"EncryptedTotpExport" in output.read(name)
               for name in output.namelist() if name.endswith(".dex")), "Export code missing"

print("Verified clone package, label, provider isolation, permission, resources, merged assets/libraries and export code.")
