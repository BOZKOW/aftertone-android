<p align="center"><img src="docs/logo.svg" width="96" alt="Vibe Visualizer logo"></p>

# Vibe Visualizer for Android

Vibe Visualizer is a native Android **music visualizer**, with audio-reactive bars, animated backgrounds, Spotify Canvas, and album artwork. Synced lyrics, romanization, and translation are additional features you can use alongside the visualizer.

It follows music from Spotify and other Android music apps, or plays your own local files. Normal use requires no account. The visualizer reacts to audio available on this phone; when Spotify plays on another device, the bars switch off while available song information, timing, lyrics, and controls continue through Android’s media session.

> **Unofficial.** Vibe Visualizer is not made by, endorsed by, or affiliated with Spicy Lyrics. Its lyrics animation and seasonal features are adapted from [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics). Community lyrics use the [Spicy Lyrics API](https://developers.spicylyrics.org) through Vibe Visualizer’s shared service. See [Credits](#credits) and [License](#license).

The [dedicated backend](backend/README.md) runs on its own server through Cloudflare Tunnel at **https://vibe.bozkow.cz**. Service availability: [status.bozkow.cz](https://status.bozkow.cz). Provider secrets stay on the server. Users do not need to self-host or supply an API key. An anonymous browser verification protects community-lyrics access without creating an account; installation signing keys stay in Android Keystore.

The older web and desktop projects live in [BOZKOW/vibe-visualizer](https://github.com/BOZKOW/vibe-visualizer). They are separate from this Android app and its dedicated backend.

## In this update

- Settings separates background colours, cover artwork, winter effects, player controls and screen behavior. Help & about can copy a troubleshooting snapshot with the current song, music app, lyrics provider and relevant settings; problem reports include the same reviewable snapshot.
- Five quick-control island buttons include Settings and preserve your first four custom choices. Translation and romanization add buttons when needed.
- Scrolling writers and contributor credits sit above the portrait timeline. Tap the whole credit line for full details and linked profiles. Avatar downloads retry transient failures and retain a placeholder.
- Gentler winter frost covers header, enlarged, and upcoming artwork. Focus breaks clear the portrait Canvas, then bring back the blur when singing starts.
- The connection checker uses the shared service’s health endpoint. Connection settings and service-error details link to [status.bozkow.cz](https://status.bozkow.cz).
- Canvas bypasses the retired helper route; custom endpoints cannot hold up the public fallback. Successful backend lyrics are cached for one hour, within bounded memory.
- Android audio capture preserves passage loudness before bounded automatic sensitivity, so quiet and loud sections are not flattened by capture normalization.

The shared HTTPS service uses anonymous installation verification; provider keys stay on the server. Full Spotify control after its Android session disappears is not supplied by anonymous lyrics access. Spicy’s desktop winter-catalog API is not exposed by this app: winter-song selection uses its published title-matching rules.

## Install

Android 12 or newer. The app is a beta.

1. Download `vibe-visualizer-android.apk` from the newest release on the [Releases page](../../releases) on the phone
   and open it (allow installing from your browser when Android asks). Google Play Protect may offer to check the app
   first, as it does with any app from outside the Play Store: that's fine to allow.
2. Give Vibe Visualizer **notification access** when it asks. That's how it sees what the Spotify app and other music
   apps are playing and controls them; it never reads your notifications.
3. To enable community lyrics, use **Settings → Server & connection → Enable community lyrics**. Complete the browser verification and return to the app. No login is required. Other supported sources and local TTML/LRC files remain available without this step.

Older releases used a personal helper server; the instructions above describe the new shared-service version.

Updates install from inside the app: *Settings → Help & about → Update now*. After an update, a card shows what's new.

## What it does

- **The bars** hear everything the phone plays (Android's Visualizer; it needs the microphone permission, and nothing
  is recorded or sent), the microphone, or files playing inside the app. Bass (40–250 Hz), mids (250 Hz–4 kHz) and treble (4–16 kHz, limited by the recording’s sample rate)
  have separate automatic sensitivity. Colours update five times per second while video plays and adjust for light or dark backgrounds.
- **Optional synced lyrics**: Spicy Lyrics through the shared service, LRCLIB, AMLL, Unison, LRCMux, lrc.red, NetEase and,
  if you turn them on, KuGou, QQ Music and Kuwo, plus your own `.lrc` and `.ttml` files. Your order decides which
  source wins. Duets and background vocals get their own place, and a line too tall for the screen scrolls with the
  singing. Lyrics without timing scroll with the song and hold still through quiet parts.
- **Romanization and translation**: Japanese read a whole line at a time, Korean by sound, Chinese by word, Russian
  and Ukrainian, Greek; under the line or in its place. Background vocals get their own. Translation with Google,
  DeepL, LibreTranslate, any OpenAI-compatible AI or Gemini.
- **Three lyrics styles** (*Settings → Lyrics*): Spring, Bloom and Focus. In Focus, a line flies up and away as soon
  as it's sung and the next one comes in from below; in long breaks the cover grows into the lyrics' place.
- **Following the music**: the Spotify app and other music apps through Android (the song, where it is, its cover and
  its own controls, shuffle, repeat and the heart included), and your own files with background playback. The lyrics
  stay in step through Spotify's crossfade, gapless playback, Automix and the DJ.
- **The player**: the song at the top, the lyrics, the bars and the controls on one screen; held sideways, the lyrics
  get the right side. Picture-in-picture, a home screen widget, Ambient mode (an always-on display while music plays),
  Spotify Canvas, Apple Music's animated covers (free, no account or key), Up next in a song's last 30 seconds, and
  frosted glass throughout (clear Liquid Glass as an experiment). Canvas stays sharp without lyrics and in landscape; portrait uses
  the background’s blur intensity while lyrics are shown.
- **Buttons you pick**: choose what goes under the controls, including one tap to add a lyrics file or play songs from
  your phone.
- **Ready before they play**: the next songs in the music app's queue (or your files') get their lyrics, Canvas and
  cover while the song before plays.
- **Only errors interrupt**: something that's broken shows at the top of the player; tap it to see what it means and
  what to do.
- **And also**: lyrics timing per audio output, a desync check that listens to the music, Low performance mode, Motion
  sickness mode, and settings that can be copied to the web app and back (*Settings → Help & about → Back up
  settings*).

## Building

Kotlin, Jetpack Compose (Material 3 Expressive), Media3, OkHttp and kuromoji; AGP 9.4, compileSdk 37, minSdk 31.

```
./gradlew testDebugUnitTest assembleDebug
```

`.github/workflows/android.yml` builds every push. A tag like `android-v0.24.0` publishes a release with
`RELEASE_NOTES.md` as its notes (it also comes with the app, for the card shown after an update), signed with the release key in the repository
secrets `ANDROID_KEYSTORE_B64` and `ANDROID_KEYSTORE_PASS`; without them the build is signed with a debug key. The
build number comes from the version (0.24.0 is 124000), so every release counts up.

## Report a problem

In **Settings → Help & about → Report a problem**, describe what happened and how to reproduce it.
Preview the report, optionally include basic device/display details, then review and submit it on GitHub.
A GitHub account is needed to submit; **Copy report** is available too. Reports stay in this repository's
[issue tracker](https://github.com/BOZKOW/vibe-visualizer-android/issues) for later review, including in future
Codex sessions. There is no automatic upload or AI monitoring. Keys, server addresses, listening history and
logs are not collected for the report. Keep private information out of the description.

## Credits

Made by [BOZKOW](https://github.com/BOZKOW), built together with [Claude Code](https://claude.com/claude-code)
(Anthropic's Claude).

The lyrics animation (word and letter springs, fill gradient, line dimming and blur), the instrumental-break dots, the
credits layout and the way romanization is done are ported from [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics)
by Spikerko and the Spicy Lyrics contributors (GNU AGPL-3.0). Its spring model is itself a port of
[spr](https://github.com/Fraktality/spr) by Fraktality (MIT).

From [Spicy Lyrics Mobile](https://github.com/spicylyrics/mobile) by TheX24 (GNU AGPL-3.0): background vocals in
brackets and a song's own lyrics delay, the lyric clock that reads music apps' position reports, the timing kept per
audio output, the lookup order (the first source alone, then the rest at once, better timing winning), the back-off
for failing sources, the 20-second limit per source, the song-change handling at the end of a track, the cleaning of
file names, word timing in LRC lyrics and the translations under their lines, the delay per music app, the Canvas
behind the lyrics, the small window's line at the top, the One UI widget size fix, Apple Music's animated covers, your
own background color, Keep syllable pace, the language of the lyrics' own translations, the Unison, LRCMux, lrc.red,
KuGou, QQ Music and Kuwo sources, the translation services, session stickiness, Spicy Lyrics' Canvas service, Ambient
mode, the widget, the Now Playing layout, its glass (0.19), its transport and timeline, reading the Spotify song ID and
the player's own buttons from Android, Chinese read by word, keeping lyrics longer, and the optional lyric-source
merge matcher (preferred wording with safely matched donor timing). Its LRCMux source is itself
adapted from Lyrica's lrcmux adapter (MIT).

Japanese, Korean and Chinese romanization by line, Join split words, Up next and the name scrolling follow Spicy Lyrics
6.5 (romanization by TheX24 for Spikerko/spicy-lyrics).

The lyrics font option "Spicy Lyrics" uses [Inter](https://rsms.me/inter/) by Rasmus Andersson (SIL Open Font
License 1.1). Japanese romanization uses [kuromoji](https://github.com/atilika/kuromoji) (Apache 2.0); Chinese uses
the dictionaries of [pinyin](https://github.com/hotoo/pinyin) 4.0.0 by 闲耘 (MIT).

## License

Vibe Visualizer for Android is free software, licensed under the [GNU Affero General Public License v3.0](LICENSE)
(AGPL-3.0), because it includes code ported from Spicy Lyrics and Spicy Lyrics Mobile. The app links to its source
code under *Settings → Help & about*.

### Dancing visualizer experiment

Settings → Experiments → Dancing visualizer adds Shigure Ui beside the bars in the right-hand landscape corner.
BPM comes from [ReccoBeats](https://reccobeats.com/docs/documentation/introduction), using the exact Spotify ID or ISRC first, otherwise a strict title/artist/duration match. No API key, server or audio capture is required. Only identifiers or title text are sent; local audio files are never uploaded. ReccoBeats supplies its own audio analysis; its catalog metadata originates from Spotify. Results are cached for seven days, with rate-limit backoff. When catalog tempo is unavailable, the dancer slides offscreen and the bars and credits expand into her space. A matching BPM brings her back.
The figure stays just inside the bottom-right screen edge, including while lyrics show. Low performance/reduced motion disable it; playback pause and Settings stop its motion.
The full animations (about 6 MB together) are fetched only after opt-in from [Guyutongxue’s project](https://github.com/guyutongxue/shigure-ui-dance-css),
which credits [ががめ](https://x.com/utsugame) for the original animation/illustration. No copy of that artwork or its CSS is bundled in the APK.

The Dancing visualizer experiment also offers saved ½×, 1× and 2× speed corrections for the current song. The title and artist identify the saved correction, including the full recording-version title.

The part selector appears directly below the enabled Dancing visualizer toggle. All plays the complete first and second parts in order. Native playback uses prebuilt blended joins and cached frames, including the return to the beginning. Preparing the full animations happens once in the background and is cached on the phone. Follow audio beats adds a small movement from actual captured audio hits, while catalog BPM controls animation speed.

Dance speed Auto follows the catalog BPM without guessing a faster subdivision. Explicit ½×, 1× and 2× corrections are saved per song. Catalog values can still differ from the beat you perceive.
