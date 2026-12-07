package com.paperink.core.data.repo

import com.paperink.core.data.db.CollectionBookEntity
import com.paperink.core.data.db.CollectionDao
import com.paperink.core.data.db.CollectionEntity
import com.paperink.core.data.db.toModel
import com.paperink.core.model.Collection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CollectionRepository(private val dao: CollectionDao) {

    fun observeCollections(): Flow<List<Collection>> =
        dao.observeAll().map { rows -> rows.map { it.toModel() } }

    fun observeCollection(id: Long): Flow<Collection?> =
        dao.observeOne(id).map { it?.toModel() }

    fun observeBookIds(collectionId: Long): Flow<List<Long>> = dao.observeBookIds(collectionId)

    fun observeCollectionIdsForBook(bookId: Long): Flow<List<Long>> =
        dao.observeCollectionIdsForBook(bookId)

    suspend fun create(
        name: String,
        description: String,
        colorHex: String,
        now: Long = System.currentTimeMillis(),
    ): Long = dao.insert(
        CollectionEntity(
            name = name.trim(),
            description = description.trim(),
            colorHex = colorHex,
            createdAt = now,
        ),
    )

    suspend fun update(collection: Collection) {
        dao.update(
            CollectionEntity(
                id = collection.id,
                name = collection.name.trim(),
                description = collection.description.trim(),
                colorHex = collection.colorHex,
                createdAt = collection.createdAt,
            ),
        )
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun addBooks(collectionId: Long, bookIds: List<Long>) {
        if (bookIds.isEmpty()) return
        var position = dao.maxPosition(collectionId) + 1
        dao.addBooks(
            bookIds.map { bookId ->
                CollectionBookEntity(collectionId = collectionId, bookId = bookId, position = position++)
            },
        )
    }

    suspend fun removeBooks(collectionId: Long, bookIds: List<Long>) {
        if (bookIds.isEmpty()) return
        dao.removeBooks(collectionId, bookIds)
    }

    suspend fun removeBooksFromAll(bookIds: List<Long>) {
        if (bookIds.isEmpty()) return
        dao.removeBooksFromAll(bookIds)
    }
}
