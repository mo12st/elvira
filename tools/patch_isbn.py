import re

# 1. BookMetadata: an ISBN only when the identifier actually is one.
p = 'core/data/src/main/java/com/paperink/core/data/metadata/BookMetadata.kt'
s = open(p, encoding='utf-8').read()
if 'val isbn' not in s:
    s = s.replace("""    val hasAnything: Boolean""",
                  """    /**
     * The identifier, but only when it is shaped like an ISBN. A publisher URL or an
     * internal id is a real identifier and is kept in [identifier], but calling it an ISBN
     * would be a lie, so the ISBN field stays empty for those.
     */
    val isbn: String?
        get() = identifier?.takeIf { candidate ->
            val compact = candidate.replace("-", "").replace(" ", "")
            compact.length == 13 && compact.all { it.isDigit() } ||
                compact.length == 10 && compact.dropLast(1).all { it.isDigit() } &&
                (compact.last().isDigit() || compact.last().equals('X', ignoreCase = true))
        }

    val hasAnything: Boolean""")
open(p, 'w', encoding='utf-8').write(s)
print('metadata done')

# 2. Importer uses it.
p = 'core/data/src/main/java/com/paperink/core/data/repo/LibraryImporter.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("isbn = current.isbn.ifBlank { meta.identifier.orEmpty().trim() },",
              "isbn = current.isbn.ifBlank { meta.isbn.orEmpty().trim() },")
open(p, 'w', encoding='utf-8').write(s)
print('importer done')

# 3. Fixtures mirror the importer's rule.
p = 'app/src/test/java/com/paperink/screenshots/Fixtures.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("isbn = metadata.identifier.orEmpty(),", "isbn = metadata.isbn.orEmpty(),")
open(p, 'w', encoding='utf-8').write(s)
print('fixtures done')
