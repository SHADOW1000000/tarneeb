# Tarneeb (Egyptian) - Clean Architecture, Kotlin Multiplatform
- domain: pure rules engine (model, usecase, repository interfaces). No Android/Firebase.
- data: repository implementations (in-memory placeholder).
- presentation: state holders / ViewModels (UI comes later).
Run tests: ./gradlew jvmTest   (open the folder in Android Studio, let Gradle sync)
Interpreted rules are listed in domain/RULES_NOTES.md
