# Hilt, kotlinx.serialization and Compose ship their own consumer rules.

# Glance runs widgets on WorkManager 2.7 (and Room 2.2), which creates its database and its input mergers with
# newInstance(). Their own rules keep these classes but not their constructors, which R8's full mode then removes: the
# app would crash whenever it starts, and no widget would ever be drawn.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }

# Glance finds placed widgets by the class name of their GlanceAppWidget, saved when they were set up. A name R8 chose
# can change in the next release, after which updates would no longer reach widgets placed before it.
-keepnames class * extends androidx.glance.appwidget.GlanceAppWidget
