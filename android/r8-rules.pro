# v13.1.6 size: R8 full mode (the standalone R8 default) WITH optimisation, and renaming of library (Kotlin-stdlib) classes only.
# Every app class and member keeps its name and stays whole: pages, widgets and receivers are reached by reflection
# (Class.forName / getMethod by name) and the manifest. Validated on the JVM by running the R8-processed classes (app + tests +
# stdlib together, --classfile) through SettingsEffect and the layout-route test (notes at the top of tools/size/charscan.py).
# Stack traces: app frames keep class/method names and line numbers; stdlib frames map back with build/mapping.txt.
-keep class ir.nojum.calendar.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
# v13.1.7: no blanket -dontwarn ** / -ignorewarnings. A full R8 run against android-36 + kotlin-stdlib reports exactly one
# missing reference: the compile-time-only JetBrains nullability annotations Kotlin writes on every member (not needed at runtime).
-dontwarn org.jetbrains.annotations.**
