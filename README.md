# Bookwave 2.0.3

**Search, download and listen to audiobooks in one free Android app.** Use Discover to search free sources, download recordings into your library and listen offline with bookmarks and a sleep timer. No separate player or Bookwave account is required.

**[Download Bookwave 2.0.3 for Android](https://github.com/dungeon-compiles/Bookwave/releases/download/v2.0.3/Bookwave-2.0.3.apk)** · [Release notes and checksum](https://github.com/dungeon-compiles/Bookwave/releases/tag/v2.0.3) · [2.0.3 source](https://github.com/dungeon-compiles/Bookwave/tree/bookwave-2.0)

## From search to playback

1. Tap the download icon in the library to open **Discover**. Type a title or author, or paste a supported AudioAZ link.
2. Choose a recording from the cover grid or list. Select a dedicated audiobook folder when prompted.
3. Once the book finishes downloading, open **Library**, choose the book and tap **Play**. Use playback speed, bookmarks and the sleep timer while listening offline.

## FAQ

**How do I change the theme?** Open Settings → Appearance in the library. Discover and Downloads use the same display mode, accent and pure black setting.

**How do I delete an audiobook?** In Downloads, select **Delete from device** on a completed book and confirm only after checking the title and size. This permanently removes the verified book folder, including its tracks and cover. If the folder has changed or cannot be verified, check it in your file manager. Clearing completed history only removes entries from the list.

**Where can I find new audiobooks?** Tap the download icon or go to Settings → Bookwave → Discover audiobooks. Library search checks your own books. If nothing matches, tap **Search in Discover** to send the title to your enabled sources.

**Where are my downloads?** Open Settings → Downloads to see progress. In Download settings, choose a folder and enable sources. Add that same folder under Audiobook folders if finished books are missing.

**How do I report a crash?** Open [Bookwave issues](https://github.com/dungeon-compiles/Bookwave/issues). Include your Android version, Bookwave version and the steps that triggered it. Remove private details from screenshots and logs.

## Installation

Android 9 or newer is required. Install the APK over Bookwave 1.3 or an earlier 2.0 release. If you use Voice separately, keep it installed until you verify your library. Its private bookmarks and playback positions don’t transfer automatically.

The signed release passed package and signature verification. Device testing is still pending. Only download recordings you have permission to save. Optional torrents expose your IP address to peers.

This independent project incorporates Voice 26.12.7-5478240 by Paul Woitaschek and contributors under [GPLv3](https://github.com/dungeon-compiles/Bookwave/blob/bookwave-2.0/LICENSE.md).

## Source and changes

This independent fork uses [Voice 26.12.7-5478240](https://github.com/PaulWoitaschek/Voice/releases/tag/26.12.7-5478240)
by Paul Woitaschek and contributors, commit 380b260916c20e3f1ab1682ce1d1d1b1b2164c99.
See [the original README](VOICE-README.md) and [GNU GPL version 3](LICENSE.md).
The combined work uses GPLv3. Third-party components retain their notices.

Changes dated 1 January 2027 include the Bookwave app identity, downloader, covers, search suggestions,
library scan requests and repository links. The player, library and playback service come from Voice.
Upstream publishing workflows live in .github/voice-workflows to keep them inactive in this copy.
The original screenshots and store assets describe Voice. They do not verify this fork.

## Build and verification

Use the included Gradle wrapper and the Android SDK versions in gradle/libs.versions.toml.
The free build uses the foss flavor. For this release use `./gradlew :app:assembleFossRelease -Pvoice.versionCode=8 -Pvoice.versionName=2.0.3 -Pvoice.warningsAsErrors=false`. The debug task is `:app:assembleFossDebug`.
The application ID is app.voxlo.voicebridge. The debug build cannot update a release with a different signing key.
No private signing keys are included. The torrent engine targets ARM devices.
Test new installs and upgrades separately. Verify folder selection, completed downloads, scanning, playback,
chapter changes, locking the screen, restart, bookmarks and resuming before release.
