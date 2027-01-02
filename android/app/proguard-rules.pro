# TrackIt alpha20 R8 keep rules.
# App data layer: Room entities/DAOs, workers, widget, models parsed
# reflectively by Gson/Room — keep names + members.
-keep class io.github.monkeyddavid09.trackit.data.** { *; }
-keep class io.github.monkeyddavid09.trackit.MainActivity { *; }
-keep class io.github.monkeyddavid09.trackit.Screen** { *; }
# Room generated impls are looked up by name (X_Impl).
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class **_Impl { *; }
# WorkManager workers instantiated reflectively by class name.
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context,androidx.work.WorkerParameters); }
# Gson: keep signatures/annotations for generic types.
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-keep class com.google.gson.** { *; }
# Coil/OkHttp/Okio service + reflection surfaces.
-keep class coil.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn coil.**
# Compose runtime snapshot/state internals.
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# Alpha21 Lottie: animation model classes parsed reflectively.
-keep class com.airbnb.lottie.** { *; }
-dontwarn com.airbnb.lottie.**
