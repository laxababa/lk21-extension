# LK21 Movies (Tadami Aurora)

Metadata-only movie catalog, Indonesian. No playback, video extraction or downloading.
The source site, LK21, is widely reported as an unlicensed streaming site.

**Status: the APK builds in GitHub Actions; it has not been installed or run on a device.**
Only `core/` is tested (11 tests, synthetic fixtures). Download: Actions > latest Build APK run > artifact.

| Feature | State |
|---|---|
| Popular (`/populer`), Latest (`/latest`), pagination | Implemented; page markup unverified |
| Film details | Implemented; page markup unverified |
| Genre | Action, Horror built in; more are picked up from site links |
| Country, year, recommendation/rating/comment sections | Appear only if the site links them |
| Combined filters | Not supported (route unverified) |
| Title search | Implemented via the site search page; unconfirmed. Pasting a film URL works |
| Play / episodes | None, by design |

See INSTALLATION.md to build.
