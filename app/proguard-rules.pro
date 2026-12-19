# Preserve line numbers and source filenames for diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database, Entities, DAOs, and TypeConverters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class com.example.data.local.** { *; }

# Domain & Data Models / Backup JSON Serialization
-keep class com.example.domain.** { *; }
-keep class com.example.billing.** { *; }

# Android Components (Activity, Receivers, Workers, Widgets)
-keep class com.example.MainActivity { *; }
-keep class com.example.notifications.** { *; }
-keep class com.example.widgets.** { *; }

# Kotlin Coroutines & Serialization Metadata
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Google Play Billing Library
-keep class com.android.billingclient.api.** { *; }
-dontwarn com.android.billingclient.api.**

# AndroidX Biometric
-keep class androidx.biometric.** { *; }
