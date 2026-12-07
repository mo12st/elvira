# Elvira

A quiet, local-first reading app for Android. Your books stay on your phone: Elvira keeps a
shelf of the EPUB, PDF and TXT files you already own and reads their details out of the files
themselves. The app declares no network permission at all, so it has no way to send anything
anywhere itself.

Early build, version 0.2.1. Read the limits before you install it.

## What does not exist yet

- **There is no reader.** You can add a book, see it on the shelf, rate it, review it, put it
  in collections, and read the details its file carries. You cannot open a book and turn
  pages. That is the next piece of work.
- **It has never run on a phone.** Every screenshot in this repository is a rendering of the
  Compose UI made on a build machine, not a capture from a device. The APKs build and are
  signed, and the metadata readers are tested against real book files, but no screen of this
  app has been opened on Android hardware. Treat 0.2.1 as unproven on a device.
- **Duplicates are matched by title only.** Importing the same file twice under two names
  gives two books; two different books with the same title collapse into one.
- **Files over 60 MB are added by name only.** Elvira does not copy them into the cache to
  read their metadata, and marks them so nothing retries them by accident. TXT files get their
  file name and nothing else.
- **No search inside a book, and no PDF text.** The Library searches titles and authors.
  Text extraction from PDF is deliberately not there yet.
- **The Arabic is my own translation**, not reviewed by a native speaker.
- **Android's automatic backup is still on** (`android:allowBackup="true"`), so the system
  backup service may include the app's database in your Google backup. The app cannot upload
  anything itself, but if you want the library never to leave the phone at all, that flag has
  to be turned off in a later build.

## What works today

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
- **A sample shelf**, if you want to see the app without adding anything: six real
  public-domain books. No ratings, reviews or reading dates are invented for you.

### What Elvira reads out of a file

- **EPUB**: title, author, description, publisher, date, language and identifier from the
  package document, plus the cover image.
- **PDF**: title, author, subject, keywords and creation date, taken only from the document's
  Info dictionary or an XMP packet. The cover is a render of page one, because a PDF's cover
  in the wild is its first page, not an image entry.
- If a field is not in the file, it stays empty. Elvira does not fill a gap with a guess: a
  plausible wrong title is worse than an empty one.
- A book imported before this existed gets a **Refresh details** action on its page, and the
  Library shows how many books still need their details read from the file.

Nothing is moved or rewritten: a file keeps living where it is, Elvira keeps a durable read
permission for it, and a cover, when the file has one, is copied into app storage.

## The Paper & Ink design language

The interface follows a design language called Paper & Ink.

**Colour.** Warm paper as the page: `#F4F0E8` background, `#DED7C9` card, `#FBF8F2` raised
surface, ink `#252923`, muted ink `#8C8A72`, and one terracotta accent `#B46F50`. The dark
theme is the same set laid onto `#171A18`, with the accent lifted to `#B98A70` so it keeps its
contrast. Derived tones are mixes of those colours, never new hues.

**Type.** Newsreader for titles and reading (a serif with a real italic and semibold), Inter
for interface text, and Noto Naskh Arabic with Noto Sans Arabic for Arabic.

**Covers.** A book with no cover image gets a typographic cover: its title and author set in
one of the palette's cover tones. A shelf of them still looks like a shelf.

Hairlines instead of boxes, no decoration for its own sake. It should read like paper, not
like a dashboard.

## Languages and theme

English and Arabic, with full right-to-left layout in Arabic, and light and dark themes that
follow the system setting. The Arabic text is my own translation and has not been checked by
a native speaker.

## How to build

You need JDK 17, an Android SDK with platform 34 and build-tools 34.0.0, and Gradle 8.7.
There is no Gradle wrapper checked in yet, so use a locally installed Gradle 8.7.

```
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
gradle :app:assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

A release build needs the signing key. See [docs/signing.md](docs/signing.md). Without the key
the build stops with a message instead of producing an unsigned or debug-signed APK, on
purpose.

The project is a small multi-module Compose app: `:app`, `:core:model`,
`:core:designsystem`, `:core:data`, `:feature:home`, `:feature:library`, `:feature:details`,
`:feature:collections`. Kotlin 2.0.21, AGP 8.5.2, minSdk 26, targetSdk 34, Room for storage,
Paparazzi for the screenshot tests.

## Tests

```
gradle :core:data:test            # metadata readers against real EPUB and PDF files
gradle :app:testDebugUnitTest     # renders 13 screens into 52 frames and compares them
```

The metadata tests open a real Gutenberg EPUB and synthetic PDFs (Info dictionary, XMP packet)
and assert that what comes back is what the file says. The screenshot tests render every
screen in English and Arabic, light and dark, and fail when a pixel moves.

## Screenshots

Renders of the Compose UI, not device captures.

Home, light, English:

![Home, light, English](docs/screenshots/home-light.png)

Library, with an imported EPUB and its real cover:

![Library, light, English](docs/screenshots/library-light.png)

Book details after reading the file's metadata:

![Book details, light, English](docs/screenshots/book-details-light.png)

The same screen in Arabic, dark, laid out right to left:

![Book details, dark, Arabic](docs/screenshots/book-details-dark-ar.png)

The import progress row while a file is being read:

![Import progress, light, English](docs/screenshots/import-progress-light.png)

## Signing

The release key is not in this repository, on purpose: a published key would let anyone sign
an update that installs over the app. The APK in a release is signed with it, certificate
SHA-256 `a40b960c7e16b53cf88563b78946f77e16c4959c59d34ce20c5dbad0d2b78eec`. If that key is
lost, a later version cannot update an installed copy, and the phone has to uninstall the app
first, which takes the library database with it. Details in
[docs/signing.md](docs/signing.md).

## Where this is going

1. Find the books already on the phone and put them on the shelf without picking files one at
   a time.
2. A reader for EPUB, PDF and TXT, with reading progress, bookmarks and highlights.

[docs/reader-decision.md](docs/reader-decision.md) records what each format will be read with
and what that costs on Android 10.

---

## ملخص بالعربية

إلفيرا تطبيق قراءة أندرويد يحفظ كتبك المحلية (EPUB و PDF و TXT) على هاتفك ويعرضها في مكتبة
منظمة. التطبيق لا يطلب صلاحية إنترنت أصلاً، فلا شيء يخرج من الجهاز.

ما يعمل الآن: الرئيسية والمكتبة وصفحة الكتاب والتقييم والمراجعة والمجموعات وحالات القراءة،
واستيراد ملفات الكتب مع قراءة العنوان والمؤلف والغلاف من داخل الملف نفسه، بواجهة عربية كاملة
من اليمين إلى اليسار ووضعين فاتح وداكن.

ما لا يعمل بعد: لا توجد شاشة قراءة حتى الآن، والتطبيق لم يُشغَّل على هاتف حقيقي قط، وكل
الصور هنا رسم للواجهة على جهاز البناء وليست لقطات من الجهاز. الملفات الأكبر من 60 ميغابايت
تُضاف بالاسم فقط دون قراءة بياناتها، والترجمة العربية من عملي ولم يراجعها متحدث أصلي.
