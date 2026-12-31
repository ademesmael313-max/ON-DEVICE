# Add project specific ProGuard rules here.
# SnapSort keeps all processing on-device; these rules only preserve
# Room/Hilt generated code that must survive shrinking in release builds.

# Room
-keep class androidx.room.** { *; }
-dontwarn androidx.room.paging.**

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class *Module { *; }
-keep class *Module_* { *; }

# DataStore / kotlinx.serialization (not used for OCR text)
-keep class kotlinx.serialization.** { *; }

# Keep entities (Room) — field names are referenced by generated code
-keep class com.snapsort.app.core.data.local.entity.** { *; }
-keep class com.snapsort.app.core.data.local.dao.** { *; }
