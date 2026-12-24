# Project-specific R8 rules. Most libraries ship their own consumer rules.
# Keep @Serializable navigation keys so the saved back stack can be restored.
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# Glance creates action callbacks by name. Its own rule keeps the class but not the constructor.
-keepclassmembers class * extends androidx.glance.appwidget.action.ActionCallback {
    <init>();
}
