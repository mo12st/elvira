# Reader engine: the decision

Phase 2 of the blueprint is the reader: EPUB, PDF, TXT, reading progress, bookmarks,
highlights. This note records what each format will be read with, what that costs on
Android 10, and what only a device can prove. No code, no dependency added.

## What Phase 1 already fixes

Imported books are stored as a SAF `content://` URI plus a persisted read permission
(`LibraryImporter`). The file is not copied into app storage. So a reader either
streams from the provider's URI, or Phase 2 changes import to copy the file in.

## Android 10 constraints that decide this

- Scoped storage: user files have no filesystem paths. Access is through
  `ACTION_OPEN_DOCUMENT` plus `takePersistableUriPermission`, and a provider may hand
  back a pipe instead of a seekable file descriptor.
- Zip containers (EPUB) and PDF both need random access. A pipe cannot be seeked, so a
  reader that only streams will fail on whichever provider hands back a stream.
- `android.graphics.pdf.PdfRenderer` needs a seekable descriptor, renders one page at a
  time into a `Bitmap`, and has no text extraction at all.
- Memory: one full-page bitmap at 411dp is cheap; a whole PDF cached as bitmaps, or a
  whole document parsed into memory, is not. The target phone is a realme RMX2020 with
  modest RAM, so the engine must never hold a document in memory.

## Decided: copy on first open

The file is copied into app storage the first time a book is opened, and read locally
from then on. Phase 1's import records stay valid: the URI and persisted permission are
kept, and the copy happens on open, not at import.

Why: a reader that streams will fail on his phone the first time his file manager hands
back a pipe instead of a seekable descriptor, and that failure would look like the app is
broken. Copying gives random access for both EPUB and PDF, survives a provider going
away, and costs disk that he can clear per book later.

Tradeoff: a second copy of each book on the device, and the first open of a large book
takes as long as the copy.

## Decided: highlights in Phase 2 cover PDF as well as EPUB

A highlight on a PDF is an area on a rendered page, so it does not need text extraction.
The PDF engine therefore stays the platform `PdfRenderer`, with highlights stored as
rectangles normalised to the page and drawn as a Compose overlay above the rendered page
bitmap. Nothing extra to license, nothing extra in the APK.

**PdfBox-Android is ruled out** for Phase 2: it parses the document into memory and is
slow on large files, and its one advantage here, text extraction, is not needed for area
highlights. It would only come back if PDF search or selectable PDF text is wanted later.

What this costs, stated plainly: PDF highlights are geometric, not anchored to text, so a
PDF highlight carries no text. Search inside a PDF and copy-from-PDF are not in Phase 2.
If the Phase 3 journal needs the highlighted text itself, text extraction gets added then,
per page, with a library chosen for that job.

## EPUB: Readium Kotlin toolkit, pinned at 3.0.0

BSD-3-Clause. EPUB 2 and 3, rendered in a WebView with ReadiumCSS, which handles
right-to-left through the `dir` attribute, so Arabic pages work, and injects fonts through
CSS so the app's Naskh can apply. Locators give progress and bookmarks in the same model
as highlights.

The pin is deliberate: 3.0.0 states minSdk 21 / compileSdk 34 / Kotlin 1.9.24 / Gradle
8.6.0, which matches this build (compileSdk 34, Kotlin 2.0.21, Gradle 8.7). The current
3.4.0 states compileSdk 37 / Kotlin 2.4.20 / Gradle 9.7.0, so adopting it means upgrading
the whole toolchain first, as its own decision and its own risk.

Costs: a WebView per open book, heavier than Compose text; Readium's settings model has to
be mapped onto Paper & Ink typography; APK growth; locator handling for progress and
bookmarks.

Rejected alternatives: an in-house EPUB reader (`java.util.zip` + `XmlPullParser` +
Compose) has no licence cost and full typographic control, but means owning spine order,
OPF and nav parsing, a CSS subset, images, footnotes, and every malformed book in the
wild. It stays the fallback if the WebView fights the design system on a real phone.
epublib is EPUB 2 only, unmaintained, and no licence file could be retrieved from its
repository, so its terms are unverified.

## PDF: platform PdfRenderer

No dependency, no licence, API 21+. One page at a time into a bitmap, highlights as an
overlay of normalised rectangles, progress as page index. Ruled out or not needed:
PdfBox-Android (memory, above) and PdfiumAndroid with AndroidPdfViewer through Readium's
pdfium adapter (Apache 2.0, Pdfium BSD-3; fast rendering, but it adds native libraries and
buys nothing that `PdfRenderer` does not already do for area highlights).

Tradeoff: no PDF text extraction, so no PDF search and no text selection. Rendering
quality and speed are the platform's, not ours.

## TXT

No library. Read the stream, detect the charset (UTF-8 by default, Windows-1256 for older
Arabic files), paginate in Compose. Progress and bookmarks are character offsets.

## What each choice implies on Android 10

| Format | Engine | Licence | File access | Memory |
|---|---|---|---|---|
| EPUB | Readium 3.0.0 | BSD-3-Clause | local copy after first open; zip container read locally | WebView per open book, tens of MB with images |
| PDF | PdfRenderer | platform | local copy after first open; seekable descriptor | one page bitmap at a time, low |
| TXT | none | none | local copy after first open; stream is enough | one screen of text |

## What only a device can prove

- that imported books still open after a reboot, through the persisted permission,
- that the first-open copy of a large file does not block the UI,
- that a 50 MB PDF does not exhaust the heap on a 2 GB phone,
- that Arabic EPUB pages lay out right to left in the WebView engine,
- that the WebView engine does not fight the app's own theming,
- that PDF highlight rectangles stay aligned after zoom and rotation.

None of this has run on Android yet. Phase 1 was verified by rendering frames and building
APKs, not by opening the app on a phone.
