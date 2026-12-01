# ReEnd-Native provenance

- Source: `ReEnd-Native/` supplied in the project folder by the project owner.
- Snapshot: `third_party/ReEnd-Native`, tree SHA-256
  `26576a1d40403176539473de1c5cd7d47ac2edd8df6fe0f4be95a0353fe53829`
  (254 files, computed 2026-12-01).
- Upstream package: `com.selios.reend`, version `0.1.0`.
- Upstream modules: `reend-foundation`, `reend-components`, `reend-patterns`,
  `reend-platform`, `reend-bom`, `samples/*`.
- Upstream licence file: **none found** in the supplied tree. The port keeps the
  source provenance and attribution in `NOTICE`; redistribution terms must be
  confirmed with the design-system owner before publishing binaries.
- Port method:
  - `reend-foundation` and `reend-components`/`reend-patterns` were copied into
    `commonMain` and their Android/JVM dependencies replaced by multiplatform
    equivalents.
  - Platform access (clipboard, haptics, back handling, blur capability) is an
    `expect`/`actual` API in `core:reend-platform`.
  - Fonts are declared in Compose Resources; Android also has an `androidMain`
    resource copy for the non-composable family values.
  - The public surface is catalogued in
    `android/feature/command/.../designlab/ReEndCatalog.kt` (194 symbols) and
    checked by `ReEndCatalogTest`.

## Upstream fixes made during the port

- `ReEndFormat`/`ReEndLanguage`: `java.time`, `java.text.NumberFormat` and
  `java.util.Locale` replaced by `kotlinx-datetime`, `kotlin.time` and explicit
  grouping/separators.
- `ReEndEffects.reEndBoxShadow`: Android `BlurMaskFilter` replaced by a portable
  outline paint; the glow presets are unchanged.
- `ReEndInView`: `LocalView` replaced by `LocalWindowInfo.containerSize`.
- `ReEndFileUpload`: Android `Uri`/`ClipData` drag-and-drop removed; the host owns
  the picker and file transfer.
- `ReEndShortcuts` / `ReEndCommandPaletteShortcut`: `View`-based global listeners
  replaced by the Compose key pipeline and a no-op registration handle.
- `ReEndThemePreference` / `ReEndViewFilterSort`: SharedPreferences replaced by
  in-memory stores; the app owns durable settings.
- `ReEndSignatureData`: Android-only `PlatformTextStyle(includeFontPadding)` removed.
- `ReEndDatePicker`: `YearMonth` shim implemented on top of `kotlinx-datetime`.
