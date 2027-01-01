# TrackIt: keep the JS bridge callable from the bundled web app.
-keepclassmembers class io.github.monkeyddavid09.trackit.MainActivity$Bridge {
    public *;
}
