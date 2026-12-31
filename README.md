# myApps

Personal app projects live in separate folders so each can be built independently.

## [PurrPods](side-a/)

An ad-free Android music player for files on your phone. It runs offline, uses Android’s media library, and keeps favorites on the device.

### Try it

1. Open the newest `PurrPods <version>.apk` from [the local APK folder](side-a/apk/) on Android 8.0 or newer. Choose **Install** for a new installation or **Update** if you have Side A, Vesper or PurrPods. Keep the existing app installed to preserve favorites.
2. Copy your audio files into the phone’s Music folder.
3. Open PurrPods, tap **Find my music**, and grant music and audio access.
4. Tap a song to play it. Tap the player at the bottom to seek, change repeat mode, or shuffle.

Search matches song, artist, or album. Starting playback uses the current list, including filters. The heart saves a song to Favorites. Android’s media controls work in the background.

Only tracks that Android indexes as music appear. Private downloads from streaming apps are outside this library. Favorites refer to Android media IDs, so removing and reimporting a song can clear its favorite status.

### Singing cats

[Library](side-a/preview/library.png) · [Now Playing](side-a/preview/now-playing.png) · [Cat Dash](side-a/preview/cat-dash.png) · [Standby](side-a/preview/standby.png) · [Finish line](side-a/preview/cat-finish.png) · [3D turn and flip](side-a/preview/turn-and-flip.gif) · [Cat Dash demo](side-a/preview/purrpods-0.10.0.mp4)

Tap one of the three library cats to make it jump and wave. Tap the mini player to expand it into Now Playing. Use the down arrow or Android Back to fold it back into the library at the same scroll position.

The 3D kitten scratches a spinning record and nods along as the music plays. Tap the kitten for hearts, music notes or sparkles. For songs with embedded artwork, tap the thumbnail at the top right of the DJ booth to see the cover. Tap it again to return to the kitten.

Open Now Playing to see three cats on the seek bar at 18%, 50% and 82% of the song. Each cat waits for the paw, jumps with a heart as it arrives, then puts on headphones and cheers. Rewinding resets any cats ahead of the paw.

The cats still follow the music. They nod at low pitches, sway in the middle range, and bounce with little sparkles at high pitches. They rest on pause and during silence. Drag the paw or tap the line to seek.

The animation estimates the pitch range of the whole mix from short windows of decoded audio. Loudness affects mouth movement. With several instruments playing at once, the strongest frequencies can change independently of the vocal melody. No microphone or network access is needed. The player keeps embedded covers and uses cat illustrations when artwork is missing.

### Cat Dash

Tap **Cat Dash** below the turntable. The DJ leaps up, turns in midair and lands on the road as the seek bar slides down. Close Cat Dash to see the kitten jump back to the record. [Watch the full transition from the library and back](side-a/preview/purrpods-0.12.0.mp4).

Each song has a repeatable route tied to playback time. The camera follows the bends, and the kitten collects music-note and paw coins along zigzags and rising trails.

The scene follows the phone’s local clock in both modes. The sky turns pink around 6:30 am, bright blue by 11 am and peach around 6:15 pm. By 8:15 pm the stars, crescent moon and lanterns light the way. These times are fixed year-round and need no location permission. The colors blend as the minutes pass, even on pause, and adjust when you change time zones.

[Sunrise](side-a/preview/sunrise.png) · [Day](side-a/preview/cat-dash.png) · [Sunset](side-a/preview/sunset.png) · [Night](side-a/preview/night.png) · [Watch a day pass in 18 seconds](side-a/preview/purrpods-0.11.0.mp4)

The kitten is a 3D model with moving paws and a swinging tail. Look for the headphones turning into profile on rewind, or tap the kitten twice in Auto, letting each reaction finish, to see a somersault. The street uses perspective drawing on the same canvas.

Choose a mode below the song title.

- **Auto** is the default. The kitten follows the coins automatically and the music stays audible. Tap the kitten to see hearts, a flip or a singing animation, even while paused.
- **Play** has three lanes. Swipe left or right anywhere on the road to move one lane. Lift your finger and the kitten stays there. Two quick swipes cross both lanes. Line up with a coin to earn a point and see the kitten hop.

A miss mutes PurrPods while the song and kitten keep moving. After 1.5 seconds of missed coins the kitten looks back and waves once. More misses leave it running without repeating the wave. The next catch brings back the sound and resets the timer. The phone’s media volume stays unchanged.

The counter shows coins collected. At the finish it shows catches out of total attempts. Starting Play or changing songs starts a fresh run. Pausing and seeking skip scoring while the scene catches up. Switch to Auto or leave Cat Dash to listen normally.

As the song ends, the coin trail stops and the kitten moves to the middle of the road. At the checkered finish line it turns around and jumps with confetti. With Cat Dash open, playback waits 2.2 seconds on the finished song before advancing or repeating. Press pause during the celebration to stay at the finish line. Leaving Cat Dash returns to normal playback. Manual skips bypass the celebration.

The song, favorite and PureSound controls float at the top. Use the paw slider or the 10-second jump buttons at the bottom. The kitten sprints when you seek or change tracks and turns around on rewind. Tapping again mid-sprint carries the kitten’s movement into the next turn. The slider sits beside the playback buttons in landscape on wide screens.

Tap **×** or use Android Back to return to the normal player without interrupting playback.

### PureSound

Tap the equalizer icon beside Search or the profile name below the artwork in Now Playing. Select a profile while a song plays to compare the sound. Tap **Done** when finished. PurrPods saves the last choice on the phone.

- **Original** leaves the samples unchanged. This is the default.
- **Bluetooth earbuds** emphasizes vocals and reduces lower midrange buildup.
- **Wired earphones / IEMs** adds warmth and softens treble.
- **Over-ear headphones** lifts bass and treble.
- **Car audio** reduces boom and brings vocals forward.
- **Phone speakers** reduces deep bass and emphasizes the midrange.

These are manual EQ presets for mono and stereo music. Android still handles which device plays audio. The processor works on decoded 16-bit PCM, fades between presets over 25 ms, and softens peaks. The source files stay unchanged.

### Build and test

The build uses JDK 17, Android SDK platform 36 and build tools 35.0.0. On this Mac, run these commands from the repository root.

```sh
export JAVA_HOME="$PWD/.tooling/jdk/Contents/Home"
export ANDROID_HOME="$PWD/.tooling/sdk"
export ANDROID_USER_HOME="$PWD/.tooling/android"
export GRADLE_USER_HOME="$PWD/.tooling/gradle-home"
cd side-a
./gradlew :app:assembleRelease :app:testReleaseUnitTest :app:lintRelease
```

### Publish a personal update

1. Increase `appVersion` in [app/build.gradle.kts](side-a/app/build.gradle.kts) before each release. Use three numeric parts from 0 to 999. The build derives the Android version code, in-app version and APK filename from that value. The launcher shows PurrPods. The library displays the version below the name.
2. Keep the original application ID `my.nighttalker.sidea` and signing certificate. The first Side A APK used a local debug key. The personal release build verifies that certificate before signing and disables debugging.
3. Run the release build above and transfer the generated APK from `side-a/apk/` to the phone. For example, version 0.12.0 produces `PurrPods 0.12.0.apk`.

The signing key lives at `.signing/vesper.keystore` under the repo root. Keep a private backup. The original copy on this Mac is `.tooling/android/debug.keystore`. Both are excluded from Git. On a new machine, restore the same key before building updates. For development without that key, use `./gradlew :app:assembleDebug` on a separate emulator.

### Source map

The Kotlin sources are in [the app package](side-a/app/src/main/java/my/nighttalker/sidea/).

- `MainActivity.kt` coordinates permissions, library updates, favorites, and the Media3 controller.
- `Library.kt` reads MediaStore. `Track.kt` contains search and time formatting.
- `PlaybackService.kt` owns the ExoPlayer queue and Android media session. `DashPlayback.kt` controls the end-of-track pause and temporary muting in Cat Dash.
- `SoundSheet.kt` selects the listening profile. `SoundProcessor.kt` connects the filters in `PureSound.kt` to Media3.
- `SongMeter.kt` estimates pitch and energy against the audio playback clock. `ChoirSlider.kt` animates the characters drawn in `Cats.kt`.
- `Progress.kt` maps playback time to greetings. `Sprint.kt` blends routes and controls movement during seeks. `CatMotion.kt` times landings and tap reactions. `DashPlayer.kt` handles the full-screen controls. `DashRoute.kt` calculates bends, lanes and coin positions for the scene drawn by `CatDash.kt`.
- `DashLight.kt` listens for Android clock and time zone changes while Cat Dash is visible. It calculates the sun and moon positions and blends the colors of the sky, street and city.
- `KittenModel.kt` poses the kitten. `KittenRenderer.kt` handles depth and lighting. `KittenSprite.kt` draws the resulting frame on the Compose canvas.
- `DjBooth.kt` draws the turntable and coordinates the record and paw movements. `NowPlaying.kt` shares the kitten's pose and animation progress with `CatDash.kt` for the jump.
- `DashModes.kt` displays modes, score and streaks. `CoinRun.kt` handles steering and checks each coin against the kitten’s position at its arrival time.
- `LibraryScreen.kt`, `NowPlaying.kt`, and `Artwork.kt` contain the Compose interface.

Unit tests live in [the test package](side-a/app/src/test/java/my/nighttalker/sidea/).
