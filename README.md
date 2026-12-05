# Cartoon Player

An offline, picture-based cartoon player for Android tablets. The parent loads cartoon folders onto the tablet (or an SD card / USB drive). Children pick a show by its picture and watch. No internet, no accounts.

Version 0.1.0 is the trip build, tested on an Android 15 emulator tablet. It has not yet been tested on the Galaxy Tab A 8.0 (SM-T295).

## Loading cartoons

Put everything in one folder, for example `CARTOONS`, on internal storage, the SD card, or a drive connected through an OTG adapter. Android 11 does not let apps use the very top of a storage, so a folder is required.

```
CARTOONS/
  Bluey/
    poster.jpg            (optional picture for the show)
    Season 1/
      Episode 1.mp4
      Episode 2.mp4
      Episode 10.mp4
  Tom and Jerry/          (videos can sit directly in the show folder)
    cat fishin.mp4
```

- A show is a folder. Season folders are optional.
- Episodes play in natural order (`Ep 2` before `Ep 10`).
- Supported files: mp4, mkv, webm, m4v. Other files are ignored.
- Pictures: `poster.jpg` / `folder.jpg` / `cover.jpg` in a show folder, or an image with the same name as a video (`Episode 1.jpg`). Otherwise a frame is taken from the video automatically.
- Underscores in folder names show as spaces.

## First run

1. Choose the cartoons folder.
2. Set a parent PIN (4 to 8 digits).
3. The kids lock starts. Android shows an "App is pinned" message; tap **Got it**.

If the pin message never appears, turn on **Settings > Security (or Biometrics and security) > Other security settings > Pin windows**.

## Using it

- Home: **Keep watching** (with progress bars) and **All cartoons**.
- Show: **Continue** (or **Play**, **Watch again**), **Start over**, season buttons, numbered episode pictures. A green tick means watched; an orange bar means partly watched.
- Player: position is saved every 5 seconds and on exit. Episodes are marked watched near the end. The next episode starts after a 5-second countdown that can be cancelled.
- Parent menu: long-press the **Cartoons** title and enter the PIN. Options: rescan, change folder, kids lock on/off, exit app.
- Add or remove cartoons any time, then use **Rescan** (the app also rescans when opened).

## Known limits (0.1.0)

- Viewing history and thumbnails are stored on the tablet, not on the drive.
- No favorites, hidden shows, subtitles menu, or TV layout yet.
- If the drive is missing, the library stays visible and a **Try again** banner appears; videos cannot play until it is back.
- Thumbnails for large libraries are made one at a time in the background.

## Building

Requires JDK 17+ and the Android SDK (platform 35).

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease   # needs keystore.properties (not in git)
```

`keystore.properties` format: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
