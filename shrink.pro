# Android finds these by the names in the manifest. R8 may shrink everything else.
-keep class com.khoryz666.waypoint.** extends android.app.Application
-keep class com.khoryz666.waypoint.** extends android.app.Activity
-keep class com.khoryz666.waypoint.** extends android.app.Service
-keep class com.khoryz666.waypoint.** extends android.content.BroadcastReceiver
-dontwarn kotlin.**
-dontwarn org.jetbrains.annotations.**
