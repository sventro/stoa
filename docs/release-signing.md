# Release signing (maintainers)

Release builds (`:app:assembleFdroidRelease`) sign with a keystore held **outside** this repository —
never commit it. Gradle reads the passwords from the environment or from user-level Gradle properties,
with the keystore at `~/.keystores/stoa-release.keystore` and alias `stoa`:

- `STOA_RELEASE_STORE_PASSWORD` / `STOA_RELEASE_KEY_PASSWORD` (environment), or
- `signing.stoaRelease.storePassword` / `signing.stoaRelease.keyPassword` in
  `~/.gradle/gradle.properties`.

A release task without them fails with a Gradle error naming the missing setting; debug builds need
nothing. `STOA_RELEASE_STORE_FILE` / `STOA_RELEASE_KEY_ALIAS` (or the `signing.stoaRelease.*`
equivalents) override the default path and alias.

Every release must be signed with the same key: Android refuses an update whose signature differs from
the installed app. The certificate fingerprint (SHA-256) of the published releases is:

```
8B:ED:D2:C1:3A:E3:7A:04:BC:C5:C2:3D:64:04:84:47:C5:5E:E0:B7:47:0F:00:02:C4:A1:6D:B1:E1:70:D9:C5
```

Check any release APK before publishing:

```
apksigner verify --print-certs <apk>
```
