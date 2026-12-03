# AURALIS — R8 qoidalari
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*, Exceptions, SourceFile, LineNumberTable

# Media3 session/Glance o'z consumer qoidalarini olib keladi. Bu yerda faqat ilovaga xos joylar:
# Glance ActionCallback klasslari nomi orqali yaratiladi
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
-keep class uz.dinov.auralis.widget.** { *; }

# Guava (Media3 orqali) ixtiyoriy annotatsiyalari
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
