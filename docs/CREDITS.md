# Credits and acknowledgements

Aftertone is an unofficial project. It is not made by, endorsed by, or affiliated with Spicy Lyrics.

Made by [BOZKOW](https://github.com/BOZKOW), [Claude Code](https://claude.com/claude-code), [NikkiHonzulu](https://github.com/NikkiHonzulu) and [Codex](https://openai.com/codex/).

The lyrics animation (word and letter springs, fill gradient, line dimming and blur), the instrumental-break dots, the
credits layout and the way romanization is done are adapted from [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics)
by Spikerko and the Spicy Lyrics contributors (GNU AGPL-3.0). Its spring model is adapted from
[spr](https://github.com/Fraktality/spr) by Fraktality (MIT).

Features adapted/inspired from [Spicy Lyrics Mobile](https://github.com/spicylyrics/mobile) by TheX24 (GNU AGPL-3.0): background vocals in
brackets and a song's own lyrics delay, the lyric clock that reads music apps' position reports, the timing kept per
audio output, the lookup order (the first source alone, then the rest at once, better timing winning), the back-off
for failing sources, independently bounded source requests, the song-change handling at the end of a track, the cleaning of
file names, word timing in LRC lyrics and the translations under their lines, the delay per music app, the Canvas
behind the lyrics, the small window's line at the top, the One UI widget size fix, animated-artwork lookup and initial player setup, your
own background color, Keep syllable pace, the language of the lyrics' own translations, the Unison, LRCMux, lrc.red,
KuGou, QQ Music and Kuwo sources, the translation services, session stickiness, Spicy Lyrics' Canvas service, Ambient
mode, the widget, the Now Playing layout, its transport and timeline, reading the Spotify song ID and
the player's own buttons from Android, Chinese read by word, keeping lyrics longer, and the optional lyric-source
merge matcher (preferred wording with safely matched donor timing). Its LRCMux source is itself
adapted from Lyrica's lrcmux adapter (MIT).

Japanese, Korean and Chinese romanization by line, Join split words, Up next and name scrolling are adapted from Spicy Lyrics
6.5 (romanization by TheX24 for Spikerko/spicy-lyrics).

Winter decorations are inspired by Spicy Lyrics' winter mode and implemented with Aftertone's native Android renderer.
Aftertone's frosted and Liquid Glass materials use its native Android renderer.

## Aftertone-specific work

Aftertone's own product direction, design choices and development are led by BOZKOW with the collaborators credited above. It is built around audio visualization, with lyrics as an optional feature. Alongside the upstream adaptations, work developed for Aftertone includes:

- The visualizer's independent bass, midrange and treble response, output calibration, saved listening-level references, automatic sensitivity tuning and background-aware bar colors.
- Aftertone's frosted and Liquid Glass materials, tinting, refraction and rendering optimizations.
- Custom Focus behavior for instrumental breaks and artwork transitions, plus the integration of lyrics, artwork and visualization across Aftertone's layouts.
- Local-file playback and Android music-player integration, artwork recovery and device-specific audio/rendering fixes.
- The shared-service installation verification, signed requests, compatibility-update screen and source-aware cache-retention implementation.
- Troubleshooting reports, privacy information and the integration of remotely scheduled seasonal effects into the native interface.

These are areas of Aftertone-specific implementation and refinement, not a claim that every underlying technique or dependency is original. The adaptations listed above remain credited to their authors; open-source software licences and content/API permissions are separate requirements.

## Fonts, libraries and artwork

Aftertone’s default app and lyrics font is [Outfit](https://github.com/Outfitio/Outfit-Fonts), bundled with its SIL Open Font License 1.1.

The lyrics font option "Spicy Lyrics" uses [Inter](https://rsms.me/inter/) by Rasmus Andersson (SIL Open Font
License 1.1). Japanese romanization uses [kuromoji](https://github.com/atilika/kuromoji) (Apache 2.0); Chinese uses
the dictionaries of [pinyin](https://github.com/hotoo/pinyin) 4.0.0 by 闲耘 (MIT).

The optional dance artwork is fetched from [Guyutongxue’s project](https://github.com/guyutongxue/shigure-ui-dance-css), which credits [ががめ](https://x.com/utsugame) for the original animation and illustration. The artwork and its CSS are not bundled in the APK.

Aftertone is licensed under the [GNU AGPL-3.0](../LICENSE). Existing copyright and licence notices remain in the source files.
