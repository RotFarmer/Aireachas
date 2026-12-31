# Mindfulness

An Android meditation tracker with a frog.

**[Download the APK](https://raw.githubusercontent.com/RotFarmer/Aireachas/HEAD/dist/Mindfulness-1.apk)** (Android 8 or newer)

- **Today**: log meditations for today or an earlier day, and mark the challenge done
- **Challenge**: commit to one meditation for 30 days and hop across 30 lily pads
- **Notes**: goals, and benefits you've noticed
- **History**: calendar, totals, longest streak, app updates

A streak is consecutive days with at least one meditation. A challenge needs 30 completed
days; a missed day pauses it and does not reset it.

## How it's built

`index.html` is the whole app. `android/` wraps it in a WebView and adds the updater.
Entries are kept in the app's own storage on the phone.
The same page also runs as a claude.ai artifact (capabilities `db` and `user`), with its own separate data.

## Releasing an update

1. Raise `BUILD` and rewrite `NEWS` in `index.html`.
2. Run `KEYSTORE=mindfulness-signing.p12 KEYPASS=... android/build.sh` with the **original** signing key.
   Android refuses an update signed with any other key.
3. Update the download link above, then commit and push `dist/` to the default branch.

The app reads `dist/latest.json` on the default branch each time it opens. If the build there is
newer it offers "Update now", downloads the APK, checks its SHA-256 and hands it to Android's installer.

Never commit the signing key or its password: this repository is public.
