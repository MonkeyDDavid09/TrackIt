# TrackIt

A personal movie and TV tracker for Android. Track what you've watched,
what you're watching, and what comes out next — with your library synced
to [Trakt](https://trakt.tv).

TrackIt uses Trakt but is not endorsed or certified by Trakt.

## Features

- **Trakt sync:** sign in with your Trakt account (device-code login) and
  your watched movies and episodes, watchlist, ratings, favourites, lists,
  dropped shows and watch history sync both ways. Marking an episode,
  rating a title or editing your watchlist in TrackIt updates Trakt.
- **In Progress:** shows you're mid-way through, with your next episode,
  progress and one-tap mark-watched. Dropped and caught-up shows stay out.
- **Library:** Movies / Shows / Lists with Watching, Watchlist, Watched,
  Calendar and Dropped tabs, sorting and filtering.
- **Calendar:** upcoming episodes and releases for your library.
- **Detail pages:** posters, backdrop, synopsis, cast and crew, seasons and
  episodes with watched marks, trailers, recommendations — plus ratings
  from Trakt, IMDb, Rotten Tomatoes, Metacritic, Letterboxd and AniList,
  the Moctale Meter, where-to-watch availability in India (free, stream,
  rent, buy), box office, and franchise / cinematic-universe watch order.
  No API keys to enter.
- **Profile and statistics:** your totals, ratings histogram, watch history,
  and detailed statistics with all-time / yearly / monthly / weekly views
  and filters.
- **Search and trending**, home-screen Up Next widget, notifications for
  upcoming episodes and releases.
- **Customisation:** themes (light, dark, AMOLED, system), accent colours,
  Liquid Glass, reordering of tabs, sections and ratings, default tab and
  category, status badges, and more.
- **Import and export:** import from Letterboxd, IMDb, TV Time, Simkl or a
  TrackIt backup; export Letterboxd CSV, a spreadsheet, or a full backup.
  Local-folder backups, automatic or manual.
- **Privacy:** tokens stored encrypted on your device, no ads, no analytics,
  no data sold or shared. See the
  [privacy policy](https://monkeyddavid09.github.io/TrackIt/privacy.html).

## Get it

- **Android APK:** download the latest `TrackIt-v*.apk` from the
  [releases page](https://github.com/MonkeyDDavid09/TrackIt/releases/latest).
  Source is in [`android/`](android/).
- **Web version:** https://monkeyddavid09.github.io/TrackIt/ — the original
  offline web tracker, still available.
- **Privacy policy:** https://monkeyddavid09.github.io/TrackIt/privacy.html

## Notes

- TrackIt is an independent project. It is not connected to Cinopsys or any
  other tracker app.
- TrackIt uses Trakt but is not endorsed or certified by Trakt.


## Android app & Trakt Production

TrackIt for Android lives in [`android/`](android/). It signs in with
Trakt's device-code flow using TrackIt's Trakt **Production** app
(302319). The embedded Trakt Client ID is a **public identifier, not a
secret** — auth is PKCE/device-code with no client secret in the app,
so anyone can download TrackIt and sign in with their own Trakt
account. Latest build:
https://github.com/MonkeyDDavid09/TrackIt/releases/latest
