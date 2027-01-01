# TrackIt

A small movie and TV tracker that runs in the browser. Mark episodes, keep a watchlist, rate titles and see what comes out next. No account is needed, and your data stays on your device.

## Features

- **Shows and anime:** follow a show and see your next episode and progress.
- **Episode tracking:** mark one episode, a whole season, or clear a season again.
- **Movies:** a watchlist and a watched list, with a 1–10 rating.
- **Discover:** search the built-in catalog and add titles to your library. You can also add your own titles.
- **Calendar:** upcoming episodes and releases for your library in the next 30 days, 60 days or 6 months.
- **Stats:** episodes and movies watched, time watched, top genres and your rating breakdown.
- **Offline:** works as an installed web app. Data is saved in the browser.
- **Backup:** export and import your library as a JSON file.

## Get it

- **Android APK:** download `TrackIt-v1.0.0.apk` from the
  [latest release](https://github.com/MonkeyDDavid09/TrackIt/releases/latest).
  Fully offline, no permissions. Source is in [`android/`](android/).
- **Web app:** https://monkeyddavid09.github.io/TrackIt/ — installable as a PWA.

## Run it

Open `index.html` in a browser. That is enough.

To try it as an app with offline support, serve the folder over HTTP from a local server, for example:

```
python3 -m http.server 8080
```

Then open `http://localhost:8080` in a browser.

## Publish with GitHub Pages

1. Open the repository settings on GitHub.
2. Go to **Pages**.
3. Set the source to **Deploy from a branch**, branch `main`, folder `/ (root)`.
4. Save. The app will be at `https://<user>.github.io/TrackIt/`.

## Notes

- The catalog in `data.js` is a small sample for demo. Episode dates are one week apart from each season start.
- There is no sync service (Trakt, Simkl and so on) in this version. Progress is local only.
- TrackIt is an independent project. It is not connected to Cinopsys or any other tracker app.
