# Play listing: what to paste, and where each claim comes from

Everything here describes features that exist in the app. Nothing in it is a promise about a future
version, a statistic, or a comparison with another app.

## App name (30 characters max)

`إلفيرا` - 6 characters. The name on screen is Elvira; the package stays `com.paperink`.

## Short description (80 characters max)

Arabic (72 characters):
`مكتبتك على تليفونك: اقرأ EPUB وPDF، دوّن ملاحظاتك، وترجم من داخل الكتاب.`

English (73 characters):
`Your library on your phone: EPUB and PDF, your notes, translation inside.`

## Full description

Arabic:

```
إلفيرا قارئ كتب على تليفونك، ومكتبتك معاك.

• يفتح EPUB وPDF والكتب النصية، وبيحفظ مكانك في كل كتاب حتى لو قفلت التطبيق.
• تقليب صفحات سلس، وفهرس للكتاب، وعلامة بتوصلها في أي وقت.
• ملاحظات واقتباسات ومفردات بتجمعها من الكتاب نفسه، وكلها بتفضل على تليفونك.
• رفوف بتنظّم مكتبتك: بقرأه، مش بقرأه، عجبني.
• ترجمة من داخل صفحة الكتاب، من غير ما تسيب القراءة.
• إعدادات قراءة: حجم الخط، الشكل، السطوع، واتجاه الشاشة.
• بحث في مكتبة جوتنبرج وأرشيف الإنترنت، وتنزيل الكتاب اللي تختاره.

مفيش حساب، ومفيش سيرفر، ومفيش إعلانات. كتبك وملاحظاتك على تليفونك، ومش بتترفع لأي مكان.
```

English:

```
Elvira is a reading app for the books on your phone, and your library with it.

• Opens EPUB, PDF and plain-text books, and keeps your place in each one.
• Page turning, a book's contents, and a bookmark you can jump back to.
• Notes, quotes and vocabulary collected from the book itself, all kept on your phone.
• Shelves that organise the library: reading, not reading, liked.
• Translation from inside the page, without leaving the book.
• Reading settings: text size, theme, brightness, and screen orientation.
• Search Project Gutenberg and the Internet Archive, and download the book you pick.

No account, no server, no ads. Your books and your notes stay on your phone.
```

## Category and contact

- Category: Books & Reference.
- Contact email: the address he wants public (he has not chosen one yet - this is a blocker, not a
  placeholder to invent).
- Privacy policy URL: he decides where it lives. `docs/store/privacy.html` is ready to host as-is.

## Data safety answers, from `docs/privacy.md`

| Play question | Answer | Why |
|---|---|---|
| Does the app collect or share any required user data? | No | No account, no analytics, no crash reporting, no server of our own. |
| Data types collected | None | Nothing is sent to us, because there is nowhere for it to go. |
| Data shared with third parties | None by us | Two features talk to a service directly, only while used: Open Library (an ISBN or a title and author) and Project Gutenberg / Internet Archive (a search and the chosen file). Both are described in the policy. |
| Is data encrypted in transit? | Yes | Both are plain HTTPS calls from the app. |
| Can users request deletion? | Not applicable | Nothing is held off the device; uninstalling deletes everything. |
| Ads or analytics SDKs | None | There are none in the dependency list. |

The translation model is downloaded by Google ML Kit and the translation runs on the phone; the text
being translated is not sent anywhere. That is why the app works offline once the model is there.

## What Play will still ask for, and who owns it

1. Play Console account, $25, one time - his.
2. Privacy policy URL - his decision where it lives; the page is written.
3. The package name `com.paperink` is permanent once the first build is uploaded - his confirmation.
4. Twelve testers opted in for fourteen days, then production access - his to find.
