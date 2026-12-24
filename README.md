# Tarneeb (Egyptian) - Clean Architecture, Kotlin Multiplatform
- domain: pure rules engine (model, usecase, repository interfaces) + SimpleBot AI. No Android/Firebase.
- data: repository implementations (in-memory placeholder, ready for Room/Firebase).
- presentation: GameViewModel (state holder driving a match against 3 bots) + Compose Multiplatform screens.
- androidApp: the Android application (MainActivity).
- desktopApp: a desktop run target, useful for quick checks; also renders screen PNGs.
- webApp: the web build (Kotlin/Wasm + Compose for Web). Same UI, served as a static site.
- iosApp: the Xcode project for iPhone/iPad. Same UI, linked from :presentation as a static framework named Tarneeb.

Open the folder in Android Studio and let Gradle sync (JDK 17+, Android SDK 34).

Run the Android app: pick the androidApp run configuration on a device/emulator (API 24+).
Run tests:        ./gradlew jvmTest
Run on desktop:   ./gradlew :desktopApp:run
Screen PNGs:      ./gradlew :desktopApp:screenshot  (into desktopApp/build/screenshots)

iOS (needs a Mac with Xcode 15+):
  open iosApp/iosApp.xcodeproj, pick a simulator or your iPhone, press Run.
  The first build calls ./gradlew :presentation:embedAndSignAppleFrameworkForXcode from the Xcode run-script phase,
  so Gradle needs a JDK (17) on that Mac. Set your team in Signing & Capabilities for a real device.
  Nothing in this repo was compiled for iOS on our Linux builder: Kotlin/Native Apple targets only build on macOS.

Web:
  ./gradlew :webApp:wasmJsBrowserDistribution
  The site is webApp/build/dist/wasmJs/productionExecutable - upload that whole folder to any static host.
  Open it on an iPhone in Safari and use Share -> Add to Home Screen; it runs full screen from the manifest.

Interpreted rules are listed in domain/RULES_NOTES.md
