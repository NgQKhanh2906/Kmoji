# ProGuard / R8 baseline rules
-keepattributes *Annotation*

# Strip verbose, debug, and info logs in Release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
