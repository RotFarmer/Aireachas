# Mindfulness

A minimal Android meditation tracker.

**[Download the APK](https://raw.githubusercontent.com/RotFarmer/Aireachas/HEAD/dist/Mindfulness-8.apk)** (Android 8 or newer)

- **Today**: your own list of meditations; tap one when it's done, today or on an earlier day; breathwork has its own list and streak
- **Challenge**: commit to one meditation for 30 days and fill in 30 leaves; completed challenges are kept in a list
- **Notes**: goals, and a dated journal that can be filtered by practice (notes from finished challenges appear here too)
- **History**: calendar with meditation and breathwork streaks as bands, totals, app updates

The main streak is consecutive days with at least one meditation; breathwork is counted separately. A challenge needs 30 completed
days; a missed day pauses it and does not reset it.

## How it's built

`index.html` is the whole app. `android/` wraps it in a WebView and adds the updater.
Entries are kept on the phone in the app's own file, `data.json`, written on every change.
The same page also runs as a claude.ai artifact (capabilities `db` and `user`), with its own separate data.

## Releasing an update

1. Raise `BUILD` and rewrite `NEWS` in `index.html`.
2. Run `android/build.sh`. It signs with the key in `android/key/`; never replace that key,
   because Android refuses an update signed with any other.
3. Update the download link above, then commit and push `dist/` to the default branch.

The app reads `dist/latest.json` on the default branch each time it opens. If the build there is
newer it offers "Update now", downloads the APK, checks its SHA-256 and hands it to Android's installer.

The signing key and password are in this public repository by the owner's choice.
