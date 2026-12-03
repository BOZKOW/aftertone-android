Vibe Visualizer for Android 0.66.3 (beta). Android 12 or newer; it installs over earlier versions.

- Give the active lyric line a soft white glow alongside the existing held-word glow.
- Reuse the cached line effect without adding another blur pass. Low performance mode and the pause under Settings remain respected.
- Preserve media artwork when reopening the player, restore missing native artwork, and retry a failed Canvas stream once with a fresh lookup. Reopening also retries unavailable Canvas lookups.
