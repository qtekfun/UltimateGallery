# UltimateGallery

A refined, folder-based Android gallery whose flagship feature is **batch watermarking**: pick many
photos, place one watermark with your fingers (position, size, rotation), preview it on every photo
and export them all. Built for product photos (for example online marketplace listings), and growing into a
complete gallery.

[![CI](https://github.com/alforjadigital/UltimateGallery/actions/workflows/ci.yml/badge.svg)](https://github.com/alforjadigital/UltimateGallery/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/alforjadigital/UltimateGallery?sort=semver)](https://github.com/alforjadigital/UltimateGallery/releases/latest)

<p align="center">
  <a href="https://github.com/alforjadigital/UltimateGallery/releases/latest"><img src="https://raw.githubusercontent.com/rubenpgrady/get-it-on-github/refs/heads/main/get-it-on-github.png" alt="Get it on GitHub" height="80"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/alforjadigital/UltimateGallery"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a>
</p>

Part of the Ultimate family of apps. Package: `com.alforjadigital.ultimategallery`.

## Highlights

- Folder-based gallery on top of MediaStore, live updates, pinch-to-resize grids, drag-to-select.
- Hidden folders: app-only by default (nothing is touched on disk), or on the whole device with a
  `.nomedia` file when you ask for it (you choose the folder in Android's own picker: no access to all files).
- Watermark editor: image/logo, text and tiled marks; one finger moves, two fingers scale and rotate;
  snapping guides with haptics; independent portrait and landscape placements stored as fractions of the
  image, so the mark lands in the same relative spot on every photo whatever its resolution.
- Profiles (templates) and batch export in the background, with the originals never modified.
- Photo editor: light and color, filters, pen, shapes and text, blur or pixelate regions, and background
  removal (color based, fully offline) with a transparent or solid result.
- Viewer with zoom, shared-element transitions, thumbnail strip and video; crop and rotate editor;
  set a photo as the home and/or lock screen wallpaper, framed with your fingers.
- Material 3 Expressive, dynamic color, English and Spanish.
- **Fully offline**: no network permission, no Google Play Services, no analytics. FOSS dependencies only.

## Status

Version 1.0 is out. Releases, with the signed APK attached, are on [GitHub](https://github.com/alforjadigital/UltimateGallery/releases/latest);
F-Droid submission is next.

## Build

Requirements: JDK 21 and the Android SDK (platform 37).

```
./gradlew assembleDebug      # debug APK in app/build/outputs/apk/debug
./gradlew check              # ktlint, detekt, Android lint and unit tests
```

Run `./gradlew ktlintFormat` before committing.

## Documentation

- [`docs/requirements.md`](docs/requirements.md): what the app does
- [`docs/design.md`](docs/design.md): how it is built
- [`docs/tasks.md`](docs/tasks.md): the implementation plan and its progress
- [`CHANGELOG.md`](CHANGELOG.md) and [`RELEASING.md`](RELEASING.md)

## License

GPL-3.0-or-later, see [`LICENSE`](LICENSE). This choice is provisional until the owner confirms it.

UltimateGallery was functionally inspired by [EasyWatermark](https://github.com/rosuH/EasyWatermark)
(Apache-2.0). It is written from scratch and shares no code or design with it.
