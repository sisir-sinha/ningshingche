# Music discovery — staged rollout

The Android client uses `music_discovery` when available. Until migration 054 is deployed, it falls back to the existing paged music endpoint. The fallback search is server-side, but **fallback ordering is not the new popularity ranking**.

## Ranking rules

- Tracks created in the preceding 24 hours are in the first tier, based on the database clock and `music_tracks.created_at`.
- A fresh random seed on each visit/refresh creates a weighted shuffle. For older songs, weight is `1 + ln(1 + views) + ln(1 + audio minutes) + ln(1 + loves)`; an exponential-race draw makes higher weights more likely to appear earlier, but does not guarantee strict descending popularity.
- Minutes are derived from recorded audio `content_views.seconds_listened`, not YouTube playback. Existing view/listening reports are client-driven and can be lost or manipulated; they are not fraud-proof analytics.
- Search is server-side over title, artist, album, genre, description and lyrics. Both music-page and global song results request ten raw rows per page. Music-page searches are debounced; global search offers more songs.
- A seed and server timestamp are reused while paging and the client deduplicates IDs. However, view/love/listening totals may change between page requests, so offset pagination can still skip or repeat a row at a boundary. A strictly immutable session ranking would require a server-side snapshot with quotas, cleanup, and additional design/review.
- First-page cached content can be shown while the online ranking request is running. Search queries are excluded from the public disk cache.

## Safety and deployment

1. Obtain and verify a restorable production backup and compare production schema, permissions, and migration history. No production migration was performed by this work.
2. Apply `backend/supabase/migrations/054_music_discovery.sql` in a staging environment containing representative data and policies. It exposes only an aggregate audio-seconds function and explicit public track fields; `music_discovery` is SECURITY INVOKER, so `music_tracks` row-level security remains effective. No `viewer_key`, raw event, or image-delete URL is returned.
3. Test anonymously and signed in, including restricted rows, new songs, existing songs, empty and Bengali/punctuation searches, same-seed pagination, changing seed, and at least one hundred songs. Check execution plans and latency on realistic data volumes; this aggregate is computed on demand. Consider an indexed/precomputed aggregate and refresh strategy if needed.
4. Review permissions and production change with the owner; apply only after staging and recovery checks pass. Reload PostgREST schema if necessary. Verify both RPC and app behavior before publishing an Android build.
5. Rollback, if needed: `drop function if exists public.music_discovery(text, integer, integer, text, timestamptz); drop function if exists public.music_listened_seconds(uuid);` The client will fall back to the old ordering and API search. Do not drop other functions or tables.

`backend/tests/music-discovery-sql.test.cjs` uses optional `@electric-sql/pglite` for an isolated PostgreSQL fixture; it skips when the package is absent. This is not a replacement for real Supabase RLS, performance, or Android device tests.
