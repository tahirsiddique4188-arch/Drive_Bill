-repackageclasses 'o'
-allowaccessmodification
-optimizationpasses 5

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

-keep class com.drivebill.tahir.data.** { *; }
-keepattributes Signature
-keepattributes *Annotation*

-keep class com.drivebill.tahir.MainActivity { *; }
-keep class com.drivebill.tahir.service.UpiNotificationListenerService { *; }
-keep class com.drivebill.tahir.service.WhatsAppAutoSendService { *; }

-dontwarn com.google.zxing.**
-dontwarn okhttp3.**
-dontwarn okio.**
