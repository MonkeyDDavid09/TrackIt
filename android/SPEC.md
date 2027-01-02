# TrackIt v2 — reference-exact rebuild spec (2027-01-01)

Rohit's instruction: app must look exactly like the reference app in the 36
screenshots in `reference/` — "not a minute detail different" — almost 20 MB,
best animation engine, both devices (Realme GT 7T phone, Xiaomi Pad 5 tablet).
Treat screenshots as pixel reference: layout, spacing, type sizes/weights,
colours, corner radii, chips, badges, bottom glass pill bar, starfield header
background on library screens, black background elsewhere.

Honesty rule: this is a from-scratch recreation for personal use. Name stays
TrackIt, own icon. Do not copy reference app name/branding/assets. Aim for
closest possible visual/functional match; alpha until Rohit device-checks,
then iterate screen-by-screen against his screenshots.

## Stack
- Native Kotlin + Jetpack Compose (Material3), single activity.
- Animation: Compose animation (spring/tween), shared-element-ish transitions,
  animated tab underline/pill, collapsing detail header, shimmer loading.
  120Hz-friendly, no jank: lazy lists, image caching, remember/derivedState.
- Images: Coil (fetch dep). Network: OkHttp + kotlinx-serialization or Gson
  (already in local maven). DB/cache: Room. Offline cache of library.
- Target APK ~15–22 MB from real engines/libraries (Compose, Coil, OkHttp,
  Room, coroutines, material icons). No padding/dummy assets.
- Package: io.github.monkeyddavid09.trackit (installs over v1.0.0 WebView APK).
  Version 2.0.0-alpha1, versionCode 2. Signing: existing keystore at
  ~/workspace/trackit-release/signing/keystore.properties (outside repo).
- Build in this VM: copy GMtrack pattern (~/workspace/projects/gmtrack-android/
  build.sh + tools/fetch_deps.py adapted; gradle offline vs
  ~/workspace/toolchains/maven-local; JDK21; AGP 9.5.3; compose plugin 2.3.21;
  compileSdk 36, minSdk 26, targetSdk 35). Kotlin in-process compiler.
- Responsive: phone layout = screenshots; tablet (Pad 5) = wider grids /
  two-pane where sensible, same visual language.

## Data — Trakt (real library, no sample data, no pre-filled name)
- Public Client ID: ~/workspace/custom-connectors/custom.trakt/client_id.txt
  (public identifier, safe to embed). No client secret exists (PKCE app).
- Login: Trakt device-code flow (POST /oauth/device/code, user enters code at
  trakt.tv/activate, poll /oauth/device/token). Store tokens encrypted/on-device.
  First launch: login screen in reference style; skippable? No — library needs
  it, but allow browsing trending/search without login if feasible.
- Headers: trakt-api-key, trakt-api-version: 2, Authorization Bearer.
- Endpoints: /users/me, /sync/watched/movies|shows?extended=full,images,
  /sync/watchlist/..., /sync/ratings/..., /sync/history/...,
  /sync/progress/watched? (up next), /calendars/my/shows/...,
  /search/movie,show, /movies|shows/trending, /movies|shows/{id}?extended=full,images,
  /shows/{id}/seasons?extended=full,episodes,images, /shows/{id}/people,
  /movies/{id}/people, /movies|shows/{id}/related, /users/me/lists,
  /sync/favorites? (check), comments count from extended full.
  Writes: /sync/history (mark watched), /sync/watchlist, /sync/ratings,
  /sync/history/remove, dropped via /sync/... hidden? (check Trakt API:
  POST /users/hidden/dropped). Verify each write by re-read where practical.
- Images from Trakt `images` (poster/fanart/thumb/logo/banner/clearart,
  media.trakt.tv). Avatar from /users/me images.
- External ratings pills (IMDb/Metacritic/RT in screenshot): no API keys and
  no setup chores for Rohit. Show Trakt rating pill always; add other pills
  only from a keyless source if one genuinely works, else omit rather than fake.
- Streaming providers row: only if keyless data available, else omit.
- Stats computed locally from history/watched/ratings (Trakt /users/me/stats
  returned zeros before — do not rely on it). Runtime from extended full.

## Screens (from screenshots, in order)
Bottom glass pill nav (floating, blur/translucent): Home, Clock (library),
Search, Profile avatar. Selected = grey pill behind icon.

1. Library (Clock): top big tabs Movies | Shows | Lists (selected white bold,
   others grey). Sub-tabs swipeable: Watching, Watchlist, Watched, Calendar,
   Dropped (Shows); Watchlist, Watched, Calendar, Dropped (Movies).
   Sort pill (Recently aired / Last watched / Recently added / Date dropped,
   with sort icon + chevron) + right pill cluster (filter, list/grid toggle,
   search). Section header with count + collapse chevron.
   - Watching: In Progress cards: poster w/ blue play badge, title, aired date
     right, next-episode pill (S02E09 + ep title + chevron) + check circle,
     progress bar, "21/47 • 26 to watch".
   - Watched list rows: poster w/ green check + blue rating badge, network •
     year (shows) or date (movies), pink Trakt rating right, title, 2-line
     synopsis. Counts: All (120) shows / All (606) movies.
   - Calendar: Upcoming/Released toggle pills; grouped Tomorrow / Next week /
     Last 7 days / Last 30 days; episode pill, premiere/mid-season orange/
     green badges, date-time line. Movies calendar grouped Last 30/90 days.
   - Dropped: rows with dropped date.
   - Watchlist: All (1) The Chaser, bookmark badge.
   Starfield/sparkle dark-blue header background fading to black.
2. Search: rounded search field, Trending searches ranked list with poster,
   year • type, search-count right.
3. Profile: avatar, name, @username + pink badge, followers/following/friends,
   joined/location, stat cards (Episodes, Show time, Movies...), streak flame,
   this-week time + mini bar chart, SEASON 2026 banner card, Achievements
   16 of 18, tabs Statistics/Achievements/Ratings/Watch History/Watched/
   Watchlist/Favourites; sections: achievements shields row, ratings histogram
   (310 total), watch history backdrop cards, watched/watchlist/favourites
   poster rails with All/Movies/Shows segmented control, rating+check+heart
   badges.
4. Detailed Statistics: back circle, title, filter icon; All Time/Monthly/
   Yearly/Weekly tabs (+ period selector). Cards: total watch time big,
   this month/year, watch-time split donut (71% shows), Lately last 7/30 days
   with % change, Over time line graph (Plays/Watch time), Your days calendar
   heatmap, When you watch (time-of-day curve, day-of-week bars), Hall of fame
   (biggest day, best streak, oldest–newest span), Longest marathons,
   Most played, Highest rated, Your ratings histogram, Your taste genres
   (movies vs shows bars), Through the decades, Faces of all time
   (cast/directors), Recently watched, Studios bars, At a glance
   (avg runtime, longest movie, avgs, rewatches, first/latest watch).
   Monthly/Yearly/Weekly: period total, movie/TV time cards, Year over year.
5. Show detail: backdrop header, back/share glass circles, Watch trailer pill,
   poster+info card (genres, title, certification/status/network chips,
   runtime/episodes/year), ratings pills row, Watching + Mark as watched
   buttons, last-watched/plays line, Rate/Lists/Comments(count)/More circles,
   Synopsis + More, Community ratings row, Cast & Crew rail, Seasons list
   (rating, ep count, progress, remaining time), More like this rail,
   Videos rail, Images Backdrops/Posters toggle, In lists cards.
6. Movie detail: same, Mark as watched + Watchlist buttons, providers row,
   Release Dates card (premiere/theaters/physical with flags).
7. Settings: grouped list — Sync & backup, Import & export, Appearance &
   display, Customization, Language & region, Tracking & content,
   Integrations, Push notifications, Privacy/Crash reports toggle.
   Implement real sub-screens for at least: sync (Trakt login/logout/status),
   import/export (JSON), appearance (accent/theme if feasible), customization
   (default tab), tracking (show specials etc.), notifications (local
   release reminders via WorkManager if feasible). Others can be honest
   placeholders only if time; prefer working toggles persisted locally.
8. Home tab: not in screenshots — design in same language (up next,
   trending, calendar today, recently watched). Flag as inferred.
9. Lists tab: not in screenshots — user's Trakt lists + create list, same style.

## Verification before delivery
- assembleRelease succeeds, APK size reported, apksigner verify, aapt badging.
- Screenshot every main screen yourself (Robolectric compose screenshots or
  emulator if available; else render previews) and compare vs reference;
  fix overlaps/insets (status bar, bottom pill over content = bottom padding).
- No personal data hardcoded (no name/username/avatar pre-filled; all from
  Trakt login). No secrets in repo/APK beyond public Trakt Client ID.
- Deliver APK + push source to MonkeyDDavid09/TrackIt (android/ replaces v1
  shell; keep web files), release v2.0.0-alpha1 as Latest only after build
  verified; report honestly what is exact, close, or missing vs screenshots.

## Alpha2 fixes from Rohit's device video (2027-01-01 18:48, GT 7T, not logged in)
Compare every screen against reference/ screenshots again; fix:
1. Top tabs Movies/Shows/Lists: "Lists" wraps to "List s" — reduce size/spacing, single line, exact Cinopsys proportions. Sub-tabs truncated (Cal, Dro) — proper scrollable row, full labels, underline like reference.
2. LOGIN GATE: not-logged-in must NOT show empty library (0) or fake "TrackIt" profile with zeros. First launch = Trakt login screen; library/profile tabs prompt login. Browse-trending only via explicit skip, and profile still shows login prompt, never zeros/@ empty/pink badge alone.
3. Pager/tab transitions ghost-overlap (both pages visible crossfading) — fix to clean slide like Cinopsys, no double text.
4. Detail page: network chip (Netflix) renders vertical letters — chip width bug; title clipped by info icon; "Mark as" truncated (must be "Mark as watched"); Start/Watching button states match reference; rating pill + votes layout match; Videos/Images section headers overlap cards — fix spacing; remove "In lists" placeholder text (implement or hide section).
5. Bottom bar: purple play circle is wrong — reference has profile avatar; bar too tall, covers content (SEASON banner) — add bottom content padding, match reference height/icons/selected pill.
6. Search trending: titles truncated with count inline — full title line, year/type below, count right-aligned like reference.
7. Profile: stat cards clipped at right edge (Movies card), share/gear + Edit profile not in reference — match reference header; streak/this-week/SEASON spacing; avatar/name/@username only when logged in.
8. Starfield header: band ends abruptly, too sparse — match reference density/gradient fade.
9. Seasons list, cast, more-like-this spacing vs reference; check season ratings source sanity.
Deliver alpha2 (versionCode 3, 2.0.0-alpha2), same signing, screenshot QA vs reference at GT 7T width (1080px, ~360-412dp) AND logged-out state, push source, release Latest, report fixes vs this list one by one.

## Alpha3 fixes from Rohit's alpha2 device video (2027-01-01 19:10, logged in)
1. FONT TOO LARGE everywhere vs Cinopsys reference. Scale type system down to
   reference proportions (measure from reference screenshots at 360dp: profile
   name, tabs, section headers, card titles, stat numbers, detail title).
   Fix resulting wraps/overlaps: "Weekly" wraps, Detailed Statistics title
   collides with back circle, This month/year cards text clipped/overlapping,
   profile tab row + section headers overlapping content while scrolling,
   stat-card row ghost-overlap when swiping.
2. TRAKT DATA INCOMPLETE: profile showed Episodes 242, Movies 100, Shows 100,
   Ratings 169 — first-page-only fetching. Fetch ALL pages (limit=1000 or
   paginate via X-Pagination-Page-Count) for watched movies/shows, history,
   ratings, watchlist, favourites. Real totals must match Cinopsys:
   606 movies, 6,098 episodes, 141 shows, ~310 ratings. Cache in Room with
   progress indicator during first sync; don't show wrong totals as final.
3. POSTERS BLANK: many watched-rail posters grey (Rick and Morty, Widow's Bay,
   Hunter x Hunter, Bleach...). Watched endpoint images missing for some —
   ensure extended=full,images everywhere and/or backfill image URLs per item
   (batch fetch show/movie details for missing posters), Coil placeholder only
   while loading, never permanent grey for items Trakt has posters for.
4. SEE ALL WORKS: every "See all" (Watched, Watchlist, Favourites, Watch
   History, Ratings, Achievements, library sections) opens a full screen in
   reference style (grid/list with All/Movies/Shows filter where reference has
   it, sort options, tap item -> detail).
5. STATISTICS NAVIGATION: tapping Statistics (profile tab / stats entry)
   opens Detailed Statistics screen directly. SEASON banner = year review,
   separate destination (build simple year-review screen in same style or
   honest summary from history; do not route Statistics to it).
6. Hide bottom nav bar on pushed screens (Detailed Statistics, detail, See-all,
   settings subpages) like reference; keep content padding so nothing is
   covered (donut was under bottom bar).
7. Achievements count showed 11 of 18 vs Cinopsys 16 of 18 — thresholds are
   ours; tune so a library of Rohit's size lands close, label honestly.
Deliver alpha3 (2.0.0-alpha3, versionCode 4), screenshot QA at 360dp with
seeded FULL-size data counts (606/6098) + long titles, push source, release
Latest, report fix-by-fix. Alpha until Rohit re-checks.

## Alpha4 fixes from Rohit's alpha3 screenshots (2027-01-01 19:38)
1. WATCHING TAB EMPTY (In Progress 0) — bug. Derive in-progress from watched
   shows with watched episodes < aired_episodes (exclude dropped/completed),
   sorted recently watched/aired; fetch next episode via
   /shows/{id}/progress/watched (next_episode) for candidates, cache it.
   Must show e.g. 12 Monkeys S02E09, Harry Potter, Apothecary Diaries with
   progress x/y, to-watch count, mark-watched check that advances next ep.
2. Profile stat cards (Episodes / Show time / Movies) tap -> Detailed
   Statistics. REMOVE streak row, This week row, SEASON year-review banner
   from profile entirely (Rohit: remove them). Statistics tab still opens
   Detailed Statistics. Fix sticky profile tab bar overlapping status bar
   (top inset) and bottom bar covering All/Movies/Shows segmented control
   (bottom padding). Achievement tiles: shield style like reference, not
   huge grey squares.
3. Detailed Statistics loads with jitter — precompute stats once per sync,
   cache result, render from cache instantly, skeleton/shimmer only on first
   compute, no layout shift as cards appear. Histogram: all bars share one
   baseline, equal widths/gaps, counts above, labels below, symmetrical.
4. See-all Watched grid weird: 2 huge columns -> 3 columns, smaller posters/
   type/badges like Cinopsys rails. Same for Watchlist/Favourites/Ratings.
5. EPISODE WATCHED MARKING missing: season episode rows for watched episodes
   (e.g. Apothecary S01E01-05) must show filled green check; unwatched outline
   circle. Source: /shows/{id}/progress/watched seasons/episodes completed
   flags (fetch on detail open, cache). Tap toggles watched via /sync/history
   (+remove) and updates UI + progress + Watching tab. Also fix episode row:
   title not truncated to 1 short line (allow 2 lines / smaller font), date +
   runtime one line ("22 Oct 2023 · 23 min" not wrapping "min").
Deliver alpha4 (2.0.0-alpha4, versionCode 5), QA screenshots 360dp incl.
Watching with in-progress items, profile without streak/week/season, stats
histogram, 3-col see-all, episode rows watched/unwatched. Push, release Latest.
6. CALENDAR UPCOMING EMPTY (Rohit alpha3 screenshot): Shows>Calendar>Upcoming
   shows "Nothing scheduled" but Cinopsys reference shows Tomorrow/Next week
   (Black Clover S02E14, Harry Potter S01E03, The Pitt premiere). Fix: fetch
   /calendars/my/shows/{start}/{days}?extended=full,images for a wide window
   (e.g. -30d..+90d) AND /calendars/my/watchlist/... merge, group Upcoming
   (Tomorrow, Next week, later dates) and Released (Last 7/30 days) like
   reference, premiere/mid-season badges, poster rows, tap -> show detail.
   Movies calendar similarly /calendars/my/movies + watchlist movies.
   Verify endpoint/date format against live Trakt via connector helper.

## Alpha5 fixes from Rohit's alpha4 screenshots (2027-01-01 20:22)
1. POSTERS NOT LOADING in Watching (all grey) — progress/in-progress items
   lost image URLs; carry poster from watched show into in-progress item,
   backfill applies to Watching too, Coil load with placeholder only transient.
2. WATCH HISTORY 0 items + profile Episodes 0, Show time 0m, Movie time 0m —
   alpha4 history/stats regression. Diagnose (cache keys/parsing/pagination),
   restore full history (~6,700 entries), episodes 6,098, show time 138d 11h,
   movie time 57d 4h. Never paint zeros when cache/sync incomplete: show
   syncing state, keep last-good totals.
3. REARRANGE STATS cards to Cinopsys order: Episodes, Show time, Movies as
   the visible row (reference order); extra cards (Movie time, Shows) after,
   values correct. Detailed Statistics order match reference screenshots.
4. REMOVE ACHIEVEMENTS from app entirely: profile section, Achievements tab,
   see-all, counters. Profile tabs become Statistics / Ratings / Watch
   History / Watched / Watchlist / Favourites.
5. Watching list correctness: exclude dropped shows (Bhay was dropped);
   every row shows real next episode SxxExx + title (not generic
   "Next episode"); caught-up shows (60/60, 0 to watch) show next air
   date / "Caught up" state like Cinopsys, not a mark-watched check for an
   unaired episode. Count In Progress should match Cinopsys logic.
6. Bottom bar covering list/profile content — bottom padding everywhere.
Deliver alpha5 (2.0.0-alpha5, versionCode 6), QA screenshots, push, release.

## Alpha6 fixes from Rohit's alpha5 screenshots (2027-01-01 21:18)
1. HOME Up Next includes dropped shows (Ozark, The Mentalist, Key & Peele) —
   exclude dropped everywhere (Home, Watching, recommendations), using
   persisted dropped keys so a failed fetch can't resurrect them. Home rows
   also show generic "Next episode" — real SxxExx + title everywhere.
2. CAUGHT-UP shows (Apothecary 60/60, Black Clover 183/183, Harry Potter 2/2)
   must NOT be in Watching/In Progress list. Watching = only shows with
   aired unwatched episodes remaining. (Calendar still shows their upcoming.)
3. DETAILED STATISTICS fully interactive: All Time/Monthly/Yearly/Weekly tabs
   actually switch data; period selector (month/year/week picker) works;
   filter icon opens working filter (All/Movies/Shows) applying to every
   card; charts/cards tappable where reference implies (genre/studio/face/
   decade/rating bars -> filtered See-all list; most played/highest rated/
   recently watched -> detail; heatmap day tap shows that day's watches).
   No dead controls anywhere in stats.
4. Library header: list must not scroll under Movies/Shows/Lists + sub-tabs
   (solid/sticky header background), bottom padding so pill doesn't cover rows.
Deliver alpha6 (2.0.0-alpha6, versionCode 7), QA screenshots, push, release.

## Alpha7: multiple ratings on detail page, NO api key (Rohit 2027-01-01 21:50)
Cinopsys detail shows ratings pills row: Trakt 7.8 | IMDb 7.8 | Metacritic 64
| Rotten Tomatoes 82 (The Chaser screenshot). TrackIt only had Trakt.
Verified keyless sources live 2027-01-01:
- Streamx scores: GET https://api.streamx.qzz.io/scores/{movie|show}/{imdb_id}
  -> imdb.rating, rottenTomatoes.critics {score, averageRating, reviewCount},
  metacritic.critics.score. The Chaser tt1190539: IMDb 7.8, Metacritic 64,
  RT average 6.6 (score % null). Shawshank: 9.3 / 82.
- Cinemeta fallback IMDb: https://v3-cinemeta.strem.io/meta/{movie|series}/
  {imdb_id}.json -> meta.imdbRating (12 Monkeys 7.7, Chaser 7.8).
Implementation: IMDb id from Trakt ids; fetch Streamx first, Cinemeta fallback
for IMDb; VALIDATE returned title/year matches detail title/year before
showing RT/Metacritic (wrong-match guard); cache per title (Room/prefs, 7d);
pills row scrollable like Cinopsys with source badge + score (Trakt pink,
IMDb yellow, Metacritic, RT tomato; RT shows % when score present else
average/10 — never invent a %); hide missing pills, loading shimmer pill;
tap pill opens source page. Works for movies and shows. No key, no settings.
Deliver alpha7 (2.0.0-alpha7, versionCode 8), QA detail screenshots with
seeded ratings, push, release Latest.

## Alpha7 addendum: tablet (Pad 5) layout + histogram labels (2027-01-01 21:51)
Rohit tablet photos: totals correct but (1) histogram count labels clipped
by bars (95 reads "05", tops cut), (2) stat cards stretched full width with
empty space, second row short, (3) bottom pill stretched across tablet,
avatar oval, covers content, (4) Watch History backdrop cards oversized,
histogram columns too spread. Fix: histogram label above bar with reserved
space, no clipping phone+tablet; tablet max content width / grid stat cards
equal widths; bottom pill centered fixed max width, round avatar; history
cards sized like phone proportions on tablet; QA at tablet width (~1280dp
landscape / 800dp portrait) screenshots in addition to 360dp.
Alpha7 addendum 2: section-header chevron (∨ beside Watch History/Watched)
looks like stray ^ mark — replace with proper aligned expand/collapse chevron
icon, rotates on collapse, consistent size/placement on all section headers.
Alpha7 addendum 3: icons before Watch History / Watched section headers look
odd/cluttered — replace with clean consistent icons matching reference style
(or remove where reference has none), uniform size/alignment all headers.

## Alpha8 (Rohit 2027-01-02 06:36) — tracking first
1. IN PROGRESS TRACKING NOT WORKING PROPERLY — core purpose. Audit app logic
   against live Trakt data for Rohit's account (connector in
   ~/workspace/custom-connectors/custom.trakt): membership (started, not
   dropped, aired-unwatched remaining), watched/total counts, next episode
   SxxExx+title+air date, sort orders (recently aired/watched/added),
   mark-next advances instantly + persists + syncs, marking in detail/episode
   list reflects in Watching/Home immediately, pull-to-refresh + refresh on
   resume, specials (S00) not blocking next, progress cache invalidation
   after writes, shows with unaired next not stuck. Fix every discrepancy found.
2. DETAIL PAGE SLOW: render instantly from library/cache data (poster, title,
   synopsis, user state), fetch cast/seasons/related/ratings in parallel
   async non-blocking, lazy below-fold sections, right-sized images, no
   sequential waterfall. Measure/verify structure.
3. RATINGS COVERAGE (only some items): add fallbacks — Cinemeta IMDb always,
   AniList score for anime, TVMaze rating for shows, Wikidata RT/Metacritic
   where present; keep title/year validation, cache, hide missing.
4. MOCTALE METER: public pages moctale.in/content/{slug}-{year}; meter =
   Perfection/Go For It/Timepass/Skip % + votes (Drishyam 80% Perfection).
   Fetch page, parse meter (JSON-LD/meta/embedded data), slug from title+year
   with search fallback, validate title/year, cache 7d, pill "Moctale 80%
   Perfection" + breakdown bars section on detail, tap opens Moctale page.
   Note: moctale.in returned 403 to VM python UA — test header variants;
   if blocked, graceful hide (never fake), report honestly.
Deliver alpha8 (2.0.0-alpha8, versionCode 9), QA, push, release Latest.

## Alpha9 (Rohit 2027-01-02 09:46, screenshots + Cinopsys settings video)
1. INDIAN/REGIONAL ratings coverage: Aakasamlo Oka Tara shows only Trakt 8.4,
   M 33, You 8 — no IMDb etc. International titles get all. Fix coverage for
   Indian titles (IMDb via Cinemeta by imdb id from Trakt ids — check why it
   missed: missing imdb id? title/year validation rejecting? cache v2 empty?).
   Test sample: Aakasamlo, Drishyam, Aavesham, Manjummel Boys, Dhurandhar.
2. MOCTALE: NO pill. Whole Moctale Meter SECTION below ratings row on detail:
   headline verdict % + Perfection/Go For It/Timepass/Skip bars + votes.
   (Fetch still Cloudflare-conditional; section shows meter when fetch works,
   otherwise section with link-out — no pill in ratings row either way.)
3. PRIMARY METADATA = TMDB, NOT Trakt (Rohit: Cinopsys "Use Trakt for
   metadata" OFF). Display metadata (title/overview/poster/backdrop/logo/
   cast/genres/runtime) from TMDB-derived keyless sources (Cinemeta/Metahub/
   Streamx meta by IMDb/TMDB id), Trakt only for library/tracking/sync.
   No API key for Rohit. Settings toggle "Use Trakt for metadata" like
   Cinopsys, default OFF.
4. SETTINGS parity with Cinopsys video (functional, no dead toggles):
   Sync & backup (Trakt active w/ pending/last sync/instant sync/sync
   deletions/force sync/usage/sign out; confirm deletions; local backup
   folder + automatic + back up now/browse; Drive backup if feasible),
   Import & export (import TV Time/Trakt/Simkl/Letterboxd/IMDb/any file;
   export Letterboxd CSV, spreadsheet CSV, TrackIt backup JSON),
   Appearance & display (Theme Light/Dark/AMOLED/System actually applies;
   accent color palette + wallpaper + per-service; seasonal themes; app
   icon variants; Liquid Glass; background gradients; status badges
   toggles; widget opacity; haptic feedback) — achievements stay REMOVED,
   Customization (default tab/category, content types reorder+toggle,
   reorder action buttons/progress tabs/profile sections/ratings/detail
   sections — drag or up/down, persisted, applied),
   Language & region (language, region India, 24h, anime title language,
   ignore articles in sort), Tracking & content (show specials, track
   progress as, hide caught up), Integrations (Stremio/Nuvio/Plex buttons
   on detail, in-app trailer playback, use Trakt metadata toggle),
   Push notifications (upcoming movies/episodes, on-hold, watchlist not
   started, when to notify, availability, followed people, now playing —
   scheduled via WorkManager where feasible), Privacy (crash/analytics
   toggles stored), Storage (clear image cache works), Support/about.
   Providers Simkl/MDBList/WeTrakr: list as in reference; connect only if
   real keyless OAuth possible, else honest "not connected" state.
Deliver alpha9 (2.0.0-alpha9, versionCode 10), QA phone+tablet settings/
detail/meter screenshots, push, release Latest. No regressions: tracking,
totals, stats interactive, achievements absent.

### Alpha9 delivered 2027-01-02 (awaiting Rohit device check)
- APK ~/workspace/your_files/TrackIt-v2.0.0-alpha9.apk, 15,112,972 B,
  SHA-256 46cac918...c69f, versionCode 10, same signing cert
  f672662c...95e. Source pushed android/ commit a430d72; release
  v2.0.0-alpha9 Latest (parent to attach APK asset via browser).
- QA: 47 tests pass (35 Robolectric screenshots shots9/ phone 360dp +
  tablet, 12 logic). Regression: Watching In Progress only (caught-up
  hidden by default), totals 606/6,098, stats interactive, achievements
  absent, light theme profile readable.
- Diagnosis: Aakasamlo IMDb empty upstream in Cinemeta (tt33044571
  present); "M 33" was bogus Pendulum Metacritic page from Streamx for
  all 5 Indian sample titles — per-source URL-slug guard + cache v3 +
  24h TTL when IMDb missing + imdbapi.dev fallback.
- Moctale: no pill; Meter section below ratings (headline % + 4 bars +
  votes), Cloudflare-conditional, honest link-out card when blocked.
- Metadata: TMDB-derived keyless (Streamx meta/Cinemeta/Metahub) primary,
  "Use Trakt for metadata" default OFF; anime title language applied on
  detail via AniList variants; Metahub poster fallback in backfill.
- Settings parity implemented functional (sync/backup local, import/
  export real formats, theme/accent/seasonal/icon/glass/badges/widget,
  customization reorders applied, language/region, tracking,
  integrations, notifications WorkManager, privacy, storage, support).
  Simkl/MDBList/WeTrakr/Drive honest not-connected.
- Honest gaps: Moctale fetch may still be Cloudflare-blocked on device;
  Aakasamlo IMDb until upstream backfill; language labels stay English;
  followed-people/now-playing notifications stored, nothing sends;
  Home/Lists inferred; no streaming providers; Faces/Studios missing;
  tablet centred not two-pane.

## Alpha10 (Rohit 2027-01-02 10:18) — launch-breaking first
1. APP ICON CHANGE BREAKS LAUNCH: after changing icon app won't open.
   Fix launcher-alias switching safely (enable new before disabling old,
   exactly one MAIN/LAUNCHER alias enabled, DONT_KILL_APP, verify manifest);
   if unsafe on Realme launcher, remove icon variants rather than break
   launch. Alpha10 install must also RECOVER a broken alpha9 install
   (default alias re-enabled on update/first run).
2. BACK GESTURE in Settings jumps to Profile instead of one page back.
   Proper back stack: settings subpage -> settings root -> profile;
   predictive back; same audit detail/see-all/stats nested screens.
3. ALL RATINGS for Aakasamlo Oka Tara (only Trakt again): he wants all.
   Exhaust keyless sources live-tested for tt33044571 + Indian sample:
   Cinemeta, Streamx, imdbapi.dev, IMDb GraphQL, Letterboxd page rating,
   TMDB score via Streamx meta, Wikidata, AniList/MAL where relevant.
   Show every rating that genuinely exists; report per-source result for
   Aakasamlo specifically. No bogus M33 return, no invented scores.
4. MOCTALE METER WHOLE: Rohit says a build 3-4 days back brought whole
   meter in. Route: in-app WebView load of moctale.in/content/{slug}-{year}
   (JS challenge passes like a browser), extract meter from DOM/embedded
   JSON, cache; fallback direct fetch; section below ratings, no pill.
   Verify parser against saved/search-index page structure; device result
   is the proof, report honestly.
Deliver alpha10 (2.0.0-alpha10, versionCode 11), QA, push, release Latest.
Alpha10 addendum: Rohit changed MORE settings — any may cause won't-open,
not only icon. Audit EVERY alpha9 setting for startup crash (theme/accent/
seasonal/liquid glass/gradients/icon/default tab/category/content types
hide+reorder/all reorders/language/region/backup folder/notifications/
widget opacity/status badges). Defensive startup: validate all prefs on
launch, fallback defaults on invalid, no crash loop, recover broken alpha9
state on alpha10 install without data loss. Logic tests with poisoned prefs.
Alpha10 addendum 2: Rohit changed AMOLED theme + Liquid Glass (glass),
doesn't remember all. Audit those two FIRST for startup crash; alpha10 must
open with AMOLED+glass prefs already set from alpha9 (test seeded prefs).

### Alpha10 delivered 2027-01-02 (awaiting Rohit device check)
- APK ~/workspace/your_files/TrackIt-v2.0.0-alpha10.apk, 15,123,732 B,
  SHA-256 f9188982...f158, versionCode 11, same signing cert
  f672662c...95e. Source pushed android/ commit 242c44a; release
  v2.0.0-alpha10 Latest (parent to attach APK asset via browser).
- Launch crash root cause: notif_watchlist key collision (Boolean
  toggle vs String snapshot in persistSnapshots) — AMOLED/Liquid
  Glass innocent. Keys renamed + migrated; PrefsSanitizer before any
  typed read (MainActivity/Store/workers/widget): type-checks,
  allowlists, order repair, content_hidden >=1 of Movies/Shows,
  widget_opacity finite/coerced, backup_folder content:// only.
  Never clears prefs/tokens.
- Icon variants removed (aliases + settings rows + resources);
  MAIN/LAUNCHER on MainActivity — recovers broken alpha9 on update.
- Back: Settings BackHandler subpage->root, search closes first;
  enableOnBackInvokedCallback=true; reverse slide on pop.
- Ratings: Letterboxd /5 + RT audience % direct-page pills
  (reorderable), RT critics % direct, Wikidata SPARQL slug resolver
  P1258/P6127/P1712 by P345 cached hard, cache v4. Aakasamlo gets
  Trakt+Letterboxd 3.47/5+RT audience 96%+You; IMDb/Metacritic/
  RT-critics legitimately absent upstream, pills hide.
- Moctale: hidden WebView (JS on) load + innerText extraction,
  loose+strict parser, title/year validated, 7d cache, timeout
  link-out, JSON-LD single-score fallback labelled, no pill.
- QA: 62 tests pass (20 logic incl. poisoned-prefs matrix + LB/RT/
  Moctale parsers, 3 Robolectric alpha10: seeded broken prefs
  Store+relaunch, single-launcher manifest, settings back stack;
  39 screenshots shots10/ phone+tablet incl. Aakasamlo pills+meter,
  settings appearance no-icon, AMOLED seeded launch). Regression:
  In Progress only, totals 606/6,098, stats interactive,
  achievements absent.
- Honest gaps: Moctale WebView + Letterboxd/RT direct fetches not
  device-verified (parsers tested on sample text; live values from
  audit); Aakasamlo IMDb until upstream backfill (24h retry);
  Home/Lists inferred; no streaming providers; Faces/Studios
  missing; tablet centred not two-pane.

## Parked for next build (Rohit 2027-01-02 10:50)
Change app launcher icon to the monochrome variant that was in alpha9 icon
options. No icon settings page. Do in next alpha build, not a standalone rush.

## Alpha11 (Rohit 2027-01-02 10:54)
1. AVAILABILITY India, EVERY source: free / subscription / rent / buy, all
   providers with prices where available, provider logos, tap opens provider/
   JustWatch. Keyless routes to live-test: JustWatch GraphQL
   (graphql.justwatch.com, country IN), Streamx streaming endpoint, TMDB
   providers via mirrors. Dedupe, group by Free/Stream/Rent/Buy, region IN
   from settings. Cache, honest empty state.
2. BOX OFFICE on detail: international movies USD, Indian movies INR
   (origin country decides; show both if both known). Budget + box office +
   opening where available. Keyless: Wikidata P2142/P2130, Wikipedia infobox,
   Streamx meta, Box Office Mojo, Sacnilk for Indian (Rohit's preferred
   source). Label source, never invent, format cr/lakh for INR, $M/B USD.
3. REMOVE "In lists" section from detail page entirely.
4. FRANCHISE / CINEMATIC UNIVERSE section: if part of franchise/universe,
   show other items (poster rail, watched state, tap to detail) + watch
   order (release order list, chronological where known e.g. MCU). Sources:
   TMDB collection via Streamx/Cinemeta/Wikidata series/franchise, Trakt
   related as fallback only. Test: Avengers/MCU, Harry Potter, Drishyam,
   One Piece films, 12 Monkeys (none).
5. Monochrome launcher icon (parked item), no icon settings.
Deliver alpha11 (2.0.0-alpha11, versionCode 12), QA detail screenshots
(Indian + international + franchise), regression, push, release Latest.

### Alpha11 delivered 2027-01-02 (awaiting Rohit device check)
- APK ~/workspace/your_files/TrackIt-v2.0.0-alpha11.apk, 15,172,872 B,
  SHA-256 99bbd407...608f, versionCode 12, same signing cert
  f672662c...95e. Source pushed android/; release v2.0.0-alpha11
  Latest (parent to attach APK asset via browser).
- Where to watch: JustWatch GraphQL apis.justwatch.com (country from
  region setting, default IN), exact type+year+title match, grouped
  Free/Stream/Rent/Buy/In cinemas, dedupe package+type (rent/buy keep
  cheapest + HD labelled), provider logos, deeplink>web>JustWatch tap,
  Streamx streaming fallback only on no JW match, 24h cache (6h empty),
  honest empty state. No API key.
- Box office (movies only): Wikipedia infobox primary (QID via
  haswbstatement:P345), Wikidata P2142/P2130 fallback (preferred/
  worldwide/max same currency), Sacnilk probe for Indian-origin with
  Sacnilk worldwide preferred + India net/opening, budget Wikipedia.
  Currency never stripped, source labelled per figure, 7d cache.
- In lists removed entirely (UI + fetch + order defaults; sanitizer
  drops it from saved orders, new sections insert at default spots).
- Franchise/universe: Wikidata P179 + series P527/P1545 + reverse
  haswbstatement:P179 merge, film filter Q11424, narrow rail +
  universe rail when genuinely larger, P155/P156 chain fallback,
  poster rail with watched checks + numbered Release-order list
  (chronological not faked), tap resolves via library/Trakt IMDb
  search, 30d cache, hides when none.
- Monochrome launcher icon is THE icon (black/white adaptive +
  monochrome layer, round too); no icon settings. Login mark matches.
- Circle-ready: fresh onboarding (device-code login + browse-trending
  skip), blank name/avatar defaults, empty library/home/profile/stats/
  watching/calendar states, zero-account stats honest (donut/histogram
  empty states, no NaN), share-app entry (profile icon + Settings >
  Support) sharing the GitHub latest-release link, first-sync
  indicator with status.
- Trakt Production app 302319: embedded PUBLIC client ID switched to
  y9mwbpcg0b3u1x5a2h1p7y7n8m6i8z8t (public identifier, not a secret;
  PKCE/device-code, no secret). Old dev-app tokens: client-id marker
  prompts ONE re-login preserving local data/settings/cache; 401s try
  one refresh + retry before prompting. WARNING: live device-code
  check 2027-01-02 returned 401 invalid_client "client not found"
  for the production ID (old dev ID returned 200 with same request),
  so production login may fail until Trakt activates the app or the
  ID is corrected — Rohit to verify app 302319 in Trakt settings.
- QA: 37 logic/manifest tests + 3 alpha10 regression + 49 Robolectric
  screenshots shots11/ (Indian availability+box office phone+tablet,
  Endgame franchise, fresh login, empty library/home/profile/stats
  phone+tablet, AMOLED seeded launch, settings back, In Progress
  only, totals seeded 606/6,098, ratings + Moctale intact,
  achievements absent, In lists absent). Gradle test worker loopback
  is blocked in this VM; tests run via direct JUnitCore classpath.
- Honest gaps: JustWatch/Sacnilk/Wikidata live paths not device-
  verified (parsers unit-tested on research samples; seeded shots);
  Sacnilk summary regex may miss layout variants; franchise posters
  via Metahub may 404 for obscure members; production Trakt ID live
  check failing as above; Home/Lists inferred; Faces/Studios missing;
  tablet centred not two-pane.

### Alpha12 crash fix (Rohit 2027-01-02 11:26: ANY movie closes on open)
- Named Satluj (tt28089784) + The Chaser (tt1190539), then ANY movie.
  Live payloads for both fetched and parser-tested: JustWatch (Satluj
  empty offers; Chaser Prime SD/HD dupes), Wikidata/Wikipedia box
  office (Satluj budget $4.5M; Chaser $2.6M/$35.8M), Streamx/Cinemeta.
  No parser reproduced a throw — exact device exception unconfirmed.
- Most likely class: uncaught exception in a parallel detail
  launch{} (ratings/Moctale/availability/box office/franchise/
  metadata/Trakt) propagating out of LaunchedEffect, and/or hidden
  Moctale WebView renderer death (default = process kill; no
  onRenderProcessGone before alpha12).
- Defenses: safeLaunch guards EVERY detail launch; every enrichment
  fetcher wrapped (failure = hidden/empty section, recorded);
  onRenderProcessGone on Moctale + trailer WebViews; Moctale % clamped
  0-100 + bar fraction clamped; cast/franchise duplicate-key guards;
  groupOffers !! removed; EnrichCache write guarded; empty infobox
  field no longer swallows next line (Chaser budget bug found by test).
- CrashLog: uncaught handler records last crash synchronously;
  guarded section failures recorded too; Settings > Support shows
  Share/Clear crash log (nothing sent unless user shares).
- QA: 98 tests pass (Alpha12 live-shaped + poisoned parsers, Alpha11/
  10/Logic regression, 51 Robolectric screenshots shots12/ incl.
  Satluj phone + Chaser tablet detail). Alpha until device check:
  open Satluj, The Chaser, any movie; if anything still closes,
  Settings > Support > Share last crash log.

## Alpha13 (Rohit 2027-01-02 12:28) — universe explorer + live comments
1. COMMENTS LIVE: real Trakt comments (users/avatars/dates/likes/replies/
   spoiler flags), refresh, sort newest/most-liked, post/reply/like/edit/
   delete own, spoiler toggle + confirm before posting spoiler, accurate
   count from pagination. No empty comments section in detail scroll;
   Comments button always reachable so composer works even at zero;
   badge only when count > 0.
2. CINEMATIC UNIVERSE EXPLORABLE + ACCURATE: alpha11 Wikidata rail was
   inaccurate on Doomsday (ordinal sort put it after Endgame; capped
   members). Alpha13 curated universes: tap universe -> full-screen
   explorer with EVERY project grouped by phase/saga/era, watched state,
   tap to detail, correct full watch order (release; chronological toggle
   where data supports — MCU = Marvel Disney+ timeline order). DC split:
   DCEU / DCU / Reeves Elseworlds / Joker / Nolan / Burton-Schumacher /
   Arrowverse / DCAU — a project shows ONLY its own universe (The Batman
   != DCEU/DCU, Man of Steel = DCEU, Superman 2025 = DCU). MCU through
   Doomsday (after Thunderbolts*/First Steps/Brand New Day) + Secret Wars
   labelled upcoming. Non-curated titles keep Wikidata fallback (year-first
   sort, higher caps, cache v13 invalidates inaccurate alpha11/12 cache).
Deliver alpha13 (2.0.0-alpha13, versionCode 15), QA phone+tablet universe
explorer + Doomsday + DC cases + comments/zero-comments, push, release.
3. SIMKL (Rohit approved 12:38, safety 12:39, client ID 12:58): connect
   beside Trakt (no logout), Auth V2 device/PIN flow (live-verified:
   POST /oauth2/device works with the registered ID; legacy /oauth/pin
   rejects it as an OAuth 2.0 app), scope media:read media:write,
   refresh token stored. Safety: Trakt primary, additive only, preview
   counts + confirm before initial upload, auto local backup first,
   empty Simkl = no-op locally, union merge ongoing, deletions only by
   explicit action in TrackIt, disconnect option, direction/status
   shown plainly in Settings > Sync & backup.
4. ANIME FILLER (12:44): Canon/Filler/Mixed/Recap episode badges on
   show detail + In Progress next episode, hide-filler filter + setting,
   filler % on show. Sources keyless, one per show, labelled:
   AnimeFillerList (table + quick-list parse) first, Jikan/MyAnimeList
   fallback. Badge only — never auto-skip/delete.
5. BOX OFFICE (13:10): section never hidden silently for movies.
   Sacnilk India net/opening for ANY released movie (Doomsday US film
   included; Sacnilk worldwide only replaces for Indian-origin, since
   its Hollywood "worldwide" is India gross), Wikipedia title-search
   fallback (Ramayana variants), cache v13 busts pre-release negative
   caches, 24h cache, honest note (Box office after release / no data
   yet) when figures missing.
6. MOCTALE SLUGS (13:12): slug variants (part 1 <-> part one, X-Men
   hyphen, & dropped/and, article, colon subtitle, Trakt slug, year/no
   year), title/year validation numeral-normalised, site-search
   fallback, corrected slug cached, link-out = validated URL or site
   search only (never guessed content-not-found). Sample hit rate
   13/15 -> 15/15 on verified real slugs.

## Alpha14 (Rohit device verdict on alpha13, 2027-01-02 14:10)
1. REMOVE Simkl + other providers beside Trakt entirely (UI/settings/
   sync code deleted; MDBList/WeTrakr rows gone). Trakt only.
2. MOCTALE root causes: canonical meter string is comma-format
   ("Perfection, 87%") in aria-label/RSC script — alpha13 regex
   required comma-less visible text and stripped scripts/attributes,
   destroying it; detached 0x0 WebView + third-party cookies off +
   spoofed UA failed Cloudflare; search fallback plain-HTTP 403.
   Fix: raw snippet parse, attached near-invisible WebView, 3rd-party
   cookies, default UA, single-flight poll, in-WebView search,
   year±1 slugs, cache v14, 1h negative.
3. BOX OFFICE root causes: infobox &nbsp; broke scale parsing
   ($1.71B -> $1.71); Sacnilk regex matched nav text; single-shot
   429s. Fix: nbsp, anchored ₹Cr summary parse, retry, parallel
   Sacnilk candidates, contact UA, cache v14.
4. FILLER root cause: "Filler Episodes" matched inside "Mixed
   Canon/Filler Episodes" — pure filler never parsed. Fix anchored
   labels + bundled AFL snapshot (Naruto/Shippuden/One Piece/Black
   Clover/Bleach/Boruto) + header % chip + next-episode warning.
5. UNIVERSE redesign: poster timeline rails per phase, progress
   ring, numbered posters, watched dim+check, current ringed,
   upcoming muted, grid toggle.

## Alpha15 (Rohit alpha14 check, Iron Man 2 screenshot 2027-01-02 14:58)
Fillers GOOD, keep. Bugs: Moctale headline-only ("97% on Moctale,
breakdown unavailable") on some items; no box office on Iron Man 2.
Root causes: (1) Moctale extract() accepted JSON-LD single score on
first poll and finished — breakdown never awaited; parser also
required "x/y Votes" and headline-only result was positive-cached
7 days. Fix: pendingSingle + keep polling ~18s, all script/aria
occurrences extracted, votes-less breakdown accepted if cats sum
~100, single-only cache ignored/refetched, cache v15.
(2) Box office section rendered only when fetch fully completed
incl. Sacnilk (4 candidates x retries, slowest source) — absent
while loading/failed; empty note cached 6h. Fix: section always
for movies with loading state, Wikipedia/Wikidata partial publish
before Sacnilk, parallel Wikidata+Wikipedia search, Sacnilk 8s
timeout, cache v15, no cache when no source responded.
QA: 72 unit tests (Alpha15/14/13/12/11/Logic) pass; Iron Man 2
infobox $170M/$623.9M fixture; release Latest, parent attaches APK.

## Alpha16 (Rohit alpha15 check, Ramayana screenshot 2027-01-02 15:13)
1. RAMAYANA box office "No data": Wikipedia article is
   "Ramayana (2026 film)", Trakt title "Ramayana: Rise of a Legend"
   — matcher required candidate start with full subtitled title.
   Sacnilk slug Ramayana_Part_1_2026 unreachable + parse required
   full title in page. Fix boxOfficeTitleVariants (subtitle-drop,
   Part 1/One/I), wikipediaTitleMatches with year guard, Sacnilk
   candidates take(8), variant title validation, cache v16.
   Live figures: budget ₹2000–2191 cr, gross ₹1882–1954 cr
   (Wikipedia), Sacnilk WW ₹1,957.43 cr / India net ₹1,102.29 cr.
2. GHOST overlay: Moctale WebView alpha 0.02f rendered login page
   translucent over detail. Alpha exactly 0, transparent bg,
   non-clickable/focusable/a11y-hidden. Trailer WebView destroyed
   on dismiss.
3. MOCTALE hit rate: persistent warmed WebView session (one per
   process, clearance reused, mutex-serialised), warmUp on detail
   open, 6 slug variants + site search + second pass in same
   session, positive cache 14d, negative 15min, "Loading meter…"
   state. Direct fetch measured 0/20 titles (Cloudflare 403) —
   WebView clearance is the limiter; slug sample verified via
   search index (Drishyam/Maharaja/Dhurandhar/Iron Man 2/
   Interstellar/Black Clover/One Piece first-variant slugs live).
QA: 79 unit tests pass (Alpha16/15/14/13/12/11/Logic, JUnitCore
direct). Release v2.0.0-alpha16 Latest, parent attaches APK.

## Alpha17 (Rohit 2027-01-02 15:27: single public box-office source + real-time Sacnilk)
1. TMDB PRIMARY: budget/revenue parsed from TMDB-derived meta
   mirrors (Streamx meta, Cinemeta, tmdb.elfhosted.com) labelled
   TMDB when present. Live check: none of the keyless mirrors
   expose budget/revenue today (moviedb_id only), themoviedb.org
   403, api needs key — parser ready, Wikipedia fallback,
   Sacnilk India merge, Wikidata last. No invented figures.
2. SACNILK LIVE section: India nett/gross, worldwide, overseas,
   opening day, latest day + day count, day-wise recent table,
   verdict if given, updated timestamp, est. marked. Summary +
   table parse verified live Doomsday/Ramayana/King/Dhurandhar/
   Drishyam. Sacnilk worldwide replaces gross only Indian-origin
   (Hollywood page worldwide = India gross).
3. Refresh: pull-to-refresh on detail + refresh icon bypass
   cache; 3h cache running films (<120d), 24h old,
   stale-while-revalidate.
QA: 59 unit tests (Alpha17/16/15/14/13/Logic) pass incl Moctale
regression in Alpha16. Release v2.0.0-alpha17 Latest, parent
attaches APK.

## Alpha18 (Rohit 2027-01-02 18:29-18:37: TMDB primary, don't break anything)
1. TMDB API primary (embedded read token, optional own-token override in
   Settings > Integrations): detail metadata/tagline/runtime/genres/
   status/companies/countries/languages/keywords, posters w500/backdrop
   original/logos, cast+crew photos/characters, seasons + episode
   stills/runtimes/overviews, release dates by country, watch providers
   IN merged with JustWatch, collection franchise fallback,
   recommendations+similar (resolved to Trakt on tap), videos/trailers,
   image galleries, external IDs. Box office budget/revenue from TMDB
   first (labelled TMDB, 24h cache), Sacnilk live India merge stays,
   Wikipedia only if TMDB zero. Live: Odyssey $250M/$1.81B, Doomsday
   $400M/$1.68B, Ramayana $260M/$209M, Iron Man 2 $200M/$623.9M,
   Drishyam, 12 Monkeys S3, Iron Man collection, IN providers.
   TMDB failure -> existing Trakt/keyless sources, never blank detail.
   Attribution "Data from TMDB" in detail facts + Support.
2. Version text dynamic from installed package (footer stuck alpha12;
   BuildConfig generation blocked by VM javac worker, PackageManager
   versionName is the same truth).
3. Library tab transition crossfade+clip+solid bg (slide ghost/overlap).
4. Lists load on every sync + Lists tab triggers load; last-good kept.
5. Pull-refresh spinner scoped to core sync, 25s timeout.
QA: 87 unit tests pass (Alpha18/17/16/15/14/13/12/11/Logic JUnitCore).
Regression: ratings/Moctale/comments/filler/universe/Sacnilk/stats/
settings code paths untouched except fallbacks above.

## Alpha19 (Rohit 2027-01-02 19:05: app breaking, taps late/no swipe)
PERFORMANCE. Bottlenecks: (1) sync parsed 606 movies+141 shows+6103
history+ratings+cached JSON on Main -> offMain(Default) parse, publish
on Main; (2) Library AnimatedContent composed both tab pages per
switch -> direct instant switch + horizontal swipe between sub-tabs;
(3) main tab slide composed both screens 300ms -> tab fade 90ms,
pushed slide 220ms; (4) poster decode 720x1080 for 60dp -> 360x540
(wide backdrop 1080x608), crossfade 120ms; (5) sorts/inProgress/
calendar recomputed every recomposition -> remember; (6) instantSync
force-refresh every resume -> 90s throttle; (7) detail fan-out ~10
parallel incl Moctale WebView+redundant keyless metadata -> stagger
Moctale 700ms/franchise 900ms/metadata 1200ms+skip if TMDB landed;
(8) OkHttp uncapped per client -> maxRequests 24/perHost 6;
(9) poster backfill 400 + full-list copy repaint -> 120, no copy.
QA: 89 unit tests pass (Alpha19..11+Logic JUnitCore). Release
v2.0.0-alpha19 Latest, parent attaches APK.

## Alpha20 (Rohit alpha19 check: not working smoothly still)
PERFORMANCE round 2. (1) R8 minify+shrinkResources ON with keep
rules (data/Room/Work/widget/Gson/Coil/Compose): material-icons-
extended unused icons stripped, dex 5.3MB, APK 15.4MB -> 2.7MB.
Size drop reported honestly; smoothness over heavy size.
(2) @Stable/@Immutable models; lazy keys completed (tabs/buckets/
skeleton) + contentType pools on Watching/Watched/history rows.
(3) Starfield brush remembered, stars 150->90 (full-screen canvas
redrew per recomposition); bottom pill shadow 24->8dp, bouncy
spring -> 180ms tween. (4) Coil tuned: 25% memory, 256MB disk,
ignore cache headers; Poster/CircleImage requests remembered.
(5) Incremental sync: /sync/last_activities gates full refetch
on refresh/resume/pull (unchanged + <6h = skip; changed/unknown
= full as before, last-good never erased). (6) Startup: duplicate
PrefsSanitizer removed, WorkScheduler deferred 3s past first frame.
QA: 91 unit tests pass (Alpha20..11+Logic JUnitCore); apksigner
same cert f672662c; vc22. Release v2.0.0-alpha20 Latest, parent
attaches APK. Screenshot QA not captured (Robolectric VM wiring).

## Alpha21 (Rohit 2027-01-02 19:52: "I want all of them" — smoothness + heavy)
R8 minify/shrink + all alpha19/20 perf fixes KEPT; size refilled with
working power, no padding: 17,069,355 B (~17.1 MB), vc23.
Bundled asset pack (tools/make_alpha21_assets.py, snapshot 2027-01-02,
refresh = re-run generator): TMDB rails (trending/popular/top-rated/
now-playing/upcoming/Indian/anime, 12 rails, 309 unique titles) with
280 local w342 posters (10.50 MiB) + 20 backdrops (1.17 MiB) +
dominant-colour placeholders; Home seed rails (Popular/Indian/Anime/
Top Rated/Now Playing/Coming Soon) + trending seed fallback, seed taps
resolve to Trakt; offline search index 4,481 titles (instant results
merged with Trakt search); TMDB box-office snapshot 100 movies
(fallback after live TMDB, before Wikipedia); AnimeFillerList snapshot
40 anime (after code-bundled 6, before live); fonts Inter 5 + Sora 3 +
Noto Sans Devanagari 3 (OFL, 1.08 MiB, typography+LocalTextStyle);
Lottie 6.7.1 + 4 authored animations (empty search/list, loading
orbit, caught-up confetti) in EmptyState; poster-collage splash.
Dex 2.52 MiB (R8, incl Lottie lib). Seed loads off-main, never blocks
first frame; empty live trending no longer erases fallback.
QA: 95 unit tests pass (Alpha21 new 4 + Alpha20..11/Logic JUnitCore,
real-asset parsing); apksigner same cert f672662c; installs over
alpha20. Release v2.0.0-alpha21 Latest, parent attaches APK.
Screenshot QA not captured (Robolectric VM wiring, as alpha14-20).
