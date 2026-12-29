# Build and install

1. Create your own GitHub repository and upload the contents of this folder, including `.github/`.
2. Actions tab > **Build APK** > run. Download the `LK21-Movies-Aurora` artifact and unzip it.
3. Install the APK, open Tadami Aurora > Browse > anime extensions, and **trust** LK21 Movies.

## Signing
Without secrets the APK is **development-signed** with a throwaway key that changes per run,
so an update needs uninstalling first. For a stable key create one with
`keytool -genkeypair -keystore release.jks -alias lk21 -keyalg RSA -keysize 4096 -validity 10000`
and add repository secrets `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`. Never commit the keystore.
