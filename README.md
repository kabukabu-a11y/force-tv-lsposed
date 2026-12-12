# Force TV for LSPosed

**No root?** Use [Force TV Patches for Morphe](https://github.com/kabukabu-a11y/force-tv-patches) instead — it patches the app itself and works without root or a bootloader unlock.


Fork of [1-AlenToma/bluestacks_tv_mode_lsposed](https://github.com/1-AlenToma/bluestacks_tv_mode_lsposed).
Makes the apps you tick in the module scope load their Android TV (Leanback) UI.
This fork keeps the original behaviour and makes it work on Android 17 and current Xposed frameworks.

## What changed from upstream

- **Android 17:** `Build.CHARACTERISTICS` is a static final field, and apps targeting SDK 37 reject writing it via reflection (`IllegalAccessException`). The module now tries a normal write, then clears the FINAL flag on the reflected field and retries. If both fail, the `SystemProperties` hook (`ro.build.characteristics=tv`) still applies.
- **Two entry points in one APK:**
  - Modern libxposed API 101/102 (`META-INF/xposed/java_init.list`) for **Vector 2.1+ / LSPosed 2.x**, the frameworks that run on Android 17.
  - Legacy Xposed API 82 (`assets/xposed_init`) for LSPosed 1.x (e.g. BlueStacks). Only one of them installs hooks per process.
- **Real TV resources:** `ResourcesImpl.updateConfiguration` is hooked so resource selection uses the `-television` qualifiers, not only what `getConfiguration()` reports. The patched configuration is a copy; the caller's object is not modified.
- `hasSystemFeature(String, int)` is hooked as well as `hasSystemFeature(String)`; multitouch / faketouch features report false together with touchscreen.
- **No yellow focus box on phones:** real TV builds disable Android's default focus highlight (`config_useDefaultFocusHighlight=false`), but phones such as Pixel keep it on, so apps in TV mode drew a yellow-green box around the focused view. `View.isDefaultFocusHighlightNeeded` is hooked to return false, as on a TV. App-drawn focus styles are unchanged.
- **Fullscreen:** the status bar (clock) and navigation bar are hidden in the apps in scope, since TVs have neither. Swipe from the edge to show them briefly. Applied on every resume and whenever the window regains focus.
- Hooks only the first package of each process; the toast shows once, in the main process.
- New application id `io.github.kabukabu.bstvmode`, so it is not confused with the upstream APK (different signing key). Uninstall the upstream module first if you used it.
- The signing key that was committed upstream (`keys/`) is removed; release APKs are signed with a private key.
- Build: AGP 9.2, compile/target SDK 37, Java 21, GitHub Actions CI.

## Use

1. Install the APK from Releases.
2. LSPosed / Vector → Modules → **Force TV (LSPosed)** → enable, tick only the apps you want in TV mode (not system components).
3. Force stop the app and open it. A "TV Mode Activated" toast confirms the hook. Logs are tagged `BSTVMode`.

Requirements: Android 9–17, root with Zygisk, LSPosed 1.x (legacy) or Vector 2.1+ / LSPosed 2.x (modern).

Note: confirmed working on OnePlus Pad 4 (Android 17) with v2.0.0.

---

# 日本語

**root化していない端末では** [Force TV Patches（Morphe用）](https://github.com/kabukabu-a11y/force-tv-patches) を使ってください。アプリ自体にパッチを当てるので、root もブートローダー解除も不要です。

[1-AlenToma/bluestacks_tv_mode_lsposed](https://github.com/1-AlenToma/bluestacks_tv_mode_lsposed) のフォーク。スコープで選んだアプリに Android TV（Leanback）版の UI を読み込ませる LSPosed モジュールを、Android 17 と今の Xposed フレームワークで動くようにしたもの。

主な変更

- Android 17 対策：SDK 37 対象アプリでは static final の `Build.CHARACTERISTICS` を書き換えられない。通常の書き込み → FINAL フラグを外して再試行 → だめなら `ro.build.characteristics` の SystemProperties フックで補う
- 新しい libxposed API 101/102（Vector 2.1+ / LSPosed 2.x）と旧 API 82（LSPosed 1.x、BlueStacks）の両方に対応。1プロセスでフックは1回だけ
- `ResourcesImpl.updateConfiguration` をフックし、リソース選択自体を `-television` に（設定はコピーを書き換え）
- `hasSystemFeature(String, int)` もフック、マルチタッチ系も false
- Pixel などで出ていた黄色いフォーカス枠（Android 標準のフォーカスハイライト）を、実機 TV と同じく非表示に
- 全画面表示：スコープ内のアプリでステータスバー（時計）とナビゲーションバーを隠す（TV にはないため）。端からスワイプで一時表示。復帰時とフォーカスが戻るたびに再適用
- アプリIDを `io.github.kabukabu.bstvmode` に変更（元の APK とは署名が違うので、使っていた場合は先にアンインストール）
- 上流でコミットされていた署名鍵（`keys/`）を削除
- OnePlus Pad 4（Android 17）で動作確認済み（v2.0.0）
