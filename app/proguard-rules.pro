-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'o'
-keep class com.op12.governor.MainActivity { *; }
-keep class com.topjohnwu.superuser.** { *; }
-dontwarn com.topjohnwu.superuser.**
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
