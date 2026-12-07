import re

# ---------- 1. Metadata: skip files that are too large to inspect ----------
p = 'core/data/src/main/java/com/paperink/core/data/metadata/BookMetadata.kt'
s = open(p, encoding='utf-8').read()
if 'SOURCE_SKIPPED' not in s:
    s = s.replace('        const val SOURCE_NONE = "none"',
                  '        const val SOURCE_NONE = "none"\n\n        /** The file was too large to copy for inspection; nothing was attempted. */\n        const val SOURCE_SKIPPED = "skipped-too-large"')
    open(p, 'w', encoding='utf-8').write(s)
    print('source constant added')

p = 'core/data/src/main/java/com/paperink/core/data/metadata/MetadataExtractor.kt'
s = open(p, encoding='utf-8').read()
if 'MAX_INSPECT_BYTES' not in s:
    s = s.replace("""    suspend fun extract(uri: Uri, displayName: String): ExtractedMetadata = withContext(Dispatchers.IO) {
        val format = displayName.substringAfterLast('.', "").lowercase()
        if (format != "epub" && format != "pdf") {
            return@withContext ExtractedMetadata(
                metadata = BookMetadata(source = BookMetadata.SOURCE_FILENAME),
                coverBytes = null,
                coverMime = null,
            )
        }""",
    """    suspend fun extract(uri: Uri, displayName: String): ExtractedMetadata = withContext(Dispatchers.IO) {
        val format = displayName.substringAfterLast('.', "").lowercase()
        if (format != "epub" && format != "pdf") {
            return@withContext ExtractedMetadata(
                metadata = BookMetadata(source = BookMetadata.SOURCE_FILENAME),
                coverBytes = null,
                coverMime = null,
            )
        }
        // A book file above 60 MB is not worth copying just to read its metadata: the copy
        // would hold the import loop and eat the cache, and the person is waiting. Such a
        // file is added with its filename and marked, so nothing retries it by accident.
        val pickedSize = pickedSize(uri)
        if (pickedSize != null && pickedSize > MAX_INSPECT_BYTES) {
            return@withContext ExtractedMetadata(
                metadata = BookMetadata(source = BookMetadata.SOURCE_SKIPPED),
                coverBytes = null,
                coverMime = null,
            )
        }""")
    s = s.replace("""    private fun copyToTemp(uri: Uri, target: File): Boolean = try {""",
    """    private fun pickedSize(uri: Uri): Long? = try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null }
    } catch (_: Throwable) {
        null
    }

    private fun copyToTemp(uri: Uri, target: File): Boolean = try {""")
    s = s.replace("""        const val MAX_IMPORT_BYTES = 250L * 1024 * 1024""",
                  """        const val MAX_IMPORT_BYTES = 250L * 1024 * 1024

        /** 60 MB: above this a file is not copied for metadata at all. */
        const val MAX_INSPECT_BYTES = 60L * 1024 * 1024""")
    open(p, 'w', encoding='utf-8').write(s)
    print('size skip added')

# ---------- 2. Importer reports progress ----------
p = 'core/data/src/main/java/com/paperink/core/data/repo/LibraryImporter.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""    suspend fun import(uris: List<Uri>): ImportResult {
        var added = 0
        var duplicates = 0
        for (uri in uris) {""",
              """    suspend fun import(
        uris: List<Uri>,
        onProgress: (index: Int, total: Int, fileName: String) -> Unit = { _, _, _ -> },
    ): ImportResult {
        var added = 0
        var duplicates = 0
        for ((index, uri) in uris.withIndex()) {""")
s = s.replace("""            val name = displayName(uri) ?: uri.lastPathSegment ?: continue
            val title = titleFromFileName(name)""",
              """            val name = displayName(uri) ?: uri.lastPathSegment ?: continue
            onProgress(index + 1, uris.size, name)
            val title = titleFromFileName(name)""")
open(p, 'w', encoding='utf-8').write(s)
print('importer progress added')

# ---------- 3. State carries the progress ----------
p = 'feature/library/src/main/java/com/paperink/feature/library/LibraryState.kt'
s = open(p, encoding='utf-8').read()
if 'ImportProgress' not in s:
    s = s.replace("""data class ImportMessage(""",
                  """/** Which file is being read right now, and how many are left. */
data class ImportProgress(val index: Int, val total: Int, val fileName: String)

data class ImportMessage(""")
    s = s.replace("""    val missingMetadata: Int = 0,""",
                  """    val missingMetadata: Int = 0,
    val importProgress: ImportProgress? = null,""")
    open(p, 'w', encoding='utf-8').write(s)
    print('state progress added')

# ---------- 4. ViewModel drives it ----------
p = 'feature/library/src/main/java/com/paperink/feature/library/LibraryViewModel.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("""            val result = importer.import(uris)
            local.update { it.copy(importMessage = ImportMessage(result.added, result.duplicates)) }""",
              """            val result = importer.import(uris) { index, total, fileName ->
                local.update { it.copy(importProgress = ImportProgress(index, total, fileName)) }
            }
            local.update {
                it.copy(importProgress = null, importMessage = ImportMessage(result.added, result.duplicates))
            }""")
open(p, 'w', encoding='utf-8').write(s)
print('viewmodel progress added')

# ---------- 5. Screen shows it ----------
p = 'feature/library/src/main/java/com/paperink/feature/library/LibraryScreen.kt'
s = open(p, encoding='utf-8').read()
if 'ImportProgressRow' not in s:
    s = s.replace("""        if (state.missingMetadata > 0) {""",
                  """        state.importProgress?.let { progress -> ImportProgressRow(progress) }

        if (state.missingMetadata > 0) {""")
    s = s.replace("""@Composable
private fun RefreshRow(""",
                  """@Composable
private fun ImportProgressRow(progress: ImportProgress) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 1.5.dp,
            color = palette.accent,
        )
        Text(
            text = stringResource(
                R.string.library_import_progress,
                progress.fileName,
                progress.index,
                progress.total,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun RefreshRow(""")
    if 'CircularProgressIndicator' not in s.split('@Composable')[0]:
        s = s.replace("import androidx.compose.material3.Text",
                      "import androidx.compose.material3.CircularProgressIndicator\nimport androidx.compose.material3.Text", 1)
    if 'import androidx.compose.foundation.layout.size' not in s:
        s = s.replace("import androidx.compose.foundation.layout.padding",
                      "import androidx.compose.foundation.layout.padding\nimport androidx.compose.foundation.layout.size", 1)
    open(p, 'w', encoding='utf-8').write(s)
    print('screen progress added')

# ---------- 6. Strings ----------
for path, text in [
    ('core/designsystem/src/main/res/values/strings.xml',
     '    <string name="library_import_progress">Reading %1$s · %2$d of %3$d</string>\n'),
    ('core/designsystem/src/main/res/values-ar/strings.xml',
     '    <string name="library_import_progress">بقرأ %1$s · %2$d من %3$d</string>\n'),
]:
    s = open(path, encoding='utf-8').read()
    if 'library_import_progress' not in s:
        s = s.replace('    <string name="book_details_refresh">', text + '    <string name="book_details_refresh">', 1)
        open(path, 'w', encoding='utf-8').write(s)
print('strings done')

# ---------- 7. Version ----------
p = 'app/build.gradle.kts'
s = open(p, encoding='utf-8').read()
s = s.replace('versionCode = 2', 'versionCode = 3').replace('versionName = "0.2.0"', 'versionName = "0.2.1"')
open(p, 'w', encoding='utf-8').write(s)
print('version bumped to 0.2.1')
