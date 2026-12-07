import re

p = 'feature/library/src/main/java/com/paperink/feature/library/LibraryViewModel.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("local.update { it.copy(importMessage = if (count > 0) ImportMessage.Imported(count) else null) }",
              "local.update { it.copy(importMessage = if (count > 0) ImportMessage(added = count, duplicates = 0) else null) }")
open(p, 'w', encoding='utf-8').write(s)

p = 'app/src/main/java/com/paperink/app/PaperInkApp.kt'
s = open(p, encoding='utf-8').read()
s = s.replace("BookDetailsViewModel(container.books, container.collections, bookId)",
              "BookDetailsViewModel(container.books, container.collections, container.importer, bookId)")
s = s.replace("""                        onEdit = { navController.navigate(Routes.bookEdit(bookId)) },""",
              """                        onEdit = { navController.navigate(Routes.bookEdit(bookId)) },
                        onRescan = vm::rescan,""", 1)
s = s.replace("""                        onDismissMessage = vm::dismissMessage,""",
              """                        onDismissMessage = vm::dismissMessage,
                        onRescanMissing = vm::rescanMissing,""", 1)
open(p, 'w', encoding='utf-8').write(s)
print('app wired')

# strings
p = 'core/designsystem/src/main/res/values/strings.xml'
s = open(p, encoding='utf-8').read()
if 'book_details_refresh' not in s:
    s = s.replace('    <string name="book_details_about">',
                  '    <string name="book_details_refresh">Refresh details</string>\n'
                  '    <string name="library_refresh_details">%1$d books still need their details read from the file</string>\n'
                  '    <string name="library_refresh_action">Read now</string>\n'
                  '    <string name="book_details_about">', 1)
open(p, 'w', encoding='utf-8').write(s)

p = 'core/designsystem/src/main/res/values-ar/strings.xml'
s = open(p, encoding='utf-8').read()
if 'book_details_refresh' not in s:
    s = s.replace('    <string name="book_details_about">',
                  '    <string name="book_details_refresh">تحديث البيانات</string>\n'
                  '    <string name="library_refresh_details">%1$d كتاب لسه محتاجين بياناتهم تتقرأ من الملف</string>\n'
                  '    <string name="library_refresh_action">اقرأ دلوقتي</string>\n'
                  '    <string name="book_details_about">', 1)
open(p, 'w', encoding='utf-8').write(s)
print('strings done')
