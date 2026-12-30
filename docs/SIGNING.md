# Signing — امضای APK

`./build.sh pkg` signs `out/nojum.apk` with **apksigner** (APK Signature Scheme v2 + v3, v1 off). It never generates a key:
a missing keystore or password is a hard failure, because an APK signed with a new key cannot update the installed app.

## Files (never commit them)

```
keys/nojum.jks        the release keystore (override the path with NJ_KEYSTORE=/path/to/file.jks)
keys/signing.env      shell file with the passwords, sourced by build.sh if present
```

`keys/`, `*.jks` and `signing.env` are in `.gitignore`. Keep a backup of the keystore and its passwords outside the repo
(password manager / offline copy). If the keystore is lost, existing installs can only be replaced by uninstalling.

`keys/signing.env`:

```bash
NJ_KS_PASS='keystore password'
NJ_KEY_PASS='key password'
NJ_KEY_ALIAS=nojum          # optional, default nojum
```

The variables can also come from the environment (CI secrets) instead of the file. build.sh passes them to apksigner as
`env:` references, so they do not appear on the command line.

## Checks

```bash
keytool -list -v -keystore keys/nojum.jks -alias nojum           # shows the certificate SHA-256
$NJ_TOOLS/jdk-17.0.21+9/bin/java -jar $NJ_TOOLS/bt/android-16/lib/apksigner.jar verify --print-certs out/nojum.apk
```

The certificate digest of a new build must match the one of the APK already published/installed.

## فارسی

- کلید امضا در `keys/nojum.jks` و رمزها در `keys/signing.env` (متغیرهای `NJ_KS_PASS`، `NJ_KEY_PASS`، `NJ_KEY_ALIAS`) هستند.
- این فایل‌ها هرگز نباید در git ثبت شوند؛ از کلید و رمزها نسخهٔ پشتیبان جداگانه نگه دارید.
- بدون کلید یا رمز، `build.sh pkg` عمداً متوقف می‌شود؛ هیچ کلید تازه‌ای ساخته نمی‌شود چون APK با کلید دیگر روی نسخهٔ نصب‌شده به‌روزرسانی نمی‌شود.
