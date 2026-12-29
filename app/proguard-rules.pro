# Add project specific ProGuard rules here.
# Optimize and obfuscate DEX bytecode for Play Console requirements
-repackageclasses ''
-allowaccessmodification
-renamesourcefileattribute SourceFile

# WebView rules
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
