<div align="center">

  <img src="assets/brand/app_logo_wordmark.png" alt="Nuvio" width="300" />

  <p>
    A free, open-source media app for your phone, your desktop, and the TV you already own.
    <br />
    Bring your own sources. Nuvio turns them into a library with artwork, ratings, subtitles, and your place saved on every screen.
  </p>

  [Website](https://nuvio.tv) · [GitHub releases](https://github.com/NuvioMedia/NuvioTV/releases/latest) · [Support Nuvio](https://nuvio.tv/support)

</div>

## Get Nuvio TV

- [Android TV on Google Play](https://play.google.com/store/apps/details?id=com.nuvio.app)
- [Android TV APK](https://github.com/NuvioMedia/NuvioTV/releases/latest)

## Build from source

```bash
git clone https://github.com/NuvioMedia/NuvioTV.git
cd NuvioTV
./gradlew :app:assembleFullDebug
```

Nuvio TV is built with Kotlin, Jetpack Compose, TV Material 3, and Media3. Development requires Android Studio, a JDK, and the Android SDK.

Account sign-in and QR login use the public Nuvio server configuration included in `official-server.properties`, so a standard build needs no extra secrets. This configuration is a public client key (not a service-role key); signing in sends your account and sync data to Nuvio's official service. To use a different server, override `NUVIO_SUPABASE_URL` and `NUVIO_SUPABASE_ANON_KEY` in `local.properties` or `local.dev.properties`. For GitHub Actions, optional overrides can be provided through `LOCAL_PROPERTIES_BASE64` or `LOCAL_DEV_PROPERTIES_BASE64`. Simkl integration is separate and requires your own `SIMKL_CLIENT_ID`.

## License

[GNU General Public License v3.0](./LICENSE)
