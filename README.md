<p align="center"><img src="docs/logo.svg" width="96" alt="Aftertone logo"></p>

# Aftertone for Android

**A music visualizer that puts sound, color and motion on your screen.**

Aftertone follows music from Spotify and other Android players, or plays audio files from your phone. Audio-reactive bars, changing colors, album artwork and video backgrounds share one player, with optional synchronized lyrics alongside them.

[Download for Android](https://github.com/BOZKOW/aftertone-android/releases) · [Report a problem](https://github.com/BOZKOW/aftertone-android/issues) · [Service status](https://status.bozkow.cz)

## Make music visible

- **Audio-reactive visualization.** Bass, mids and treble respond independently, with adjustable sensitivity, bar spacing, colors and motion. Automatic color contrast helps the bars stand out against changing backgrounds.
- **Artwork and moving backgrounds.** Album colors shape the scene. The dynamic background blurs and warps animated artwork when it is available. Spotify Canvas and Apple Music animated artwork can add motion where available; still artwork remains the fallback. In portrait, optional soft Canvas blur follows the cover/header, controls, or both, and skips redundant passes when the whole Canvas is already blurred.
- **A player that fits your screen.** Portrait and landscape layouts, customizable shortcut controls, frosted and Liquid Glass styles, picture-in-picture and an in-app always-on display (AOD).
- **Your music sources.** Follow compatible Android media sessions or use the built-in local-file player with background playback. Available song information and controls depend on what the music app exposes.
- **Control over performance.** Frame-rate limits, Low performance mode and reduced-motion options let you balance movement, effects and battery use.

The visualizer stays enabled for local playback; its shortcut opens visualization settings. It temporarily slides away with the controls while you browse lyrics.

The visualizer needs audio available on this phone. When music plays on another device without local audio, the bars turn off; any available song information and playback controls can remain active.

## Starts with visualization

New installations keep lyrics off until you enable them. Focus is the default lyrics style, with Bloom and Spring available in Settings. Canvas and animated artwork are enabled where available, while shrinking the cover during Canvas playback is off. Other compatible music players are followed automatically after Android notification access is granted.

The Aftertone font preset uses Outfit for both the interface and lyrics. System and Spicy Lyrics (Inter) presets are also available. Always-on display (AOD) is an optional in-app dimmed screen, off by default; it does not replace Android’s system AOD. It uses smaller still artwork, a clock, optional lyrics and a visualizer capped at 30 FPS, with credits underneath. Long song names end with an ellipsis. Bluetooth playback changes keep it dim, while returning from PiP restarts the inactivity timer. Help & about offers a confirmed reset to the current settings defaults while retaining files and installation verification. Existing saved preferences are preserved across updates.

## Optional lyrics

Lyrics are **off by default on new installations**. Enable them to add line- or word-synchronized lyrics, duets and background vocals, romanization and translation. Focus, Bloom and Spring offer different ways to follow the words.

Use supported online providers or import your own `.lrc` and `.ttml` files. Provider priority, lyric timing and translation options are configurable. Source and contributor credits appear with the lyrics. Online content depends on provider availability and access.

## Get started

**Android 12 or newer. Aftertone is currently a beta.**

1. Download `aftertone-android.apk` from [Releases](https://github.com/BOZKOW/aftertone-android/releases) and open it. Android may ask you to allow installation from your browser.
2. Follow the setup guide. Grant notification access to discover the music apps’ media sessions, then select your audio source and visualization preferences.
3. Play music in a compatible app, or choose a local audio file in Aftertone.
4. If you want lyrics, turn on **Settings → Enable Lyrics**. Follow the browser verification there for hosted Spicy Lyrics access. No personal server or provider API key is needed.

For an existing installation, use **Settings → Help & about → Update now**. Updates retain settings and imported files; there is no need to uninstall.

## Permissions and online services

Notification access is used to discover Android media sessions for track information, timing and controls. Aftertone does not use notification contents. Android may also require microphone permission for audio analysis; choosing the microphone source lets the visualizer react to sound around you. Audio analysis happens on the device, and audio is not uploaded.

Online artwork, video and lyric lookups send the metadata needed to find the content to the relevant services. Hosted providers use **https://vibe.bozkow.cz**; their secret keys stay on the server. Service status is available at [status.bozkow.cz](https://status.bozkow.cz). Local lyric files are not uploaded for lookup.

Browser verification uses Aftertone’s own Cloudflare Turnstile enrollment, not the Spicy client SDK. The service and Cloudflare receive IP addresses and browser/connection information during verification. Artwork and video requests also contact their providers and CDNs directly.

Optional translation sends lyric text to the selected provider. DeepL and AI translation can receive full-song context; missing romanization can use Google even with translation turned off. Spicy approval and permission for external processing, source merging and Canvas integrations remain unresolved. Working access does not establish approval.

Spicy-derived cached content requires verified original-fetch information and expires within seven or at most thirty days, including derivatives. Reusing or saving it does not renew its age. Downloaded lyrics and timings have no export feature and are excluded from Android backup. See **Settings → Help & about → Privacy & online services** for the full in-app notice and background cleanup/widget limitations.

Aftertone does not require an account for local playback, visualization or Android media-session following. Provider access and optional Spotify Web API features have their own requirements.

## Report a problem

Open **Settings → Help & about → Report a problem**. Describe the issue and review the report before submitting it on GitHub. Optional troubleshooting details can include the current song, music app, lyrics provider, device information and relevant settings. You can also copy the details to share yourself.

Reports are not submitted automatically. A GitHub account is needed to submit an issue; copying a report does not require one. Keep private information out of anything you share.

## Development

Native Kotlin and Jetpack Compose, with Material 3 Expressive, Media3, OkHttp and kuromoji. The project uses AGP 9.4, compileSdk 37 and minSdk 31.

```sh
./gradlew testDebugUnitTest assembleDebug
```

GitHub Actions builds pushes. Tags in the form `android-vX.Y.Z` build signed APK releases using `RELEASE_NOTES.md`. Tagged builds require the existing release-signing secrets so they remain compatible with installed versions. Both the Aftertone APK filename and its legacy download alias are published for updater compatibility.

See [backend documentation](backend/README.md) for the hosted service and [release notes](https://github.com/BOZKOW/aftertone-android/releases) for version-specific changes.

## Credits and license

Made by [BOZKOW](https://github.com/BOZKOW), [Claude Code](https://claude.com/claude-code), [NikkiHonzulu](https://github.com/NikkiHonzulu) and [Codex](https://openai.com/codex/). **Aftertone is unofficial and is not made by, endorsed by, or affiliated with Spicy Lyrics.** Its lyrics animation and selected player features are adapted from [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics) and [Spicy Lyrics Mobile](https://github.com/spicylyrics/mobile).

Aftertone is licensed under the [GNU Affero General Public License v3.0](LICENSE). See [Credits and acknowledgements](docs/CREDITS.md) for the detailed origins of adapted features, contributors, fonts, libraries and artwork.
