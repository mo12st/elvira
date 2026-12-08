# Release notes

## v0.7.11, 8 December 2026

The knowledge layer finished: a word can be looked up with no book open, and a note written on a
passage is one note rather than two lists mentioning the same page.

- **Look up a word without a book.** The vocabulary screen has the field now. One word goes to the
  dictionary and comes back with its meanings and their parts of speech; a passage is refused
  before a request is built, and the screen says so. A word looked up there joins the vocabulary
  with no book and no page, and the row says that rather than leaving a blank.
- **One note for a passage.** The note written on a kept quote lives in the notes table and the
  quote points at it, so the archive and the notes list show the same words and either place edits
  the same row. Removing a quote keeps the note as a free note; those are his words about a
  passage that is gone, and losing them would be losing the one thing he cannot retype from the
  book.
- **A note says where it stands.** A note on a passage is marked as such, and a note with no book
  says so plainly instead of showing an empty line.
- **Direction follows the words.** An English note or an English passage inside the Arabic lists
  now reads left to right and ends its full stop where its language puts it, while the row itself
  stays right to left.
- Database v11, one nullable column. The migration is tested against a database file written by
  0.7.10 itself, including a note already written on a passage.

The shelf, from his own screenshot of 0.7.10:

- **Only files the reader can open become books.** Import refuses anything that is not an EPUB, a
  PDF or a TXT, whichever way it arrives. Both scans already filtered by extension; the hole was
  the import itself, which accepted any file, so a saved web page could land on the shelf with its
  filename for a title.
- **A library built by an earlier version is cleared once** of rows whose file Elvira cannot open.
  Only those: a book added by hand has no file and is left alone, and so is every EPUB, PDF and TXT.
  The file itself stays on the phone.
- **The filter row stops slicing a chip at the edge.** Its fade was drawn the wrong way round in
  Arabic, so it faded inwards and left the cut pill showing at the very edge. It follows the reading
  direction now.
- **The count is the count.** With a filter or a search on, the header says how many books are on
  screen instead of the size of the whole library.

## v0.7.10, 8 December 2026

- **Kept quotes paint on the page.** Reopening a book finds each kept quote by its own words at
  the place it was kept and tints it; when the text no longer matches, nothing is painted and
  nothing is guessed.
- **Free-standing notes.** A note written from the reader's pencil or from settings is listed
  with its date and can be opened and edited. The database gains a third table; a library from
  0.7.8 still opens, and the migration is tested against a real 0.7.8 file.
- **The README describes 0.7.9** instead of 0.7.8, for a private repository rather than for a
  stranger who found it.

## v0.7.9, 8 December 2026

The knowledge layer: the dictionary, the words he keeps and the passages he keeps.

- **The lookup sheet defines as well as translates.** A selected word can be sent to a dictionary
  for its meanings, with the part of speech for each sense. Only one word is ever accepted: the
  code refuses anything with a space in it before a request is built, and the line under the
  button says so. Translation still runs on the phone and sends nothing.
- **The vocabulary grows out of his reading.** Every lookup he makes is kept with the word, what
  it gave back, the book and the place he met it in, and how many times he has come back to it.
  Tapping a word opens the book at that place; a word can be removed.
- **Quotes.** Any selection can be kept word for word with its book and place, copied to the
  clipboard, given a note of his own, opened at its page, or removed.
- **Settings has a Knowledge section** with the two counts, and both screens in the app's own
  language, right to left included.
- The database gains two tables and nothing else changes: a library from 0.7.8 opens with its
  books, its places and its OCR pages as they were. The migration is tested against a database
  file written by 0.7.8, not against a description of one.

## v0.7.8, 7 December 2026

The rest of the app in the language the settings screen set.

- A contents sheet for both formats: chapters for an EPUB, pages and the whole-book OCR job
  for a PDF, reachable from the reader's own bar.
- The reader's chrome rebuilt to match: the bars, the page band and the tools in one system,
  the same in both languages.
- The library's controls sit on their labels instead of drifting from them.

## v0.7.7, 7 December 2026

Settings, in the shape he approved.

- Section labels in the accent colour, rows grouped into tonal blocks, a leading glyph on each
  row, the current value as a quieter subtitle, and a chevron only where the row opens
  something.
- The reading folder keeps its two actions on the row itself: find it now, or change it, one
  tap each.
- Nothing else in this build changed.

## v0.7.6, 7 December 2026

Reading the book in the background, and translating the word he picks.

- The whole-book OCR is a job that keeps going after the reader is closed, with its progress
  in the contents sheet, and it survives the app being rebuilt.
- Pick a word or drag across a passage: only the selection is translated, in a sheet, with the
  source and the translation side by side. The page itself can be translated whole.

## v0.7.5, 7 December 2026

A page whose text read cleanly can now be read as text, and the app carries his wordmark.

- On a page the quality gate passes, a control in the reader switches between the page's text and
  the scan of it. The page number does not move when the view does: the place is the page, in
  either view. A page that failed the gate opens as the scan, and the control is not there.
- The OCR now keeps what it was throwing away: the box of every line and the confidence of every
  word. The gate runs on the words' own numbers, and paragraphs break on real line widths instead
  of counting characters.
- About carries his wordmark, traced from his drawing, and nowhere else in the app.

## v0.7.4, 7 December 2026

The language no longer flips back and forth. This is the fix for what the phone was doing.

- The app was reading its saved settings before the store had answered, and reading the empty
  answer as "follow the phone". Every rebuild therefore applied the phone's language, which
  cleared the saved choice, which the next rebuild applied again: English, Arabic, English,
  Arabic, for ever. Nothing is applied until the store has actually answered.
- One place applies a language, and it applies the saved choice.

## v0.7.3, 7 December 2026

The language fix, with the rule that stops it coming back.

- One rule for changing language, and it is tested: store the choice, then tell the framework,
  and never tell it a language already showing. A store that fails never reaches the framework.

## v0.7.2, 7 December 2026

Changing the app language no longer rebuilds the app in a loop.

- The choice is saved first, by work that outlives the screen, and the language is applied once
  that write has landed. Before, the save was cancelled by the rebuild that the language change
  itself triggers, so the app rebuilt again and again.

## v0.7.1, 7 December 2026

The page counter is now the way to move through a book, and the OCR line is gone from the page.

- "Page 1 of 126": the number is the control. Tap it, the keyboard opens with the number selected,
  type a page and go. Same in both languages.
- The OCR progress line and "Read the whole book" left the bottom bar. While a book is being read
  by OCR, a 2dp line under the top bar shows how far it has got, and disappears when it stops.
- "Read the whole book" now lives in the contents sheet, with its own progress.
- A PDF has a contents sheet now, which is where that row lives.

## v0.7.0, 7 December 2026

The reader's page sits between its bars instead of underneath them.

- Reading surface rebuilt: a top bar, the page fitted into the space between the bars and
  letterboxed, a bottom bar. Nothing is drawn over the page any more.
- The tools are glyphs, not sentences: bookmark, back-to-the-mark, translate, contents,
  brightness, orientation. A long press names the one under the finger. No label can wrap into a
  column of single letters, and nothing is rotated.
- Page turning is two chevrons in the bottom bar, with the page, the slider and how much of the
  book has been read, in their own band below the page.
- A tap on the page hides both bars so the page can use the whole screen; a tap brings them back.
- OCR of the whole book is one line in the bottom bar, never across the text.

## v0.6.0, 7 December 2026

The build that reads scanned Arabic books. Nothing here has been run on an Android phone yet:
every screen was drawn outside Android, so the layout and the colours are checked and the
device behaviour is not. Read the last section before you install it.

| | |
|---|---|
| File | `Elvira-0.6.0.apk` |
| Size | 21,488,861 bytes |
| SHA-256 | `16ccf14d0628c2b9f5d593aa7ed34ab6f028a9be56b23bd17a5f6b71e508d28e` |
| Package | `com.paperink` |
| Version | 0.6.0 (versionCode 10) |
| Android | 8.0 and newer (minSdk 26, targetSdk 34), arm64 phones |
| Signer | certificate SHA-256 `a40b960c7e16b53cf88563b78946f77e16c4959c59d34ce20c5dbad0d2b78eec` |

### New in 0.6.0

- **The app reads scanned books while you read them.** A PDF that is a picture of a page, with
  no text inside it, is read by an Arabic OCR engine on the phone: the first three pages when the
  book opens so its name and author can appear, then the pages just ahead of you, three deep.
  Every page's text is kept, so a page is only ever read once.
- **Reading the whole book is your call.** A control under the page number reads every page and
  shows how far it has got. It never starts on its own. Reading stops when the app is not in front
  of you, and two pages are read at once only on a phone with four or more cores.
- **The table of contents is the book's own.** An EPUB's contents is read from the file and each
  entry jumps to its place.
- **Translation runs on the phone.** Hold a paragraph down, or translate the page you are on, and
  the text is translated on the device. The only network use in the whole app is fetching a
  language model once, about 30 MB, offered in words and only over Wi-Fi.
- **The reader has its own controls:** the mark and going back to it, brightness, the screen's
  orientation, keep-awake, a draggable page bar, three type sizes, and a position marker at the
  reading edge.
- **Settings opens with the same header as every other screen**, and the appearance has a fourth
  choice: sepia.
- **PDF metadata is read correctly from encrypted files.** A book whose title is stored in cipher
  now shows its real name instead of rubble, and its Arabic file name wins over a Latin
  transliteration.

### Not proven

- The app has never run on an Android phone. No screenshot here is from a device.
- OCR speed per page, and how well the extracted title and author match on a real title page,
  are unmeasured until it runs on a phone.
- The database now carries per-page OCR text and a bookmark column; the migrations are written
  and unit-tested, but no upgrade from an installed 0.5.x has been run.
- The translation model download has not been exercised: it needs a phone, a Google account-free
  connection and Wi-Fi.


## v0.2.1, 6 December 2026

The first build published as a release. Early, and unproven on a device: read the last
section before you install it.

| | |
|---|---|
| File | `Elvira-0.2.1.apk` |
| Size | 8,192,185 bytes |
| SHA-256 | `a8f23c171e3dfafd4883013ed7b467629d0c8f323e731a84bb97135d7d09be5d` |
| Package | `com.paperink` |
| Version | 0.2.1 (versionCode 3) |
| Android | 8.0 and newer (minSdk 26, targetSdk 34) |
| Signer | certificate SHA-256 `a40b960c7e16b53cf88563b78946f77e16c4959c59d34ce20c5dbad0d2b78eec` |

### New in 0.2.1

- **The app is called Elvira.** The launcher label, the title on the shelf and the small
  eyebrow above Home and Library all read Elvira now. The package id, the namespace and the
  signing key did not change, so this installs over an earlier build and keeps the library.
- **Import no longer stalls on a huge file.** A book over 60 MB is added by its file name
  without being copied into the cache to be inspected, and it is marked so nothing retries it
  by accident. Before this, one large PDF could hold the import and eat the cache.
- **Import shows what it is doing.** A progress row above the shelf names the file being read
  and the count, for example "Reading alice.epub · 2 of 5".

### Already in 0.2.0

- **Books now tell you about themselves.** Importing an EPUB or a PDF reads its title,
  author, description, publisher, year, language and identifier out of the file, plus its
  cover: the cover image inside an EPUB, a render of page one for a PDF. A field the file does
  not carry stays empty. Elvira does not guess.
- **Refresh details** on a book's page re-reads its file and fills in what is still missing,
  and the Library shows how many books still need their details read.
- Typographic covers for books with no cover image, so a shelf of them still looks like a
  shelf.

### From the first build, 0.1.0

Home, Library (grid, list, shelf, search, sort, filter by reading status), Book Details with
rating, status, review, favorite, tags and collections, Collections, the add-a-book form, and
English and Arabic with full right-to-left layout in light and dark.

### What is unproven

- **This build has never been opened on a phone.** It compiles, it is signed, and its metadata
  readers are tested against real book files. No screen of it has run on Android hardware.
  Please report the first thing that looks wrong, including anything that is merely slow.
- **There is no reader.** You can add a book and manage it, not read it.
- **Duplicates are matched by title only.** The same file under two names becomes two books.
- **Files over 60 MB are added by name only**, and TXT files get their name and nothing else.
- **The Arabic text is my own translation**, not reviewed by a native speaker.
- **No search inside a book, and no text out of a PDF.**
- Android's automatic backup is still enabled, so the system backup may include the app's
  database in your Google backup. The app itself has no network permission.

### Installing

The APK is signed with the release key recorded above. A phone that already has an earlier
build signed with the same key updates in place and keeps its books. Android will ask you to
allow installing from this source the first time.
