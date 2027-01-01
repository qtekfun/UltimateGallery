# UltimateGallery — Design

## 1. Stack
- Kotlin, Jetpack Compose, Material 3 (Expressive APIs, dynamic color), minSdk 31, targetSdk latest stable.
- Navigation: Navigation Compose with `SharedTransitionLayout` for grid → viewer.
- DI: Hilt. Async: coroutines + Flow.
- Data: MediaStore (media), Room (profiles, hidden folders, settings that need queries), DataStore (simple preferences).
- Images: Coil 3 for thumbnails and previews. Video: Media3 ExoPlayer.
- Background work: WorkManager (export batches) with foreground notification.
- Build: Gradle version catalog, KSP, R8 enabled, reproducible-build friendly (F-Droid). No proprietary dependencies, no Play Services.
- Tests: JUnit, Turbine, Robolectric, Compose UI tests.

## 2. Module layout
Single Gradle module `app`, clean package boundaries (split into modules later only if build time requires it):

```
com.alforjadigital.ultimategallery
├─ core/        design system, theme, motion, haptics, utils
├─ data/
│  ├─ media/    MediaStore repository, paging, observers, file ops
│  ├─ db/       Room entities and DAOs
│  └─ prefs/    DataStore
├─ domain/      models (Folder, MediaItem, WatermarkProfile, Placement), use cases
├─ feature/
│  ├─ gallery/  folders home, folder grid, selection
│  ├─ viewer/   pager, zoom, strip, video, info
│  ├─ watermark/ editor canvas, strip, profiles, export UI
│  ├─ edit/     crop and rotate
│  └─ settings/
└─ render/      shared watermark renderer + export pipeline
```

## 3. Key models

```kotlin
enum class Orientation { PORTRAIT, LANDSCAPE } // square -> LANDSCAPE

data class Placement(
    val centerX: Float,   // 0..1 of image width
    val centerY: Float,   // 0..1 of image height
    val sizeFraction: Float, // watermark width as fraction of image width
    val rotationDeg: Float,
)

sealed interface WatermarkSource {
    data class Image(val uri: Uri) : WatermarkSource
    data class Text(val text: String, val style: TextStyleSpec) : WatermarkSource
    data class Tiled(val base: WatermarkSource, val angleDeg: Float, val spacing: Float, val offset: Offset) : WatermarkSource
}

data class WatermarkProfile(
    val id: Long, val name: String,
    val source: WatermarkSource, val opacity: Float,
    val portrait: Placement, val landscape: Placement,
    val export: ExportSettings,
)
```

Tiled marks are defined by pattern parameters relative to image width, so they scale with resolution.

## 4. Rendering (single code path)
`WatermarkRenderer.draw(canvas, imageSize, profile, orientation)` is used by:
- the live editor canvas (Compose `drawIntoCanvas`),
- the batch thumbnail strip (downscaled bitmaps),
- the export pipeline (full resolution `Bitmap`/`Canvas`).

All geometry is derived from fractions × image size, so preview and export match exactly regardless of resolution. Rotation and scale pivot around the watermark center.

## 5. Gesture handling (editor)
- One pointer: translate. Two pointers: simultaneous scale + rotate via `detectTransformGestures`, applied to the active orientation's `Placement`.
- Convert between screen px and image fractions with the canvas-to-image matrix (accounts for letterboxing).
- Snapping: compare center and edges against targets (center, edge margins, configured margin); snap within a threshold, show guide lines, play a haptic tick once per snap entry.
- Handles for precise scale/rotate are optional overlays on the selected mark.
- Undo/redo via a bounded stack of `Placement`/opacity/source snapshots.

## 6. Export pipeline
1. For each selected item: decode with `ImageDecoder` (honoring EXIF orientation, downsampling if resize is set; avoid OOM using sampled/tiled decoding for very large images).
2. Determine orientation from the displayed (post-EXIF) size; pick that bucket's `Placement`.
3. Draw watermark with the shared renderer.
4. Encode to the chosen format/quality; write via `MediaStore.Images` insert with `RELATIVE_PATH` to the destination folder, using `IS_PENDING` while writing.
5. Copy EXIF according to setting (keep / strip location / strip all) using `ExifInterface`.
6. Report progress via `WorkManager` progress data; final summary with results and failures.

A `CoroutineWorker` runs the batch as a foreground service with a progress notification and cancel action. Items run sequentially (memory) with a small parallelism option for small images.

## 7. Media layer
- Folders: query `MediaStore.Files` for images and videos grouped by `BUCKET_ID`; cover = newest item; counts cached and refreshed on `ContentObserver` events.
- Items: paged query per bucket ordered by `DATE_TAKEN` desc (fallback `DATE_ADDED`). Date headers computed in the UI layer.
- File operations: `createWriteRequest` (overwrite, move), `createTrashRequest` (delete), `createDeleteRequest` (permanent delete only if the user explicitly asks), `RELATIVE_PATH` updates for move, insert+stream copy for copy, `DISPLAY_NAME` update for rename. Each request surfaces the system consent dialog and handles the result.

## 8. Hidden folders
- Room table `hidden_folder(bucketId PK, name, hiddenAt)`.
- Combined into the folder flow: `folders = allFolders.filter { it.bucketId !in hidden }`.
- App folder catalog: a local, editable list of known app folder names/paths (WhatsApp Images/Video/Animated GIFs/Stickers, Telegram, Screenshots, Instagram, etc.), matched against real buckets. The settings screen shows only the ones detected on the device.
- First-run sheet offers detected app folders, WhatsApp pre-checked, nothing applied without confirmation.

### 8b. Hiding on the whole device (`.nomedia`)
- `DeviceHidingRepository` (`data/folders`) creates or deletes an empty `.nomedia` through the Storage Access Framework. The first time, `FolderAccessDialog` explains it and opens the system's folder picker (`ACTION_OPEN_DOCUMENT_TREE`) at that folder; the grant is kept, and a grant on a folder above is enough. There is no `MANAGE_EXTERNAL_STORAGE`: Google Play does not allow it for photos and videos.
- `DeviceFolderIds` turns the path of a folder into the identifier of the picker (`primary:Pictures/Trips`). The marker is created with an unknown type, because with a known one the provider adds an extension to the name; the name of the result is checked.
- The folder's directory is resolved from the MediaStore (`VOLUME_NAME` + `RELATIVE_PATH` of one item of the bucket → `StorageManager.getStorageVolume(uri).directory`). After writing, `MediaScannerConnection.scanFile` rescans the folder (bounded wait).
- Room table `device_hidden_folder(path PK, name, relativePath, hiddenAt)` (migration 2→3) keeps the folders hidden this way, because the MediaStore stops listing them. `FolderRepository` also filters them out by relative path so they disappear at once, even before the scanner catches up.
- `DeviceHidingRules.canHide` refuses the volume root, the standard top-level folders and `Android/data|obb`.
- `DeviceStorage` abstracts the access, the marker, the directory lookup and the rescan so the repository is unit-tested against a temp directory.

### 8c. Settings backup
- `data/backup/BackupCodec`: the file format (`format: "ultimategallery-settings"`, `schema: 1`) with the preferences and the profiles (as produced by `ProfileCodec`). Reading is tolerant and defensive: unknown keys and enums fall back to defaults, and every value is clamped to the range the app allows (columns, quality, placements, file name pattern, destination without `..`). Files over 1 MB are refused.
- `data/backup/SettingsBackup`: `export()` and `restore()` over `SettingsRepository` and `ProfileRepository`. `lastProfileId` and `appFoldersOffered` are internal state and never travel. A profile already present with identical content is skipped, so importing twice adds nothing; a name clash is added as "<name> imported".
- Image watermarks point at this install's private storage, so they are exported as the default text mark.
- UI: Settings → Backup uses `CreateDocument` / `OpenDocument` (no permissions) and a confirmation dialog before importing.

## 9. Gallery UI details
- Home: toggle grid of folder cards ↔ list. Grid is `LazyVerticalGrid` with a pinch-driven column count: track pinch scale, animate item size continuously, snap to the nearest column count on release, persist per grid type.
- Folder grid: same pinch behavior, sticky date headers, drag-to-select with auto-scroll.
- Selection bar: animated contextual top bar + bottom actions. The Watermark action is the prominent button.
- Viewer: `HorizontalPager` + transformable zoom layer, shared element from grid, drag-down-to-dismiss with scale/alpha, bottom thumbnail strip, Media3 for videos.

## 10. Crop and rotate
- Custom composable with draggable crop frame, aspect ratio chips, rotate 90° button and straighten dial.
- Rotation animates with a spring on the image and frame together (scale to fit during the turn). Flip animates on the axis.
- Save: on confirm, apply per the save-behavior setting (overwrite / copy / ask). For JPEG with pure 90° steps and no crop, write the EXIF orientation flag instead of re-encoding when possible.

## 10b. Photo editor
- `domain/edit/PhotoEdit`: the immutable document. `Adjustments` (seven values), `FilterChoice` (preset + intensity), `covers`
  (blur/pixelate brush strokes), `annotations` (strokes, shapes, text notes) and an optional `BackgroundEdit` (mask operations,
  feather and fill). Points are `EditPoint(x, y)` in fractions of the image; widths and text sizes are fractions of the short
  side. Every annotation has a stable id for selection.
- `domain/edit/ColorMatrices` (pure): 4×5 color matrices for each adjustment and preset, composition and intensity blending.
  The same values feed `android.graphics.ColorMatrix` (render) and Compose `ColorMatrix` (filter thumbnails).
- `domain/edit/BackgroundMask` (pure, on `IntArray` pixels and a `ByteArray` alpha mask): scanline flood fill by color
  distance (redmean-weighted RGB) from a seed's 5×5 average; automatic removal floods from every border pixel close to the
  median border color; brush stamps along the stroke; feather is a two-pass box blur of the mask.
- `domain/edit/PixelOps` (pure): unsharp-mask sharpening processed in row bands.
- `domain/edit/AnnotationGeometry` (pure): hit testing (stroke distance to polyline, shape bounds), moving and normalizing
  items, arrow heads.
- `render/edit/PhotoEditRenderer`: the single render path. `renderBase` applies color (one composed `ColorMatrix`), sharpen,
  vignette (radial gradient), covers (the stroke path painted with a `BitmapShader` of a blurred — downscale/upscale with
  filtering — or pixelated — downscale/upscale without filtering — copy) and the background mask with its fill.
  `AnnotationPainter` draws strokes, shapes and text (`StaticLayout`, typefaces through `FontLibrary` and `MarkTypefaces`) on any
  `Canvas` given the image size. Saving renders base + annotations at full resolution. The preview renders the base
  asynchronously at a 1600 px long edge (latest edit wins) and draws the annotations live on top with the same
  `AnnotationPainter` through `drawIntoCanvas`, so dragging items costs no re-render.
- `data/edit/ImageEditor.renderPhotoEdit` + `MediaEditSaver.saveEdit`: same copy/overwrite plumbing as crop. The output format is
  the source format, or PNG when the result has transparency and the source format has none; overwriting only happens when the
  output format equals the source format, otherwise a copy is saved and the UI says so. The editor decodes with a 16 MP budget.
- `feature/photoedit`: `PhotoEditorScreen` (stage + tool tabs: Adjust, Filters, Draw, Text, Blur, Background; side panel in
  landscape), `PhotoEditorViewModel` (document, tool settings, `SnapshotHistory<PhotoEdit>` undo/redo with slider coalescing,
  preview rendering, save), discard confirmation on back. A checkerboard is drawn behind the image so transparency is visible.
  The stage zoom (`StageViewport`, `StageZoomState`) is view state only: one finger paints, draws or moves items; two fingers
  always zoom (1x to 8x, around the fingers) and pan within bounds. A stroke interrupted by a second finger within 150 ms or
  before it travels the touch slop is dropped, so pinching never paints. Double tap zooms in tools where a tap does nothing.

## 11. Motion and polish
- Material 3 Expressive shapes and motion springs, subtle haptics (snap, selection, rotation detent).
- Predictive back, edge-to-edge, per-screen insets handling, foldable/tablet two-pane layouts where useful.
- Custom launcher icon (adaptive + monochrome themed icon).

## 12. Release and CI
- GitHub Actions: build, lint, unit tests on PRs; signed APK/AAB attached to GitHub Releases on version tags (no release-please; manual tagging with a changelog).
- F-Droid ready from day 1: `fastlane/metadata/android/{en-US,es-ES}` with descriptions, changelogs, screenshots; reproducible builds; all dependencies FOSS. F-Droid submission after 1.0.
- License: decide with the owner before first release (default proposal: GPL-3.0 or Apache-2.0; confirm).
- At the end of the plan: icon, screenshots and store listing material.

## 12b. Wallpaper
- `feature/wallpaper/WallpaperScreen`: the photo is drawn with `ContentScale.Crop` in a frame with the aspect of the screen held upright (`maximumWindowMetrics`, short × long side); zoom (1–5×, cover) and pan are applied with `graphicsLayer` and clamped so no edge ever shows.
- `data/wallpaper/WallpaperGeometry` (pure, unit-tested) turns zoom and pan into a crop in fractions of the photo, and plans the decode: scale so the crop just covers the screen (never enlarging), then cut. `WallpaperSetter` decodes with `ImageDecoder` (`setTargetSize` + `crop`, EXIF orientation applied) and calls `WallpaperManager.setBitmap(bitmap, null, true, FLAG_SYSTEM | FLAG_LOCK)`. `SET_WALLPAPER` is a normal install-time permission.
- Known gaps are listed in requirements §4.1.

## 13. Implementation notes (deviations and clarifications)
- Tiled marks: the pattern angle is the placement rotation (so two-finger rotation edits it per orientation) and the placement center anchors the lattice; `WatermarkSource.Tiled` carries `spacing`, `staggerX` and `staggerY` instead of `angleDeg` and `offset`.
- Items of a folder are loaded as one thin list (id, uri, date, size) refreshed on MediaStore changes instead of a paged query: select-all and drag ranges need the full list, and the projection is cheap even with tens of thousands of items. Thumbnails are loaded lazily through `ContentResolver.loadThumbnail`.
- Export jobs and their results are exchanged through `ExportController` (see `domain/export`), backed by WorkManager.
