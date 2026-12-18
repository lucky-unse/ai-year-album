# Release sideload build. ML Kit and Play services ship their own consumer rules.
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
