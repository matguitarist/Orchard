# shared

Data the app reads as is.

- `categories.json`: package name → App Library category id (`utilities`, `productivity`, `social`, `creativity`, `entertainment`, `reading`, `shopping`, `health`, `travel`, `games`, `other`). It wins over an app's own `android:appCategory`, which most apps leave out. The Android build packs this folder as assets (S-015).
