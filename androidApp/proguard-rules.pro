# The widget is drawn through WorkManager, which makes these two by name. Shrinking would leave them without a constructor:
# the first then crashes the app at start, the second leaves the widget on its loading picture without any crash.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
