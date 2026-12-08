# Elvira

A quiet, local-first reading app for Android. Your books stay on your phone: Elvira keeps a shelf of the EPUB, PDF and TXT files
you already own, reads their details out of the files themselves, reads them on the same
screen, and keeps what you look up and what you keep while reading.

Current build: **0.7.11** (versionCode 22). Android 8.0 and newer (minSdk 26, targetSdk 34),
arm64 phones. Package `com.paperink`.

## What it does

### The shelf

- **Home**: a greeting that follows the time of day, what you are reading now, recently added,
  favorites, recently finished, and your collections.
- **Library**: your books as a grid, a list, or a shelf of covers; search by title or author;
  sort by recently updated, title, author, rating or year; filter by reading status.
- **Book details**: five-star rating, reading status (want to read, reading, finished, on
  hold, dropped), a written review, favorite, tags, the collections it belongs to, and the
  facts the file gave up: publisher, year, pages, language, ISBN, format, the date it was
  added, and when you started or finished it.
- **Collections**: create, rename, add books, remove books.
- **Adding a book**: a form for a paper book you own, or import EPUB, PDF and TXT files
  through the system file picker. Import shows a progress row above the shelf, naming the file
  being read and the count ("Reading alice.epub · 2 of 5").

### Reading

- **EPUB**: the book's text, reflowed to the screen, with adjustable type size, line height
  and margins, and its contents list.
- **PDF**: the page itself, fitted between the bars and letterboxed, with a page-number
  control ("page 12 of 126" — tap the number to type one), a slider, two chevrons, a
  bookmark, brightness and orientation.
- **Scanned PDFs**: pages with no text layer are read by on-device OCR (Tesseract). It runs as
  a background job that survives leaving the reader, and a page whose text came out cleanly
  can be switched between the scan and the text without moving the page number.
- **Selecting and translating**: pick a word or a passage on a text page, and translate just
  that, or the whole page. Translation is ML Kit's on-device model; the text you select is
  never sent to a server.
- **Contents sheet**: chapters for an EPUB, pages and the whole-book OCR job for a PDF.
- **Settings**: the reading folder and the reading controls, in both languages.

### The knowledge layer

- **Lookup**: a selected word gets its meanings from Wiktionary in the sheet that also
  translates it. This is the only thing that leaves the phone on your behalf: one word, and
  nothing else — no book, no page, no sentence, no identifier. The rule is enforced in
  `LookupRules.singleWord`, which refuses anything with a space in it before a request is even
  built, and a test asserts the fetch never fires for a passage.
- **Vocabulary**: every lookup is kept, with the word, the book it came from, the page, how
  many times you looked it up, and its meanings. It grows on its own from what you look up, and
  a word can be looked up from the vocabulary screen itself when no book is open.
- **Quotes**: keep a passage from the reader; the archive lists every kept quote with the book
  and page, and each one can be copied, annotated or removed.
- **Kept quotes paint on the page.** Reopening a book finds each kept quote by its own words
  at the place it was kept, and tints it. If the text no longer matches, nothing is painted.
- **Notes**: free-standing notes, written from the reader's pencil or from settings, listed
  with their date. A note written on a kept passage is the same note in both places: the
  archive and the notes list show one row, and removing the passage leaves the note standing.

Everything is in Arabic and English, right-to-left and left-to-right, with the language chosen
in settings or followed from the phone.

## What it reads out of a file

- **EPUB**: title, author, description, publisher, date, language and identifier from the
  package document, plus the cover image.
- **PDF**: title, author, subject, keywords and creation date, taken only from the document's
  Info dictionary or an XMP packet, including when those strings are encrypted (see
  `core/data/src/main/java/com/paperink/core/data/metadata/PdfSecurity.kt`). The cover is a
  render of page one, because a PDF's cover in the wild is its first page.
- If a field is not in the file, it stays empty. Elvira does not fill a gap with a guess: a
  plausible wrong title is worse than an empty one.
- A book imported before a reader existed gets a **Refresh details** action on its page.

## Permissions and privacy

The app declares `INTERNET` and `ACCESS_NETWORK_STATE` for two reasons: ML Kit downloads a
translation model the first time you ask for a language, and a dictionary lookup has to reach
Wiktionary. Both stop there. The model works offline after its first download; the lookup
carries one word and nothing else. There is no analytics, no account, no sync, and no upload of
your books or your reading.

`android:allowBackup` is `false`, so the library database does not go into the phone's cloud
backup either.

## Limits, stated plainly

- **Duplicates are matched by title only.** Importing the same file twice under two names
  gives two books; two different books with the same title collapse into one.
- **Files over 60 MB are added by name only.** Elvira does not copy them into the cache to
  read their metadata, and marks them so nothing retries them by accident.
- **PDF text comes from OCR, not from a text layer.** A born-digital PDF is read as a scan,
  because the reader shows the page. Extracting the embedded text is not there yet.
- **The dictionary answers in one language at a time**, and a word Wiktionary has no page for
  comes back empty rather than guessed.
- **Vocabulary, quotes and notes have no search yet.** The lists scroll; they do not filter.
- **The Arabic interface strings are my own translation**, not reviewed by a native speaker.
- **Every frame in `app/src/test/snapshots` is a render** of the Compose UI made on a build
  machine, not a capture from a phone.
- **There is no online catalogue yet.** `core/data/src/main/java/com/paperink/core/data/online`
  holds a data-layer sketch for free book sources, and the only part of it the app calls is the
  dictionary; what each source allows is recorded in `docs/online-sources.md`.

## Building

JDK 17, an Android SDK with platform 34 and build-tools, Gradle 8.7. There is no wrapper in
the repository, so point `JAVA_HOME` and `ANDROID_HOME` (or `local.properties`) at the local
install and use that `gradle`:

```
gradle :app:assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

The release build is signed with a key that is **not** in this repository, and the build stops
with an error rather than produce an unsigned or debug-signed release APK. Point it at the key
through `PAPERINK_KEYSTORE`, `PAPERINK_KEY_ALIAS`, `PAPERINK_STORE_PASSWORD` and
`PAPERINK_KEY_PASSWORD`, or a gitignored `signing.properties` at the repository root.
`docs/signing.md` has the details. Debug builds need no key: `gradle :app:assembleDebug`.

## Tests

```
gradle test
```

Unit tests cover the metadata readers (including encrypted PDFs and real public-domain book
files), the OCR layout and quality gate, the reflow rules, the selection rules, the lookup
rules, the repositories, the database migrations (run against a real 0.7.8 database file) and
the view models. `app/src/test/.../screenshots` renders the screens through Paparazzi and
compares them with the images in `app/src/test/snapshots`.

## Layout

```
app/                    the Activity, navigation, the reader, settings, the knowledge screens
core/model              the entities and the rules that do not need Android
core/data               Room database, import, metadata readers, OCR, translation, reflow,
                        dictionary lookup, vocabulary, quotes, notes
core/designsystem       colours, type, the shared components, the fonts
feature/home            the home screen
feature/library         the shelf, the editor, import progress
feature/details         a book's page
feature/collections     collections
docs/                   signing, the reader decision, online sources
tools/                  one-off scripts used while building earlier versions
```

## Fonts and licence

The four bundled families (Inter, Newsreader, Noto Naskh Arabic, Noto Sans Arabic) are under
the SIL Open Font License 1.1; the licence text and the copyright lines are in
`core/designsystem/OFL.txt` and `core/designsystem/FONTS.md`.

Version history is in `RELEASE_NOTES.md`.

## Licence

There is no licence file in this repository yet, so the default applies: the code is
copyright its author and all rights are reserved. Reading it, building it for yourself and
learning from it are fine; redistributing it or shipping it as your own is not. If you want a
permissive licence on it, say so and one will be added.
