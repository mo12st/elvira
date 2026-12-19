# Elvira: privacy

Elvira keeps a library on the phone and does not have an account, a server, or a sync. This page
says exactly what leaves the device, and when.

## What never leaves the phone

Books, reading progress, bookmarks, quotes, notes, vocabulary, collections, the profile picture,
the library itself, and which books you own. There is no upload, no backup to a server, and no
analytics or crash reporting service in the app.

## What can leave, and only when you use a feature that needs it

| Feature | What is sent | When | Where it goes |
|---|---|---|---|
| Book details from a catalogue | The book's ISBN, or its title and author | Only when you open one book's page and that book's own file has no author or description | Open Library |
| Translation | Nothing of the book. The model itself is downloaded | The first time you translate into a language pair whose model is not on the phone, over Wi-Fi, after you agree | Google ML Kit model download |
| The archive store | Your search words; then the book file you choose to download | Only while you are using the store | Project Gutenberg / Internet Archive |

Each of these can be turned off or avoided: book details have a switch in Settings, translation
works offline once its model is on the phone, and the store is only used if you open it.

## What the app stores on the phone

Everything above, in the app's private storage. Uninstalling the app deletes it; there is no copy
anywhere else unless you make one yourself.

## Permissions

- **All files access** (Android 11 and later): used only to find the book files on the phone, so the
  library fills itself. Nothing is uploaded.
- **Internet**: used for the three features in the table above.

## Contact

The app is published by its author; the source is at github.com/mo12st/elvira.
