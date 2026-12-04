# CameraX & Camera2 ProGuard / R8 rules
-keep class androidx.camera.camera2.** { *; }
-keep class androidx.camera.core.** { *; }
-keep class androidx.camera.lifecycle.** { *; }
-keep class androidx.camera.video.** { *; }
-keep class androidx.camera.view.** { *; }
-keep class androidx.camera.extensions.** { *; }

-keepattributes Signature
-keepattributes *Annotation*
