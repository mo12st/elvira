import re

edits = {
    'feature/home/src/main/java/com/paperink/feature/home/HomeScreen.kt': [
        ("BookCover(title = book.title, author = book.author, width = 92.dp)",
         "BookCover(title = book.title, author = book.author, width = 92.dp, cover = rememberCover(book.coverPath))"),
        ("BookCover(title = book.title, author = book.author, width = 104.dp)",
         "BookCover(title = book.title, author = book.author, width = 104.dp, cover = rememberCover(book.coverPath))"),
    ],
    'feature/details/src/main/java/com/paperink/feature/details/BookDetailsScreen.kt': [
        ("BookCover(title = book.title, author = book.author, width = 116.dp)",
         "BookCover(title = book.title, author = book.author, width = 116.dp, cover = rememberCover(book.coverPath))"),
    ],
    'feature/collections/src/main/java/com/paperink/feature/collections/CollectionDetailScreen.kt': [
        ("BookCover(title = book.title, author = book.author, width = coverWidth)",
         "BookCover(title = book.title, author = book.author, width = coverWidth, cover = rememberCover(book.coverPath))"),
    ],
    'feature/library/src/main/java/com/paperink/feature/library/LibraryScreen.kt': [
        ("""                        BookCover(
                            title = book.title,
                            author = book.author,
                            width = coverWidth,
                        )""",
         """                        BookCover(
                            title = book.title,
                            author = book.author,
                            width = coverWidth,
                            cover = rememberCover(book.coverPath),
                        )"""),
        ("BookCover(title = book.title, author = book.author, width = 44.dp)",
         "BookCover(title = book.title, author = book.author, width = 44.dp, cover = rememberCover(book.coverPath))"),
        ("""                                BookCover(
                                    title = book.title,
                                    author = book.author,
                                    width = coverWidth,
                                    modifier = if (selected) Modifier.border(2.dp, palette.accent, RoundedCornerShape(3.dp)) else Modifier,
                                )""",
         """                                BookCover(
                                    title = book.title,
                                    author = book.author,
                                    width = coverWidth,
                                    modifier = if (selected) Modifier.border(2.dp, palette.accent, RoundedCornerShape(3.dp)) else Modifier,
                                    cover = rememberCover(book.coverPath),
                                )"""),
    ],
}

for path, pairs in edits.items():
    s = open(path, encoding='utf-8').read()
    for old, new in pairs:
        if old not in s:
            print('MISS', path, old.splitlines()[0][:60])
            continue
        s = s.replace(old, new)
    if 'component.rememberCover' not in s:
        s = s.replace('import com.paperink.core.designsystem.component.BookCover',
                      'import com.paperink.core.designsystem.component.BookCover\nimport com.paperink.core.designsystem.component.rememberCover')
    open(path, 'w', encoding='utf-8').write(s)
    print('patched', path)
