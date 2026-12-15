package com.example.library.cache

import com.example.library.models.Book
import com.example.library.models.CacheStatsResponse
import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import java.util.concurrent.TimeUnit

class BookCache {
    private val bookByIdCache: Cache<Int, Book> = Caffeine.newBuilder()
        .expireAfterWrite(10, TimeUnit.MINUTES)
        .maximumSize(1000)
        .recordStats()
        .build()

    private val bookListCache: Cache<String, List<Book>> = Caffeine.newBuilder()
        .expireAfterWrite(5, TimeUnit.MINUTES)
        .maximumSize(50)
        .recordStats()
        .build()

    fun getBookById(id: Int): Book? = bookByIdCache.getIfPresent(id)

    fun putBook(id: Int, book: Book) {
        bookByIdCache.put(id, book)
    }

    fun invalidateBook(id: Int) {
        bookByIdCache.invalidate(id)
        bookListCache.invalidateAll()
    }

    fun getAllBooks(): List<Book>? = bookListCache.getIfPresent("ALL")

    fun putAllBooks(books: List<Book>) {
        bookListCache.put("ALL", books)
    }

    fun invalidateAll() {
        bookByIdCache.invalidateAll()
        bookListCache.invalidateAll()
    }

    fun getStats(): CacheStatsResponse = CacheStatsResponse(
        hitCount = bookByIdCache.stats().hitCount() + bookListCache.stats().hitCount(),
        missCount = bookByIdCache.stats().missCount() + bookListCache.stats().missCount(),
        hitRate = run {
            val totalHits = bookByIdCache.stats().hitCount() + bookListCache.stats().hitCount()
            val totalMisses = bookByIdCache.stats().missCount() + bookListCache.stats().missCount()
            val total = totalHits + totalMisses
            if (total == 0L) 0.0 else totalHits.toDouble() / total.toDouble()
        },
        cachedByIdSize = bookByIdCache.estimatedSize(),
        listCacheSize = bookListCache.estimatedSize()
    )
}
