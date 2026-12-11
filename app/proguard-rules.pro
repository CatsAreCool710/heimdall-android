# Keep the stack traces in release builds readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The engine's bindings (UniFFI) reach the library through JNA, which finds its classes and
# structures by reflection.
-dontwarn java.awt.**
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class uniffi.heimdall_mobile.** { *; }

# rustls-platform-verifier's Kotlin part is called from Rust through JNI, which R8 cannot see.
-keep, includedescriptorclasses class org.rustls.platformverifier.** { *; }

# Called from Rust through JNI by name.
-keep class fail.terrible.dev.heimdall.engine.HeimdallNative { *; }
