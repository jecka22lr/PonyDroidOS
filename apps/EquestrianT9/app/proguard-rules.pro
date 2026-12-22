-dontwarn androidx.annotation.**
# Android makes the settings pages again by name
-keep public class * extends android.app.Fragment { public <init>(); }
-keepattributes SourceFile,LineNumberTable
