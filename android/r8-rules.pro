# v13.1.6 size: R8 full mode (the standalone R8 default) WITH optimisation, and renaming of library (Kotlin-stdlib) classes only.
# Every app class and member keeps its name and stays whole: pages, widgets and receivers are reached by reflection
# (Class.forName / getMethod by name) and the manifest. Validated on the JVM by running the R8-processed classes (app + tests +
# stdlib together, --classfile) through SettingsEffect and the layout-route test (see tools/size/README.md).
# Stack traces: app frames keep class/method names and line numbers; stdlib frames map back with build/mapping.txt.
-keep class ir.nojum.calendar.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-dontwarn **
-ignorewarnings
