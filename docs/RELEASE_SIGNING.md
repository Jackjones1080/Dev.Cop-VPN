# Release signing setup

Release APKs must always be signed with the same private key. The release workflow now requires a persistent keystore and will stop instead of generating a new key when signing secrets are missing.

## Create the permanent key

Do this on a trusted computer with JDK `keytool`. Keep the keystore and passwords private, and keep an offline backup. Never commit the keystore or paste its contents into an issue, chat, or workflow log.

```sh
keytool -genkeypair -v \
  -keystore devcop-release.keystore \
  -alias devcop-release \
  -keyalg RSA -keysize 2048 -validity 10000
```

Choose a strong keystore password and key password. Preserve the resulting keystore and both passwords: losing or replacing them prevents future APKs from updating installations signed by this key.

## Configure GitHub Actions

In the repository's **Settings → Secrets and variables → Actions**, add these repository secrets:

- `RELEASE_KEYSTORE_BASE64`: the one-line Base64 encoding of `devcop-release.keystore` (`base64 -w 0 devcop-release.keystore` on Linux; use `base64 < devcop-release.keystore | tr -d '\n'` on macOS).
- `RELEASE_STORE_PASSWORD`: the keystore password.
- `RELEASE_KEY_ALIAS`: `devcop-release` (or the alias selected during key creation).
- `RELEASE_KEY_PASSWORD`: the key password.

Do not use different keystores for later releases. The workflow validates the keystore and uses these secrets only while signing the release APK.

## Legacy APK compatibility

The repository did not contain a keystore, and the release workflow previously generated a fresh debug key on each clean GitHub Actions run rather than reading a persistent signing secret. Access to enumerate repository secrets was denied during this review, and the published APK signing certificates could not be downloaded in this environment. Therefore compatibility with already-installed APKs is **not verified**. A newly configured permanent key guarantees a consistent signer for releases made after setup; it cannot replace or recover a previous private key. Keep the existing `applicationId` unchanged and increase `versionCode` for every release.
