# Keep application rules here as release optimizations are introduced.

# The tab state ViewModel is created reflectively by SavedStateViewModelFactory with a
# SavedStateHandle constructor. R8 must not strip that constructor in minified release builds.
-keepclassmembers class com.luminous.browser.ui.tabs.BrowserViewModel {
    <init>(androidx.lifecycle.SavedStateHandle);
}

# BlockingStatsViewModel is instantiated reflectively by the default ViewModel factory, which needs
# a no-argument constructor. R8 must not strip it in minified release builds.
-keep class com.luminous.browser.privacy.BlockingStatsViewModel {
    <init>();
}
