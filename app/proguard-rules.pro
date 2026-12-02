-repackageclasses 'q'
-allowaccessmodification
-overloadaggressively
-mergeinterfacesaggressively
-optimizationpasses 7
-optimizations !code/simplification/arithmetic,!field/*,!class/merging/*

-renamesourcefileattribute ""

-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNull(...);
    public static void checkNotNullParameter(...);
    public static void checkNotNullExpressionValue(...);
    public static void checkExpressionValueIsNotNull(...);
    public static void checkReturnedValueIsNotNull(...);
    public static void checkFieldIsNotNull(...);
    public static void throwNpe(...);
    public static void throwUninitializedPropertyAccessException(...);
}

-assumenosideeffects class kotlinx.coroutines.DebugKt {
    boolean getASSERTIONS_ENABLED() return false;
    boolean getDEBUG() return false;
    boolean getRECOVER_STACK_TRACES() return false;
}

-assumenosideeffects class kotlinx.coroutines.internal.FastServiceLoader {
    boolean getANDROID_DETECTED() return true;
}

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
}

-keep class * implements androidx.startup.Initializer {
    void <init>();
}

-keepattributes *Annotation*
