# What Elvira sends off the phone, and when

Elvira reads books from the phone. Three things can touch the network, and each one says so
on screen before it happens.

## 1. Open Library (book details)

**When:** only when you open one book's information and that book's own file has no author or no
description. Never while browsing, never while reading, never in the background, never for a list
of your books.

**What is sent:** one request, about one book.

- the ISBN, when the file carries one; otherwise
- the title and the author name from the file.

**What comes back:** an author name, a first sentence, a publication year, and a link to the
catalogue page. It fills only what the file left empty, and the book's page labels it as coming
from outside and shows the page it came from.

**What is never sent:** the file itself, its path or name, its size, your library, your reading
progress, your quotes, notes or vocabulary, your name, your device, or anything that identifies you.
No cookies, no account, no tracking identifier.

**Turn it off:** Settings → Phone → Online book details. With it off, no request is made at all and
the book's page says the catalogue was not asked.

## 2. Translation models (Google ML Kit)

**When:** the first time you translate into or out of a language pair whose model is not on the
phone. Only the model is downloaded: about 30 MB per language, once. After that, translation runs on
the phone with no network at all.

**What is required:** your agreement, and Wi-Fi. Both. Agreeing does not let a download happen on
mobile data, and being on Wi-Fi does not let a download happen without your agreement.

**What is never sent:** the text being translated. It is translated on the phone.

## 3. The archive (Project Gutenberg, when you use the store)

Searching the store sends your search words to the archive's catalogue. Downloading a book fetches
that book's file. Elvira identifies itself in the request as `Elvira/0.5` with a link to its source
repository, because the archive's terms ask for that. Nothing about your library is attached.

## What is stored on the phone

Everything else: books, progress, quotes, notes, vocabulary, collections, your profile picture.
Nothing in Elvira uploads that anywhere. There is no account and no sync.
