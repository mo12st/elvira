# Free book sources: the decision

The request: connect Elvira to the free book sources on the internet, so a book can be
found and downloaded without leaving the app. This note records what each candidate
actually allows, what I would ship, and what it costs. No code yet.

Rules I applied: public APIs only, no scraping, no piracy mirrors (no Z-Library, LibGen or
the like), no API keys, no accounts. Where a source forbids automated access, it is out even
if the books are free.

## What each candidate allows today

### Project Gutenberg

- **Books:** US public domain, which for Arabic means almost nothing. Gutenberg's Arabic
  catalogue is small; the exact count has to be measured against the live catalogue at build
  time, not guessed here.
- **Website:** "intended for human users only. Any perceived use of automated tools to access
  this website will result in a temporary or permanent block of your IP address."
- **OPDS feed:** explicitly open to app developers, with rules: a proper User-Agent carrying a
  contact address, one page of results per search, next page only when the reader scrolls.
  Volume-based IP blocks are automatic and expire after a few days.
- **Gutendex** (`gutendex.com`) is a third-party JSON API over the same catalogue, no key. Its
  own docs say: "For long-term use, please run your own server." So it is a courtesy instance,
  not something to build a shipped feature on top of without a fallback.
- **Verdict: include, English only in practice.** Search through the OPDS feed (sanctioned) or
  Gutendex, downloads from a Gutenberg mirror host, never from `gutenberg.org` itself.

### Internet Archive

- **Books:** a mix. Public-domain scans download freely; in-copyright items are lending-only
  and need an account, which the rules exclude.
- **API:** `advancedsearch.php` returns JSON, no key; `metadata/<id>` describes one item; files
  come from `archive.org/download/<id>/<file>`. No account needed for public items.
- **Arabic:** the strongest free Arabic holdings of anything here, mostly scanned PDFs.
- **Verdict: include.** Search and download only items whose metadata marks them freely
  downloadable; anything restricted is hidden rather than shown and then failing.

### Open Library

- **Books:** a catalogue, not a download service. Most "read" links lead to Internet Archive
  lending.
- **API:** open JSON, with published usage guidelines: identify with a User-Agent and an email,
  cache, do not scrape HTML, do not use it as a bulk backend.
- **Verdict: include as metadata and covers, not as a download source.** It is also the best
  place to fill a cover for a book that came from elsewhere.

### Standard Ebooks

- **Books:** public domain, and they release their own work into the public domain, so the
  files are free of restrictions.
- **Catalogue access:** only the New Releases RSS/Atom feed is open to everyone. The OPDS feed
  that supports browse and search is a Patrons Circle benefit.
- **Verdict: exclude from search.** Free files, but no open catalogue API, and paying for feed
  access is a membership the app cannot carry. It stays a website.

### Wikisource (English and Arabic)

- **Books:** transcribed public-domain texts, licensed CC BY-SA on the wiki.
- **API:** the MediaWiki API, open, with the usual User-Agent policy.
- **What it gives:** wiki pages, not EPUB or PDF. Turning a Wikisource text into a readable
  book means building the EPUB ourselves, and CC BY-SA means attribution has to travel with
  the file.
- **Verdict: not in the first cut.** It is the best free Arabic classical-text source with a
  real API, but the work is a text-to-EPUB pipeline, which is its own piece of work.

### Hindawi Foundation / Safahat (Arabic)

- **Books:** free and legal. Their FAQ says downloading is permitted, their translations of
  public-domain works are CC BY 4.0, and they keep the rights to their cover designs. Selling
  or republishing their licensed books is forbidden.
- **API:** none. Their terms forbid downloading content "except as allowed by the Services"
  and forbid redistributing it; the existing third-party downloaders scrape the site.
- **Verdict: exclude from automated search.** The books are legal and free, but there is no
  API and scraping is both against their terms and against our rule. The honest version is a
  link that opens Safahat in the browser, and the person downloads what they want by hand.

## What I would ship

1. **Project Gutenberg** (English), **Internet Archive** (all languages, public items only),
   **Open Library** (metadata and covers).
2. One search screen that queries all included sources in parallel and shows results grouped
   by source, each row carrying its source and its licence line.
3. A download that lands in the Library with the book's details and cover already filled, and
   with the source, the source's URL and the licence recorded on the book, shown on Book
   Details.
4. Sources that cannot be included stay out of the app. No hidden scraping, no "coming soon"
   rows.

## Metadata: which record wins

He asked that online books arrive fully recognised. The rule, and why:

- **The source's record wins** for title, author, year, language and description. It is a
  catalogue entry made by people who catalogued the book; the file's own metadata is often
  the scanner's or the converter's leftovers.
- **The downloaded file fills anything the source left empty**, and supplies the cover when the
  source has none.
- **The file's own cover wins** when both have one, because that is the cover of the copy he
  actually holds.
- **Nothing is invented.** A missing field stays empty. Where the two disagree, the source's
  value is what he sees, and the book keeps the file's value in its record so the difference
  can be inspected rather than lost.

This is a choice I made, not something he specified. It is one function and easy to reverse.

## The consequences, stated plainly

- **This is the first network access in the app.** It needs `android.permission.INTERNET`.
  The README's "declares no network permission at all, so it has no way to send anything
  anywhere" stops being true and has to be rewritten in the same change, not after.
- **What leaves the phone:** the search words he types, sent to each included source, plus a
  User-Agent identifying the app and a contact address. Nothing about his library, his reading
  history, his device or his files is sent. Downloads go one way, from the source to the phone.
- **`allowBackup` is still true**, so Android's system backup may still copy the library
  database into his Google backup. Turning it off is a separate decision, and it is the only
  remaining path by which his shelf could leave the phone.
- **Blocking risk:** both Gutenberg and Open Library block by IP for volume. The app has to
  send one page per search, cache, and never prefetch. A shared IP that gets blocked takes the
  app down for days, which is a real cost of shipping this.

## Offline is a requirement, not an edge case

His instruction: with no network, Home and Library show only the local books and nothing
breaks.

- No error dialogs, no retry spinners that never resolve, no empty online shelves pretending
  to be empty results.
- The online search is a screen he opens; opened offline it shows one quiet line saying it
  needs a connection, and the local library is untouched behind it.
- Anything already downloaded is a local book from that moment on, and opens with the network
  off.
- The Library never waits on the network to draw. Its list comes from the database, as it does
  today.

## What this cannot do

- It cannot reach Hindawi's catalogue automatically, and it will not try.
- It cannot download lending-only Internet Archive books.
- It cannot search Standard Ebooks.
- It cannot promise a specific book exists anywhere: these are public-domain and openly
  licensed catalogues, not shops.
- It cannot verify that a given scan is a good copy. A 300-page scan of a book that also
  exists as clean text will look worse on the phone, and the app will not know.
