# The Android compatibility test loads the saved-look decoder by name.
-keep class com.hellofairy.expand.Look { *; }
-keep class com.hellofairy.expand.MainActivityKt { *** decodeLook(...); }
