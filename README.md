# Larder

A file manager for Android, with your newest files first. Built with Kotlin and Jetpack Compose, for Android 12 and later.

## Features
- **Recent files** along the top, newest first, with thumbnails for pictures and videos and a dot on anything that arrived since you last opened Larder. *See all* lists the last 300. Hold a file and choose *More > Hide this folder from Recent* to keep a noisy folder out.
- **Categories:** images, videos, audio, documents, downloads and APKs.
- **Tap an APK to install it**, straight from Recent files, through Android's own installer.
- **Storage:** internal storage, SD cards, USB drives and Google Drive, with how full each is.
- **Search** by name, on the phone or on Drive.
- **Sort** by date, name, size or type, as a list or a grid. Each kind of page remembers its own choice.
- **Hold to select**, then copy, move, share, delete, rename, zip, extract, add to favourites or see details.
- **Bulk work** handles files one at a time in the background, with progress and cancel. A file that fails is skipped, and at the end you see which failed, why, and a *Try again* button for just those.
- **Nothing is overwritten.** A name clash becomes "name (1)". A move removes the original only once the copy is complete.
- **Recycle bin:** deleted files wait 30 days and can be restored, and *Undo* appears straight after deleting. They take up space until then. *Delete for good* skips the bin.
- **Manage storage:** what's using space, files over 100 MB, and duplicates (compared by content, not name).
- **Google Drive:** browse, search, open, upload, download, rename, move and delete. Copy in one place and paste in the other. Google Docs, Sheets and Slides download as Word, Excel and PowerPoint files. Includes *Shared with me* and shared drives. Add as many Google accounts as you like, and copy between them. You use your own Google project, and paste its keys into Larder once: see the [setup guide](docs/google-drive.md).
- **Updates:** Larder asks GitHub once a day whether there is a newer release (you can switch that off) and shows a *Download* button on Home. It opens in your browser; Larder never downloads or installs its own updates.
- **Settings:** accent colour (or your wallpaper's), light, dark or black theme, square or soft corners, hidden files.

## Permissions
| Permission | Why |
|---|---|
| All files access | A file manager can't work without it |
| Install unknown apps | Tapping an APK opens Android's installer. Android asks you to allow Larder the first time |
| Internet | Google Drive, and the update check on GitHub |
| Foreground service, notifications | Long jobs continue, with progress, when you leave the app |

Android stops every app from looking inside `Android/data`.

Larder collects nothing about you: see [Privacy](docs/privacy.md).

## Building
Run `./gradlew assembleRelease`, or use the *Build APK* workflow. Without the signing secrets the APK is debug-signed and can't update a release build.

The typeface is Inter, under the [SIL Open Font License](app/src/main/assets/licenses/Inter-OFL.txt). The hidden graph uses [vis-network](https://github.com/visjs/vis-network), under the [MIT license](app/src/main/assets/licenses/vis-network-MIT.txt).
