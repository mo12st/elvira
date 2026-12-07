import re

# ---------- 1. BookDetailsViewModel: importer + rescan ----------
p = 'feature/details/src/main/java/com/paperink/feature/details/BookDetailsViewModel.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("import com.paperink.core.data.repo.CollectionRepository",
              "import com.paperink.core.data.repo.CollectionRepository\nimport com.paperink.core.data.repo.LibraryImporter")
s = s.replace("""    private val collections: CollectionRepository,
    private val bookId: Long,""",
              """    private val collections: CollectionRepository,
    private val importer: LibraryImporter,
    private val bookId: Long,""")
s = s.replace("""    fun setRating(tenths: Int?) {""",
              """    /** Re-reads the book's file and fills in anything the record is still missing. */
    fun rescan() {
        viewModelScope.launch { importer.rescan(bookId) }
    }

    fun setRating(tenths: Int?) {""")
open(p, 'w', encoding='utf-8').write(s)
print('viewmodel done')

# ---------- 2. BookDetailsScreen: onRescan + button ----------
p = 'feature/details/src/main/java/com/paperink/feature/details/BookDetailsScreen.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""    onEdit: () -> Unit,""", """    onEdit: () -> Unit,
    onRescan: () -> Unit,""", 1)
old_row = """            if (book != null) {
                Text(
                    text = stringResource(R.string.action_edit),"""
new_row = """            if (book != null) {
                if (!book.fileUri.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.book_details_refresh),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRescan)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.action_edit),"""
assert old_row in s
s = s.replace(old_row, new_row, 1)
open(p, 'w', encoding='utf-8').write(s)
print('details screen done')

# ---------- 3. LibraryState: missing metadata count ----------
p = 'feature/library/src/main/java/com/paperink/feature/library/LibraryState.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""    val totalCount: Int = 0,""", """    val totalCount: Int = 0,
    val missingMetadata: Int = 0,""", 1)
open(p, 'w', encoding='utf-8').write(s)
print('state done')

# ---------- 4. LibraryViewModel: compute + rescanMissing ----------
p = 'feature/library/src/main/java/com/paperink/feature/library/LibraryViewModel.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""            totalCount = allBooks.size,""",
              """            totalCount = allBooks.size,
            missingMetadata = allBooks.count { it.fileUri != null && it.metadataSource.isNullOrBlank() },""", 1)
s = s.replace("""    fun onImport(uris: List<Uri>) {""",
              """    /** Re-reads every imported file whose record still has no details. */
    fun rescanMissing() {
        viewModelScope.launch {
            val count = importer.rescanAll()
            local.update { it.copy(importMessage = if (count > 0) ImportMessage.Imported(count) else null) }
        }
    }

    fun onImport(uris: List<Uri>) {""", 1)
open(p, 'w', encoding='utf-8').write(s)
print('library viewmodel done')

# ---------- 5. LibraryScreen: parameter + row ----------
p = 'feature/library/src/main/java/com/paperink/feature/library/LibraryScreen.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""    onDismissMessage: () -> Unit,
) {""", """    onDismissMessage: () -> Unit,
    onRescanMissing: () -> Unit,
) {""", 1)
s = s.replace("""        FilterRow(current = state.filter, onFilter = onFilter)""",
              """        FilterRow(current = state.filter, onFilter = onFilter)

        if (state.missingMetadata > 0) {
            RefreshRow(count = state.missingMetadata, onRescan = onRescanMissing)
        }""", 1)
s = s.replace("""@Composable
private fun SortRow(""", """@Composable
private fun RefreshRow(count: Int, onRescan: () -> Unit) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onRescan)
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.library_refresh_details, count),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.library_refresh_action),
            style = MaterialTheme.typography.labelLarge,
            color = palette.accent,
        )
    }
}

@Composable
private fun SortRow(""", 1)
open(p, 'w', encoding='utf-8').write(s)
print('library screen done')
