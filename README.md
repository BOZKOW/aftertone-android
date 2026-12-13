<p align="center"><img src="docs/logo.svg" width="96" alt="Aftertone logo"></p>

# Aftertone for Android

**A music visualizer for the music you already listen to.**

Aftertone turns audio into moving bars, color and artwork. Follow Spotify or another compatible Android music player, or play files from your phone. Use it as a full-screen visualizer, add optional lyrics, or keep it nearby in picture-in-picture.

[Download](https://github.com/BOZKOW/aftertone-android/releases) · [Report a problem](https://github.com/BOZKOW/aftertone-android/issues) · [Service status](https://status.bozkow.cz)

## Features

- **Audio visualization.** Independent bass, midrange and treble response, automatic sensitivity with saved listening-level calibration, adjustable bar spacing and colors that adapt to the background.
- **Artwork and backgrounds.** Album colors, animated artwork and Spotify Canvas where available, with configurable blur and brightness. Spotify and Apple integrations are unofficial and may stop working if their providers change or restrict access.
- **Player controls.** Track information, seeking and playback controls from compatible Android media sessions, plus a built-in local-file player.
- **Flexible layouts.** Portrait, landscape, picture-in-picture, customizable shortcuts, frosted glass and Liquid Glass styles.
- **Always-on mode.** An optional dimmed screen with a clock, still artwork, lyrics and visualizer. This runs inside Aftertone; it does not replace Android's system AOD.
- **Performance settings.** Frame-rate limits, reduced motion and a Low performance mode.

The visualizer needs audio on this phone. When playback moves to another device, the bars turn off; available track information and controls can remain active. Audio capture and media controls depend on what Android and the music player expose.

## Optional lyrics

Lyrics are off by default. Enable them to use online providers or import `.lrc` and `.ttml` files. Aftertone supports static, line-synchronized and word-synchronized lyrics, duets, background vocals, romanization and translation.

Focus, Bloom and Spring provide different lyric presentations. Provider priority, timing and appearance are configurable. Provider and contributor credits accompany the lyrics. Supported sources include Spicy Lyrics, Musixmatch via Spotify, LRCLIB, NetEase and QQ Music via Better Lyrics. Online features depend on provider availability and access; Spicy Lyrics approval is pending. Spotify-delivered lyrics are an unofficial integration and may stop working if Spotify changes or restricts access.

Hosted lookups use Aftertone's shared service for the Android app. Provider secrets stay on the server; users do not supply a Spicy API key. The backend is not offered as a general-purpose lyrics API for other projects.

## Getting started

**Android 12 or newer. Aftertone is in beta.**

More features and functions are planned, alongside continued improvements to visualization, performance and playback reliability.

1. Download `aftertone-android.apk` from [Releases](https://github.com/BOZKOW/aftertone-android/releases) and install it. Android may ask you to allow installation from your browser.
2. Follow the setup guide. Grant notification access for music-player integration and select an audio source.
3. Play music in a compatible app, or open a local audio file in Aftertone.
4. For lyrics, open **Settings → Enable Lyrics** and complete browser verification when requested. No personal server or provider API key is needed.

Updates are available in **Settings → Help & about** and install over the existing app. Keep the app installed to retain your settings and imported files.

## Privacy and permissions

Audio analysis runs on the device; audio is not uploaded. Learned visualizer levels are stored locally as numeric statistics, not recordings or song information. Notification access discovers media sessions for track information, timing and controls. Aftertone does not read notification contents. Android also requires microphone permission for audio capture; the optional microphone source analyzes sound around you.

Online lookups send track identifiers or metadata to content services. Hosted providers use an HTTPS backend with secret keys kept server-side. Installation verification uses public-key identifiers and Aftertone's own Cloudflare Turnstile enrollment, not the Spicy client SDK. The service and Cloudflare receive IP addresses and browser/connection information during verification. Artwork and video may load directly from provider CDNs.

Optional translation sends lyric text to the selected service. DeepL and AI services can receive full-song context; Google may supply missing romanization even when translation is off. Permission for external processing, source merging and Canvas integrations remains unresolved.

Local lyric files are not uploaded for lookup. Spicy-derived caches are limited to seven or at most thirty days from verified original fetching; reuse does not extend their lifetime. Online lyric text and timings have no export feature and are excluded from Android backup. The full notice, including cleanup and widget limitations, is in **Settings → Help & about → Privacy & online services**.

## Troubleshooting

Use **Settings → Help & about → Report a problem** or **Copy troubleshooting details**. Reports can include your device, settings, current music app, song and lyrics provider. Review them before sharing. Reports are not submitted automatically; submitting a GitHub issue requires a GitHub account.

## Building

Aftertone is a native Kotlin app using Jetpack Compose, Material 3 Expressive, Media3, OkHttp and kuromoji. It uses compileSdk 37, targetSdk 36 and minSdk 31.

```sh
./gradlew testDebugUnitTest assembleDebug
```

GitHub Actions builds APKs. Release tags use `android-vX.Y.Z`; signing configuration is required to produce updates compatible with existing installations. See [backend documentation](backend/README.md) for the service and [Releases](https://github.com/BOZKOW/aftertone-android/releases) for version history.

## Credits and license

Made by [BOZKOW](https://github.com/BOZKOW), [Claude Code](https://claude.com/claude-code), [NikkiHonzulu](https://github.com/NikkiHonzulu) and [Codex](https://openai.com/codex/).

**Aftertone is unofficial and is not made by, endorsed by, or affiliated with Spicy Lyrics.** Its lyrics animation and selected player features are adapted from [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics) and [Spicy Lyrics Mobile](https://github.com/spicylyrics/mobile).

Aftertone-specific design and implementation by [BOZKOW](https://github.com/BOZKOW) and the Aftertone contributors: the music-visualizer-first design, independent frequency response, output calibration, automatic sensitivity and listening-level memory, visualizer contrast and colors, native frosted and Liquid Glass materials, custom Focus artwork behavior, Android playback and layout refinements, signed installation verification, compatibility-update controls, cache provenance and troubleshooting. See [the detailed Aftertone credits](docs/CREDITS.md#aftertone-specific-work).

Licensed under [AGPL-3.0](LICENSE). See [Credits and acknowledgements](docs/CREDITS.md) for third-party code, fonts, libraries and artwork.
