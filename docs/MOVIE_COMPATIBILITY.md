# Movie representation
No Movie/SMovie type was found in the host. A film is one `SAnime` (COMPLETED, ONLY_FETCH_ONCE).

The episode list is **empty**. A synthetic "Full Movie" item was rejected: it would be a Play
button that cannot play.

Consequences in the host (from `SyncEpisodesWithSource` / `AnimeScreenModel`):
- Opening or refreshing a film shows a "no episodes" message.
- Films added to the library are likely to be listed as errors in library updates.
- No watched/resume tracking.
These cannot be fixed from an extension. Verify on a device.
