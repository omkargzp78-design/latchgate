-keep class net.zetetic.database.** { *; }
-keep class com.omkar.latchgate.FocusWorker { *; }
-keep class com.omkar.latchgate.DoomscrollAccessibilityService { *; }
-assumenosideeffects class android.util.Log {
    public static *** *(...);
}
