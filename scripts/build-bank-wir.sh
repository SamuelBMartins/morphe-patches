#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

sdk=$(mise where android-sdk)
java_bin="$(mise where java)/bin"
android_jar="$sdk/platforms/android-36/android.jar"
build_tools="$sdk/build-tools/37.0.0"
out=build-local/bank-wir
clone=false
case "${1:-}" in
    "") ;;
    --clone) clone=true; out=build-local/bank-wir-test ;;
    *) echo "Usage: bash scripts/build-bank-wir.sh [--clone]" >&2; exit 1 ;;
esac
extension=extensions/extension/src/main/java/app/template/extension/bankwir
mkdir -p "$out/extension-classes" "$out/extension-dex" "$out/resources/extensions" "$out/patch-classes" "$out/backup-tool"

"$java_bin/javac" --release 17 -d "$out/backup-tool" \
    "$extension/BackupCrypto.java" scripts/DecryptBankWirBackup.java scripts/BankWirBackupCheck.java
"$java_bin/java" -cp "$out/backup-tool" BankWirBackupCheck
"$java_bin/jar" --create --file "$out/bank-wir-backup.jar" --main-class DecryptBankWirBackup \
    -C "$out/backup-tool" DecryptBankWirBackup.class -C "$out/backup-tool" app

"$java_bin/javac" --release 17 -classpath "$android_jar" -d "$out/extension-classes" "$extension/"*.java
"$java_bin/jar" --create --file "$out/extension.jar" -C "$out/extension-classes" .
JAVA_HOME="${java_bin%/bin}" "$build_tools/d8" --min-api 32 --lib "$android_jar" \
    --output "$out/extension-dex" "$out/extension.jar"
cp "$out/extension-dex/classes.dex" "$out/resources/extensions/extension.mpe"

JAVA_HOME="${java_bin%/bin}" kotlinc -jvm-target 11 -classpath tools/morphe-desktop.jar \
    -d "$out/patch-classes" patches/src/main/kotlin/app/template/patches/bankwir/*.kt
"$java_bin/jar" --create --file "$out/bank-wir.mpp" -C "$out/patch-classes" . -C "$out/resources" .
"$java_bin/java" -jar tools/morphe-desktop.jar list-patches --patches="$out/bank-wir.mpp" --with-packages

rename_args=()
input=extracted-apks/bank-wir/base.apk
if "$clone"; then
    rename_args=(--enable="Rename Bank WIR for testing")
    input="$out/input.apkm"
    # Let Morphe merge the config splits before renaming the complete app.
    python3 - "$input" <<'PY'
import sys
from pathlib import Path
from zipfile import ZipFile, ZIP_STORED
with ZipFile(sys.argv[1], 'w', ZIP_STORED) as archive:
    for apk in sorted(Path('extracted-apks/bank-wir').glob('*.apk')):
        archive.write(apk, apk.name)
PY
fi
"$java_bin/java" -jar tools/morphe-desktop.jar patch "$input" \
    --patches="$out/bank-wir.mpp" --exclusive --enable="Export encrypted TOTP backup" \
    "${rename_args[@]}" \
    --bytecode-mode=FULL --unsigned --out="$out/base-unsigned.apk" \
    --temporary-files-path="$out/tmp" --result-file="$out/patch-result.json"

# All split APKs must have the same new certificate as the patched base.
if [ ! -f "$out/signing.p12" ]; then
    "$java_bin/keytool" -genkeypair -keystore "$out/signing.p12" -storetype PKCS12 \
        -storepass changeit -keypass changeit -alias bank-wir-local -keyalg RSA -keysize 3072 \
        -validity 3650 -dname "CN=Local Bank WIR Backup Patch"
fi
mkdir -p "$out/apks"
sources=(extracted-apks/bank-wir/*.apk)
if "$clone"; then sources=(extracted-apks/bank-wir/base.apk); fi
for original in "${sources[@]}"; do
    name=$(basename "$original")
    source="$original"
    if [ "$name" = base.apk ]; then
        source="$out/base-unsigned.apk"
    fi
    "$build_tools/zipalign" -P 16 -f 4 "$source" "$out/aligned.apk"
    JAVA_HOME="${java_bin%/bin}" "$build_tools/apksigner" sign --ks "$out/signing.p12" \
        --ks-key-alias bank-wir-local --ks-pass pass:changeit --key-pass pass:changeit \
        --out "$out/apks/$name" "$out/aligned.apk"
    JAVA_HOME="${java_bin%/bin}" "$build_tools/apksigner" verify "$out/apks/$name"
done
if "$clone"; then
    python3 scripts/check-bank-wir-clone.py "$build_tools/aapt" "$out/apks/base.apk"
fi
echo "Patched and signed APK set: $out/apks/"
