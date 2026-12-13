# R8 may rename and optimise unused implementation details in the release APK.
# Keep source line numbers for useful crash locations while allowing the small size reduction
# needed on low-memory Android TV devices.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
