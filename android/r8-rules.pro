# v12.4 size: R8 is used only to drop unused Kotlin-stdlib code. All app classes are kept whole (pages, widgets and receivers are
# reached by reflection / the manifest), names are not obfuscated and no optimisation is applied.
-keep class ir.nojum.calendar.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-dontobfuscate
-dontoptimize
-dontwarn **
-ignorewarnings
