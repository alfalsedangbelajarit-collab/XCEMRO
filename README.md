# XCEMRO — Native Android Camera (Kotlin, Jetpack Compose, CameraX & Camera2)

XCEMRO adalah aplikasi kamera Android native dengan desain **Liquid Glass Black** yang dibangun menggunakan Kotlin, Jetpack Compose, CameraX `1.4.1`, Camera2 Interop, dan MediaStore API dengan dukungan kompatibilitas khusus untuk perangkat **Infinix** (MediaTek Helio / Dimensity & Transsion XOS) serta Android 8.0–15 (`minSdk 26`, `targetSdk 35`).

## Struktur Project

- `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml` — Konfigurasi Gradle Kotlin DSL & Version Catalog
- `app/build.gradle.kts` — Konfigurasi aplikasi (`com.xcemro.camera`), Compose BOM, CameraX, Coil, ExifInterface
- `app/src/main/AndroidManifest.xml` — Izin `CAMERA`, `RECORD_AUDIO`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, dan intent kamera
- `app/src/main/java/com/xcemro/camera/`
  - `MainActivity.kt` — Edge-to-edge host, permission flow, orientation listener, dan screen-flash brightness
  - `camera/XcemroCameraController.kt` — CameraX lifecycle binding, Camera2Interop tuning, capture foto, perekaman video, flash, zoom, fokus sentuh, dan fallback kompatibilitas Infinix
  - `camera/Camera2CapabilityInspector.kt` — Inspeksi `CameraCharacteristics` & profil hardware Camera2
  - `data/GalleryRepository.kt` — Query & hapus MediaStore (`DCIM/XCEMRO`) + pembaca EXIF
  - `viewmodel/CameraViewModel.kt` — State management reaktif
  - `ui/theme/Theme.kt`, `ui/components/LiquidGlassComponents.kt`, `ui/screens/*` — Antarmuka Liquid Glass Black, `PermissionScreen`, `CameraScreen`, dan `GalleryPreviewScreen`

## Cara Build APK Android

1. Buka folder root project ini di **Android Studio** (Ladybug / Meerkat atau lebih baru) dengan JDK 17 dan Android SDK 35 terpasang.
2. Biarkan Android Studio melakukan **Gradle Sync** (akan mengunduh Gradle 8.11.1 dan dependensi dari Google Maven / Maven Central).
3. Jalankan pada perangkat Infinix / Android melalui **Run > Run 'app'**, atau bangun APK lewat terminal:
   ```bash
   gradle assembleDebug
   ```
   APK hasil kompilasi akan berada di `app/build/outputs/apk/debug/app-debug.apk`.
