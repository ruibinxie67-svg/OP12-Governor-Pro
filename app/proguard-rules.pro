-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'o'
-renamesourcefileattribute OP12
-keep class com.op12.governor.MainActivity { *; }
-keep class com.topjohnwu.superuser.** { *; }
-dontwarn com.topjohnwu.superuser.**
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
