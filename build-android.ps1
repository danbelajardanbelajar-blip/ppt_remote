# Build Android Client
Write-Host "Building Android App..."
cd android-client
.\gradlew assembleDebug
.\gradlew bundleRelease

Write-Host "Build complete!"
Write-Host "Debug APK: android-client/app/build/outputs/apk/debug/app-debug.apk"
Write-Host "Release AAB: android-client/app/build/outputs/bundle/release/app-release.aab"
cd ..
