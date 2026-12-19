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
