# LK21 Movies (Tadami Aurora)

Metadata-only movie catalog, Indonesian. No playback, video extraction or downloading.
The source site, LK21, is widely reported as an unlicensed streaming site.

**Status: untested on Android. No APK has been built yet; the Android module has never been compiled.**
Only `core/` is tested (`./tools/test.sh`, 11 tests, synthetic fixtures).

| Feature | State |
|---|---|
| Popular (`/populer`), Latest (`/latest`), pagination | Implemented; page markup unverified |
| Film details | Implemented; page markup unverified |
| Genre | Action, Horror built in; more are picked up from site links |
| Country, year, recommendation/rating/comment sections | Appear only if the site links them |
| Combined filters | Not supported (route unverified) |
| Title search | Not supported; pasting a film URL works |
| Play / episodes | None, by design |

See INSTALLATION.md to build.
