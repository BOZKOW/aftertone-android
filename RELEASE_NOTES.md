Aftertone 0.69.0

- Restored Spring lyrics with improved transitions after instrumental breaks.
- Stabilized artwork changes and improved high-resolution cover retries.
- Fixed credit placement, preserved linked maker/uploader attribution, and cached profile pictures.
- Added provider service status and expanded privacy information.
- Enforced original-fetch expiry across Spicy lyric caches, merged results and translations; legacy entries without verified age are discarded. Spicy responses now require verified cache-age headers from the shared service; other providers remain available if these are missing.
- Added seven-day widget lyric expiry with a “Play a song” placeholder. Android may defer background widget refreshes.
- Improved local-audio visualizer timing and stopped Spotify recovery from automatically starting playback.
- Fixed the timeline’s zero position and hid player controls and the visualizer while browsing lyrics.
- Refined lyric blur boundaries and fixed a rendering crash.
- Reduced redundant glass/background sampling, frost redraw allocations and animation-setting queries without lowering rendering quality.
- Updated the Aftertone logo with a raised, inverted bar mark.
