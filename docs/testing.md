# Testing

Four kinds of test, and what each one proves.

| Where | What it is | What it proves |
|---|---|---|
| `core/data/src/test` | JVM and Robolectric tests | Parsing, classification, the database and its migrations, OCR rules, translation gates. Room tests open a real database file written by an earlier version. |
| `feature/*/src/test` | JVM tests | The rules a screen applies before it draws anything, such as what each shelf holds. |
| `app/src/test/.../screenshots` | Paparazzi | Every screen, rendered from the real composables in both themes and both languages, compared against the recorded image. This is also the screenshot set: one file per screen, per theme, per language. |
| `app/src/test/.../ScreenUiTest.kt` | Robolectric + Compose UI | Screens driven the way a person drives them: the library shows the books it was given, tapping a book opens that book, an empty library says so, the liked shelf asks for liked books, the online-details row turns itself off when tapped. |

## Why the UI tests run separately

Paparazzi renders through layoutlib in the same JVM as the rest of the app's unit tests. When the
Compose UI tests run in that JVM after the screenshot tests, the Compose clock never goes idle and
the interaction tests fail with `AppNotIdleException` - not because the screen is wrong, but
because two renderers are fighting over one process. So the default task excludes them:

```
./gradlew :app:testDebugUnitTest                       # screenshots and everything else
./gradlew :app:testDebugUnitTest --tests '*ScreenUiTest'   # the screens, driven
```

Both are real runs. A claim about a screen in a report has to come from one of them.

## The screenshot suite and SDK 36 (known, open)

Play requires new apps and updates to target API 36, so `compileSdk` and `targetSdk` are 36 in every
module. Paparazzi 1.3.5 bundles layoutlib up to API 35 only, so with `compileSdk = 36` every
screenshot test fails before it draws anything:

```
java.util.NoSuchElementException: Array contains no element matching the predicate  (Renderer.kt)
kotlin.UninitializedPropertyAccessException: lateinit property sessionParamsBuilder has not been initialized
```

Tried and rejected: Paparazzi `2.0.0-alpha06` is built with Kotlin 2.4.21 and the project is on
2.0.21 (`Module was compiled with an incompatible version of Kotlin. The binary version of its
metadata is 2.4.0, expected version is 2.0.0`); `2.0.0-alpha01` does match Kotlin 2.0.21 but has no
layoutlib entry for API 36 either, so it fails the same way.

How frames are recorded meanwhile: in a scratch checkout set `compileSdk`/`targetSdk` back to 35,
run `recordPaparazziDebug`, then restore them. Layout does not depend on the compile SDK, and the
shipped build stays on 36. The app itself compiles, builds and signs on 36 - only this suite is
blocked.

The real fix, when the toolchain moves: Kotlin 2.4.21 + AGP 8.13 + Gradle 8.13 + Paparazzi
2.0.0-alpha06 in one step, or move the screenshot tests into their own module whose `compileSdk`
stays 35 (which also means the feature modules it consumes must stay at 35, because a module built
against 35 cannot consume a 36 AAR).
