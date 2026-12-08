package com.paperink.core.data.db

import com.paperink.core.model.Book
import com.paperink.core.model.BookClass
import com.paperink.core.model.BookFormat
import com.paperink.core.model.Collection
import com.paperink.core.model.ReadingStatus

fun BookEntity.toModel(): Book = Book(
    id = id,
    title = title,
    author = author,
    description = description,
    genre = genre,
    publisher = publisher,
    publishedYear = publishedYear,
    language = language,
    isbn = isbn,
    pageCount = pageCount,
    format = BookFormat.from(format),
    fileUri = fileUri,
    coverPath = coverPath,
    metadataSource = metadataSource,
    localPath = localPath,
    readOffset = readOffset,
    bookmarkOffset = bookmarkOffset,
    sourceId = sourceId,
    sourceName = sourceName,
    sourceUrl = sourceUrl,
    licence = licence,
    status = ReadingStatus.from(status),
    ratingTenths = ratingTenths,
    favorite = favorite,
    review = review,
    tags = if (tags.isBlank()) emptyList() else tags.split("|").map { it.trim() }.filter { it.isNotEmpty() },
    startDate = startDate,
    finishDate = finishDate,
    rereadCount = rereadCount,
    addedAt = addedAt,
    updatedAt = updatedAt,
    bookClass = BookClass.from(classification),
    bookClassReason = classificationReason,
    outsideSource = outsideSource,
    outsideUrl = outsideUrl,
)

fun Book.toEntity(): BookEntity = BookEntity(
    id = id,
    title = title,
    author = author,
    description = description,
    genre = genre,
    publisher = publisher,
    publishedYear = publishedYear,
    language = language,
    isbn = isbn,
    pageCount = pageCount,
    format = format?.storage,
    fileUri = fileUri,
    coverPath = coverPath,
    metadataSource = metadataSource,
    localPath = localPath,
    readOffset = readOffset,
    bookmarkOffset = bookmarkOffset,
    sourceId = sourceId,
    sourceName = sourceName,
    sourceUrl = sourceUrl,
    licence = licence,
    status = status.storage,
    ratingTenths = ratingTenths,
    favorite = favorite,
    review = review,
    tags = tags.joinToString("|"),
    startDate = startDate,
    finishDate = finishDate,
    rereadCount = rereadCount,
    addedAt = addedAt,
    updatedAt = updatedAt,
)

fun CollectionRow.toModel(): Collection = Collection(
    id = id,
    name = name,
    description = description,
    colorHex = colorHex,
    createdAt = createdAt,
    bookCount = bookCount,
)

fun CollectionEntity.toModel(bookCount: Int = 0): Collection = Collection(
    id = id,
    name = name,
    description = description,
    colorHex = colorHex,
    createdAt = createdAt,
    bookCount = bookCount,
)
