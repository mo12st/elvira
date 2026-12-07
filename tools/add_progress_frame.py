p = 'app/src/test/java/com/paperink/screenshots/PaperScreens.kt'
s = open(p, encoding='utf-8').read()
if 'libraryImportProgress' not in s:
    s = s.replace("""    @Test
    fun libraryList()""",
                  """    @Test
    fun libraryImportProgress() = shoot("library_import_progress") { _ ->
        Library(state(LibraryView.GRID).copy(importProgress = ImportProgress(2, 5, "alice.epub")))
    }

    @Test
    fun libraryList()""")
    open(p, 'w', encoding='utf-8').write(s)
    print('frame added')
else:
    print('already there')
