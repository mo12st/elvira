package com.paperink.core.data.ocr

import com.paperink.core.data.db.OcrDao
import com.paperink.core.data.db.OcrPageEntity

/** An in-memory stand-in for the page table, so OCR can be tested without a database. */
class FakeOcrDao : OcrDao {

    val rows = mutableMapOf<Pair<Long, Int>, OcrPageEntity>()

    override suspend fun get(bookId: Long, page: Int): OcrPageEntity? = rows[bookId to page]

    override suspend fun pages(bookId: Long, pages: List<Int>): List<OcrPageEntity> =
        pages.mapNotNull { rows[bookId to it] }

    override suspend fun count(bookId: Long): Int = rows.count { it.key.first == bookId }

    override suspend fun storedPages(bookId: Long): List<Int> =
        rows.keys.filter { it.first == bookId }.map { it.second }.sorted()

    override suspend fun insert(page: OcrPageEntity) {
        rows[page.bookId to page.pageIndex] = page
    }

    override suspend fun clear(bookId: Long) {
        rows.keys.removeAll { it.first == bookId }
    }
}
