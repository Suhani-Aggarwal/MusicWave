# MusicWave

A music library and playlist manager in Java with **two front-ends on one backend**:

- a **terminal app** (`ui.MusicWaveApp`) with 26 menu options, and
- a **glassmorphism desktop app** built with JavaFX (`ui.fx.Launcher`).

Both share the same data (a SQLite database at `~/.musicwave/musicwave.db`, used through plain JDBC), so a song added in one shows up in the other. If the SQLite driver is not on the class path, the app falls back to the old text file (`~/.musicwave/data.txt`).

![Library](docs/screenshots/1-library.png)

## Features

| | |
|---|---|
| Library | add, edit, delete, sort (title / artist / duration / most played), live search by title, artist, album, genre |
| Playlists | create, rename, delete, add/remove songs, shuffle, sort A-Z, drag a song onto a playlist |
| Player | play/pause, next/previous (wraps around), seek bar, shuffle, auto-advance, recently played (last 50) |
| Statistics | totals, average, most played, longest/shortest, songs per genre, top 5 |
| Round 2 | **JDBC/SQLite storage** behind a `SongStore` interface · **dated listening history** (plays today / last 7 days) · **star ratings and favourites** · **repeat modes** (off / all / one) · **smart playlists** (most played, favourites, top rated, quick tracks, not played yet, newly added, by genre) · **undo for deletes** (Ctrl+Z) · **delete all playlists** |
| Extras | data is saved automatically, demo data on first run, keyboard shortcuts, animated glass UI |

Playback is **simulated**: songs have no audio files, so a clock counts through each song's duration.

## Run it

### With Maven (JDK 21+)
```
mvn javafx:run                                   # graphical app
mvn -q compile exec:java                         # terminal app
mvn test                                         # 39 unit tests (incl. SQLite round trips and a random-action test)
```

### Without Maven
Download the JavaFX SDK from https://openjfx.io, then:
```
# Linux / macOS                       # Windows
export JAVAFX_LIB=/path/to/lib        set JAVAFX_LIB=C:\path\to\lib
./run-gui.sh                          run-gui.bat
./run-cli.sh                          run-cli.bat      (terminal app needs no JavaFX)
```
Without Maven the app still runs, but saves to a text file. To use the SQLite database, download the
`sqlite-jdbc` and `slf4j-api` jars and set `JDBC_JARS` (`:`-separated on Linux/macOS, `;` on Windows):
```
export JDBC_JARS=/path/sqlite-jdbc-3.45.3.0.jar:/path/slf4j-api-1.7.36.jar
```
Storage can be chosen with `-Dmusicwave.data=<file>`: a path ending in `.txt` uses the text file, anything else uses SQLite.
On the first run with the database, an existing `data.txt` is imported automatically.

## Keyboard shortcuts (graphical app)
`Space` play/pause · `<-` `->` previous/next · `Ctrl+N` add song · `Ctrl+F` search · `Ctrl+Z` undo the last delete · `Ctrl+1..5` switch screen (5 = Smart Playlists) · `Esc` close dialog / clear search

Set `-Dmusicwave.reducemotion=true` to turn off decorative animation.

## Project layout
```
src/main/java/model/     Song, Playlist, OperationResult           (data + validation)
src/main/java/service/   MusicLibrary, PlaylistManager, MusicPlayer, PlaylistStatistics,
                         MusicService (single entry point), SongStore (interface) with TextFileStore and
                         SqliteStore (JDBC), Storage, PlayLog, SmartPlaylists, UndoManager,
                         RepeatMode, SmartKind, ListeningReport, PersistenceService, SeedData
src/main/java/util/      TimeFormat
src/main/java/ui/        MusicWaveApp (terminal)
src/main/java/ui/fx/     JavaFX app: AppState (bridge), Dialogs, theme/, components/, views/
src/main/resources/      css/glass.css, fonts/ (Inter, SIL OFL)
src/test/java/           BackendTest (one test per fixed defect), FeatureTest (round 2), FuzzTest (random actions)
docs/                    BLUEPRINT.md, VIVA_NOTES.md, ROUND2.md, screenshots/
```
`model` and `service` contain no printing and no JavaFX, which is why the same backend powers both apps.

## Regenerating screenshots
```
./run-gui.sh --snapshot docs/screenshots      (needs a display; on a server use xvfb-run)
```

See `docs/ROUND2.md` for what changed in round 2, the logic bugs that were found and fixed, and a demo script.
