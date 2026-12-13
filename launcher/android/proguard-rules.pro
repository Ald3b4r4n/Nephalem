# SDL e o motor chamam estas classes via JNI: não podem ser renomeadas nem removidas.
-keep class org.libsdl.app.** { *; }
-keep class org.diasurgical.devilutionx.** { *; }
-dontwarn org.libsdl.app.**
