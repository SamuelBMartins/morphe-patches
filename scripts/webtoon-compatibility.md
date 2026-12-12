# WEBTOON compatibility

Validated against the phone's installed `com.naver.linewebtoon` version **26.121.2**
(version code `26121201`, minimum Android API 32). Extraction includes `base.apk`,
`split_config.arm64_v8a.apk` and `split_config.xxhdpi.apk` under
`extracted-apks/webtoon-26.121.2/`. The APKs and local build outputs are ignored by Git.

The 26.121.2 release obfuscates app classes and enum fields as well as methods.
Its splash check is inlined, display ads use suspend loaders, and the promotion
intent helper is inlined into its callers. The new fingerprints use source
filenames, signatures and string literals. Subscribed navigation reads the field
initialized for `MY_FAVORITES`, rather than assuming a field name.
Only version 26.121.2 is supported.

Build the patch bundle with `./build-local.sh`. To reproduce the full-bundle check
from the extracted APKM:

```bash
MORPHE_DATA_DIR="$PWD/build-local/morphe-data" morphe-desktop patch \
  extracted-apks/webtoon-26.121.2/webtoon-26.121.2.apkm \
  --patches=build-local/patches.mpp --enable='Open Subscribed on startup' \
  --validate --save-original=OFF \
  --out=build-local/webtoon-26.121.2-patched.apk \
  --temporary-files-path=build-local/webtoon-bundle-tmp \
  --result-file=build-local/webtoon-result.json
```

All four WEBTOON patches pass fingerprint uniqueness validation and APK rebuilding
for 26.121.2. A compatibility check confirms all four patches are skipped for the
unsupported 3.9.11 release. Inspection of the new
DEX confirms both startup branches select the Subscribed field and the promotion
factory returns null. No patched app was installed on the phone; UI behavior,
rewarded ads and notification/deep-link navigation still need runtime testing.

The complete merged APK was signed successfully and passed `apksigner verify`.
The optional `--verify-with-sdk` check reports 1,320 missing optional dependency
references on both the original and patched APKs, with identical findings after
normalizing DEX filenames. It is not a clean SDK verification pass; no new
findings were introduced by these patches.
