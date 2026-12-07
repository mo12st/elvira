import re

# 1. Version bump: this carries a schema migration and a feature.
p = 'app/build.gradle.kts'
s = open(p, encoding='utf-8').read()
s = s.replace('versionCode = 1', 'versionCode = 2')
s = s.replace('versionName = "0.1.0-phase1"', 'versionName = "0.2.0"')
open(p, 'w', encoding='utf-8').write(s)
print('version bumped')

# 2. Guard the copy: a huge file must not fill the cache or run unbounded.
p = 'core/data/src/main/java/com/paperink/core/data/metadata/MetadataExtractor.kt'
s = open(p, encoding='utf-8').read()
old = """    private fun copyToTemp(uri: Uri, target: File): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
        } != null && target.length() > 0
    } catch (_: Throwable) {
        false
    }"""
new = """    /**
     * Copies the picked file somewhere seekable so the readers can work on it. Two guards
     * matter on a phone: a file too large to inspect is skipped, and the copy stops before
     * it can eat half of what the cache has left. A skipped file still becomes a book, just
     * with its filename and no details.
     */
    private fun copyToTemp(uri: Uri, target: File): Boolean = try {
        val budget = minOf(MAX_IMPORT_BYTES, context.cacheDir.usableSpace / 2)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > budget) return false
                    output.write(buffer, 0, read)
                }
            }
        } != null && target.length() > 0
    } catch (_: Throwable) {
        false
    }"""
assert old in s
s = s.replace(old, new)
s = s.replace("""    private companion object {
        const val COVER_WIDTH = 720
    }""","""    private companion object {
        const val COVER_WIDTH = 720
        const val MAX_IMPORT_BYTES = 250L * 1024 * 1024
    }""")
open(p, 'w', encoding='utf-8').write(s)
print('copy guard added')
