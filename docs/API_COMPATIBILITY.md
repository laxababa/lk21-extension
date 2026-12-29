# Host audit
andarcanum/Tadami-Aniyomi-fork @ d7997c1 (2026-12-27), app `com.tadami.aurora` 0.72.5 (224).

- Loader: `app/.../extension/anime/util/AnimeExtensionLoader.kt`.
- Extension = APK with feature `tachiyomi.animeextension`; metadata `tachiyomi.animeextension.class`
  (`;`-separated, `.Name` is relative to the package), optional `.factory`, `.nsfw`.
- API version: `tachiyomix.extensionLib`, else versionName prefix; accepted 12.0 to 33.0.
- Installed system APKs and private `files/anime_exts/*.ext` copies; higher versionCode wins, shared wins ties.
- Unsigned APKs fail. Unknown signers stay Untrusted until trusted (SHA-256 fingerprint).
- Loaded with a child-first class loader; source is `AnimeSource` or `AnimeSourceFactory`.
- Repository downloads resolve to `<repoUrl>/apk/<apkName>`. No repo index is shipped here.
- Contract used: `AnimeHttpSource` + `ConfigurableAnimeSource`, compiled against extensions-lib 16.
- `AnimeFeedSource` (Reels) is not used.
- Build config: compileSdk **37**, minSdk 26, JDK 17 (README still says SDK 36). The extension compiles with 36,
  which is independent of the host.

Binary compatibility with extensions-lib 16 is expected from reading both sources, **not proven** by a load test.
