# Signing

The release APK is signed with a key that is **not** in this repository. A published
signing key would let anyone build an update that installs over this app.

| | |
|---|---|
| Key file | `~/paper-ink-signing/paper-ink.jks` on the build machine (or `PAPERINK_KEYSTORE`) |
| Alias | `paper-ink` (or `PAPERINK_KEY_ALIAS`) |
| Store password | `PAPERINK_STORE_PASSWORD`, or `storePassword` in `signing.properties` |
| Key password | `PAPERINK_KEY_PASSWORD`, or `keyPassword` in `signing.properties` |
| Store type | PKCS12 (store and key password are the same by definition) |
| Key sha256 | `e6cdc346fa9d38a664bd92f8fbf1c00115f64ad7c3ebee17bd7de35b14640294` |

`app/build.gradle.kts` reads the key from those environment variables, or from a
`signing.properties` file at the repo root that is gitignored. On the build machine the
passwords live in `~/paper-ink-signing/env.sh` (mode 600, outside this repository),
which exports the four variables. Source it before a build:

```
. ~/paper-ink-signing/env.sh
./gradlew :app:assembleRelease
```

The passwords were rotated on 2026-12-06; the key itself, and therefore the signature
and the certificate fingerprint, did not change.

```
storeFile=/home/you/paper-ink-signing/paper-ink.jks
storePassword=...
keyAlias=paper-ink
keyPassword=...
```

There is no default key and no default password in the build. If neither the
variables nor the file are present, a release build stops with a message saying so
instead of producing an unsigned or debug-signed APK.

If the key is lost, later versions cannot update an installed copy: the phone has to
uninstall the app first, which takes the library database with it.

Build a signed APK:

```
./gradlew :app:assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

Check the signer:

```
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```
