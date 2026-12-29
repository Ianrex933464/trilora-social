# TRILORA v1.3.0 — expanded library, radio and playlists

This release adds the expanded music/video/image library, genre radio stations,
playlists for every media type, profile playlists and administrator library
tools on the shared Supabase backend and the website. It also adds the safe
Cydia/Sileo/Zebra repair helper described in
[`IOS_PACKAGE_MANAGER_REPAIR.md`](IOS_PACKAGE_MANAGER_REPAIR.md).

## What is live and verified

- Shared Supabase project `gsgtjmlaaegvapowklgz`:
  - **59 music genres** in five browsing groups (popular, classic, urban,
    Romanian/regional, additional), including Muzică populară românească,
    Manele, Etno, Muzică de petrecere, Romanian pop, Romanian hip-hop, Balkan,
    Gypsy jazz and Eastern European folk.
  - **26 video categories**, including **Music videos**, plus **100
    subcategories** and tags on media.
  - **24 image categories** with subcategories.
  - **19 radio stations** (Radio Pop, Rock, Electronic, House, Techno, Trance,
    Hip-Hop, Rap, Trap, Jazz, Blues, Classical, Lo-fi, Ambient, Romanian Pop,
    Manele, Populară, Balkan, Retro).
  - Tables with indexes and Row Level Security: `genres`, `media_categories`,
    `media_subcategories`, `radio_stations`, `radio_station_tracks`,
    `playlists`, `playlist_items`, `playlist_followers`, `user_favorites`,
    `user_playlist_settings`.
  - RPCs for playlist create/update/delete/add/remove/reorder/follow/settings,
    favorites, and admin genre/station/track management.
  - `app_state()` merges the previous state (`app_state_core()`) with
    `trilora_library_state()`; anonymous `POST /rest/v1/rpc/app_state` was
    checked and returns the new arrays (`genres`, `categories`,
    `radioStations`, `playlists`, `favorites`, `playlistSettings`).
  - Row counts were checked: 59 genres, 50 categories (26 video, 24 image),
    100 subcategories, 19 stations, 0 playlists before release.
- Website build: `npm run typecheck` and `npm run build` passed after the new
  pages were added. The UI was not manually clicked through in a browser here;
  run the manual checklist below on a real browser.

## Radio and copyright rule

Radio stations are built from real TRILORA music uploads whose genre matches the
station's genre slug, plus optional administrator-curated tracks with an
explicit audio URL. No copyrighted radio streams or music were copied or seeded.
The 19 seeded stations therefore have no tracks until matching music is uploaded
or an administrator with the right to use a track adds its audio URL. Do not add
streams or music without permission.

## Platform support matrix

| Platform | Shared backend / account | Library browsing, radio and playlist UI | Closest alternative until native UI is built |
| --- | --- | --- | --- |
| Website | Yes (Supabase) | Implemented in this release: genre/category explorer, radio player, playlists for music/video/images, profile Playlists tab, add-to-playlist and favorites in media detail, admin Genres & radio page | — |
| Shared backend / API | Yes | Tables, RLS and RPCs are live for every client | — |
| Cydia / Sileo / Zebra Web Clip package 1.3.0 | Yes, opens hosted website | Gets the hosted website UI where the device WebKit supports it | Reinstall/refresh the Web Clip from the TRILORA repo; use Safari on the iOS version if the old WebKit cannot run the site |
| Android APK 1.3.0 | Yes, same account and backend | Implemented natively: genre/category/subcategory browser, radio player with queue/shuffle/seek/volume/favorites, playlist create/edit/delete/follow/public-private/reorder/remove, profile playlists, media favorite and add-to-playlist, admin genres/stations/licensed tracks, dynamic upload categories and subcategories. The APK builds and verifies; the native UI was **not run on a device or emulator** in this build environment (no device/emulator available), so treat on-device behavior as unverified | Use the hosted website in the phone browser where the same account and backend are live and signed-in flows were tested |
| iOS native app source | Yes, same account and backend | **Not yet in native source**; no new IPA was built (no macOS/Xcode here) | Use the hosted website or Web Clip |
| Cydia-compatible iOS component | Web Clip only | Native tweak is not present; the Web Clip is the supported component | See repair guide for package-manager issues |
| Samsung Smart TV (2013 / Tizen) | Same backend data available | **Not yet in TV widget**; no TV build was produced for this release | Use a connected device or browser with the website; TV remote-friendly playlists/radio remain planned |
| Desktop 2.0.0 (Windows 7 and 10/11) | Same backend | **Not yet in desktop executable**; no new Windows build was produced | Open the website in the desktop browser; native playlist/radio pages are pending |
| Desktop legacy 1.0.x | Same backend | Not present | Website in browser |

Do not treat a row marked "not yet" as fixed or tested. The shared backend
already returns the new data to all clients; existing clients ignore fields they
do not use, and the upload RPC keeps a default for `p_subcategory` so older
clients do not break.

## Administrator tasks

Promote an administrator in the Supabase SQL editor if needed:

```sql
update public.profiles set role = 'admin' where username = 'your_username';
```

Then open **Account → Genres & radio** on the website (`#/admin/library`):

- Add, edit, hide or remove music genres (slug, English/Romanian names and
  descriptions, group, icon key, order, active flag).
- Add, edit, hide or remove radio stations and link each to a genre.
- Add or remove curated licensed tracks for a station. Uploaded music with a
  matching genre is added to the station automatically.

Changes are saved through admin-only Supabase RPCs, so every client that reads
`app_state()` receives them without rebuilding.

## Database migrations added

- `20261228100000_trilora_expansion_schema.sql` — tables, helpers, RLS, triggers,
  indexes, `media.subcategory`, grants (including anonymous read access on
  `user_favorites` and `user_playlist_settings` required by `app_state()`).
- `20261228101000_trilora_genres_seed.sql` — 59 genres and 19 radio stations.
- `20261228102000_trilora_categories_seed.sql` — 26 video + 24 image categories
  and 100 subcategories.
- `20261228103000_trilora_playlist_rpc.sql` — playlist, follower, favorite and
  settings RPCs.
- `20261228104000_trilora_admin_library_rpc.sql` — admin genre/station/track RPCs
  (`p_audio_url` has default `''`).
- `20261228105000_trilora_expansion_state.sql` — `trilora_library_state()`,
  merged `app_state()` and 9-argument `trilora_register_media`.

All six were applied to the live project before this release; see
[`SUPABASE.md`](SUPABASE.md).

## Manual website checklist (not run against a device in this workspace)

- [ ] Music page shows all five genre groups and each genre opens filtered results.
- [ ] Video page shows 26 categories including Music videos; subcategory chips filter.
- [ ] Images page shows 24 categories and subcategory chips.
- [ ] Radio page lists 19 stations; a station with matching uploaded music plays,
      pauses, seeks, changes volume, shuffles, goes next/previous and can be favorited.
- [ ] A station without tracks explains why and shows no fake playback.
- [ ] Signed-in user can create public/private music, video and image playlists,
      add items from media detail, reorder, remove, edit, delete and see them on
      their profile.
- [ ] Other users see only public playlists; private playlists are hidden.
- [ ] Following a public playlist works and its follower count changes.
- [ ] Admin account can add/edit/delete a genre and station and see changes after refresh.
- [ ] Cydia/Sileo/Zebra repair helper: `sh -n` passed; device behavior is untested
      (see the repair guide).
