# Tarneeb (Egyptian) - Clean Architecture, Kotlin Multiplatform
- domain: pure rules engine (model, usecase, repository interfaces) + SimpleBot AI. No Android/Firebase.
- data: repository implementations (in-memory placeholder, ready for Room/Firebase).
- presentation: GameViewModel (state holder driving a match against 3 bots) + Compose Multiplatform screens.
- androidApp: the Android application (MainActivity).
- desktopApp: a desktop run target, useful for quick checks; also renders screen PNGs.

Open the folder in Android Studio and let Gradle sync (JDK 17+, Android SDK 34).

Run the Android app: pick the androidApp run configuration on a device/emulator (API 24+).
Run tests:        ./gradlew jvmTest
Run on desktop:   ./gradlew :desktopApp:run
Screen PNGs:      ./gradlew :desktopApp:screenshot  (into desktopApp/build/screenshots)

Interpreted rules are listed in domain/RULES_NOTES.md
