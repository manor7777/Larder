# Larder

A file manager for Android, with your newest files first. Built with Kotlin and Jetpack Compose, for Android 12 and later.

## What it does now
- **Recent files** along the top, newest first, with thumbnails for pictures and videos and a dot on anything that arrived since you last opened Larder. *See all* lists the last 300.
- **Categories:** images, videos, audio, documents, downloads and APKs.
- **Storage:** internal storage, SD cards and USB drives, with how full each is. Tap one to browse its folders.
- Tapping a file opens it in whichever app handles it.
- Follows the system's light or dark theme.

## Planned
1. Search, sorting, list or grid, sharing
2. Multi-select, copy, move, rename, zip, delete in bulk with a report of anything that failed, and a recycle bin
3. Favourites, Manage storage, settings (accent, theme, corners)
4. Google Drive

## Permissions
**All files access** only, which a file manager can't work without. There is no internet permission yet; Google Drive will need one.

Larder can't install APKs. Google Play Protect tends to block sideloaded apps that ask for that permission. Android also stops every app from looking inside `Android/data`.

## Building
Run `./gradlew assembleRelease`, or use the *Build APK* workflow. Without the signing secrets the APK is debug-signed and can't update a release build.

The typeface is Inter, under the [SIL Open Font License](app/src/main/assets/licenses/Inter-OFL.txt).
