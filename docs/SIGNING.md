# Permanent release signing

Create the key **once**, on your own computer. Never commit it or share it.

    keytool -genkeypair -v -keystore jb-release.jks -alias jbstream -keyalg RSA -keysize 4096 -validity 10000

Back up the file and passwords in two safe places. If they are lost, installed apps can no longer be updated.

In GitHub: Settings > Secrets and variables > Actions, add:

| Secret | Value |
|---|---|
| `JB_KEYSTORE_BASE64` | `base64 -w0 jb-release.jks` (macOS: `base64 -i jb-release.jks`) |
| `JB_KEYSTORE_PASSWORD` | keystore password |
| `JB_KEY_ALIAS` | `jbstream` |
| `JB_KEY_PASSWORD` | key password (same as keystore password for the default PKCS12 type) |

After merging into `test/premium-rc6`, the **Signed release** workflow builds `JB-Stream-Pro-release`.

## Installing the first release build
The release app ID is `com.jb.streampro.tv`, so it installs beside earlier debug and test builds.
Nothing needs uninstalling first. It starts empty: enter your MAC ID and portal URL again.
Remove the old app once the new one works. Later releases signed with the same key update normally
(increase `versionCode` each time).

Requires Android 7.0 (API 24) or newer.
