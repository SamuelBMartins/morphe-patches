# Bank WIR encrypted authenticator backup

Built for `ch.wir.ebanking` version **1.25.0**, using the APKs in
`extracted-apks/bank-wir/`. Build with:

```sh
bash scripts/build-bank-wir.sh
```

The build checks the encryption and TOTP encoding, applies the Morphe patch, and
signs the patched base and its four original split APKs with one local certificate.
Outputs are in `build-local/bank-wir/`. The generated signing key is for local
installation only; its password is not the backup password.

## Install alongside the original

Build with the optional **Rename Bank WIR for testing** patch:

```sh
bash scripts/build-bank-wir.sh --clone
adb install build-local/bank-wir-test/apks/base.apk
```

This produces **Bank WIR Test**, package `ch.wir.ebanking.morphetest`. Its package,
provider authorities, private receiver permission, and resource package names are
renamed after Morphe merges the base and config splits into one APK. It has separate
app data and does not require removing the original. The encrypted export patch is
also included.

The test app needs its own normal enrollment. Bank WIR may reject the changed
package/signature, and registering a device may affect existing enrollments
depending on the bank's policy. External links retain the original URL schemes and
domains; they may open the original app or show an app chooser. Integrity checks
and bank authentication rules are not changed.

## Install and export

The original app and this build have different signing certificates. Android will
not install this build over the original. Uninstalling the original erases its
private data. The patched app may be rejected by integrity checks or the bank's
onboarding service; this build does not change those checks. Make sure you have a
way to activate the app again before removing your existing installation.

After you have removed the original app yourself, install **all five APKs**:

```sh
adb install-multiple build-local/bank-wir/apks/*.apk
```

1. Complete the normal Bank WIR onboarding.
2. Open **Mehr Optionen → Passcode anzeigen**, and select the intended account.
3. When the export dialog appears, enter and confirm a strong, unique backup
   password of at least 16 characters. Enter it only on your phone, not in chat.
4. Wait for the success message. The file is in Downloads, named
   `bank-wir-totp-<timestamp>.wirenc`.

The dialog appears on the first TOTP generation in each app process. If you cancel,
need to retry, or want another account, force-stop and reopen the app, then select
that account. Each file contains one account's authenticator. The exported label is
`Bank WIR:exported-account`; rename it in Bitwarden if needed.

Only ciphertext is saved. The export adds no network calls and does not put the
secret in logs, notifications, the clipboard, or plaintext files. Plaintext exists
in the app's memory while encrypting. Java strings and cryptographic providers may
retain memory copies until garbage collection; mutable password/key buffers are
cleared when the export finishes or the dialog is dismissed.

## Decrypt locally for Bitwarden

Copy the `.wirenc` file to your computer, then run in an interactive terminal
(Java 17 or later):

```sh
java -jar build-local/bank-wir/bank-wir-backup.jar INPUT.wirenc OUTPUT.txt
```

The tool prompts for the password without echoing it. It writes an `otpauth://`
URI to a new file with owner-only permissions; it never prints the secret. Existing
files are not overwritten. Paste the URI into the Authenticator key field of the
correct Bitwarden vault item, then delete the plaintext file. Bitwarden cannot
import the encrypted `.wirenc` file directly. Deletion does not guarantee forensic
erasure, especially on SSDs, snapshots, or synced folders.

Compare the generated code with the banking app within the same 30-second window
before relying on it. No banking login or migration has been verified by the build.
This backs up the offline TOTP factor; it does not reproduce push approval or QR
transaction signing, nor guarantee that WIR will continue accepting this factor.

## Encryption format

`WIRTOTP1` (8 ASCII bytes), random salt (16 bytes), random nonce (12 bytes), then
AES-256-GCM ciphertext with its 16-byte authentication tag. The entire 36-byte
header is authenticated as additional data. The key is derived using
PBKDF2-HMAC-SHA256, 600,000 iterations. The encrypted plaintext is a UTF-8
`otpauth://` URI with SHA1, six digits, and a 30-second period. Its Base32 secret
encodes the exact UTF-8 bytes supplied to the SDK's HMAC operation.

The backup password is never embedded in the APK or stored alongside the file.
There is no password recovery. A weak password still permits offline guessing.
