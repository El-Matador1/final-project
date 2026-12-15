package com.example.library.unit

import com.example.library.cache.BookCache
import com.example.library.models.*
import com.example.library.repositories.BookRepository
import com.example.library.services.BookService
import io.mockk.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.*

class BookServiceUnitTest {

    private lateinit var bookRepository: BookRepository
    private lateinit var bookCache: BookCache
    private lateinit var bookService: BookService

    @BeforeEach
    fun setUp() {
        bookRepository = mockk()
        bookCache = BookCache()
        bookService = BookService(bookRepository, bookCache)
    }

    private fun sampleBook(id: Int = 1, isbn: String = "978-0135957059") = Book(
        id = id,
        title = "Clean Code",
        author = "Robert C. Martin",
        isbn = isbn,
        publishedYear = 2008,
        genre = "Software Engineering",
        totalCopies = 3,
        availableCopies = 3
    )

    @Test
    fun `createBook succeeds and caches invalidated when request is valid`() {
        val req = CreateBookRequest("Clean Code", "Robert C. Martin", "978-0132350884", 2008, "Software Engineering", 3)
        every { bookRepository.findByIsbn(req.isbn) } returns null
        every { bookRepository.create(req) } returns sampleBook(isbn = req.isbn)

        val result = bookService.createBook(req)

        assertIs<ServiceResult.Success<Book>>(result)
        assertEquals("Clean Code", result.data.title)
        verify(exactly = 1) { bookRepository.create(req) }
    }

    @Test
    fun `createBook returns validation failure for blank fields and invalid year or copies`() {
        val invalid = CreateBookRequest(" ", "", "", 1200, "", 0)

        val result = bookService.createBook(invalid)

        assertIs<ServiceResult.ValidationFailure>(result)
        assertEquals(6, result.errors.size)
        verify(exactly = 0) { bookRepository.create(any()) }
    }

    @Test
    fun `createBook returns conflict when ISBN already exists`() {
        val req = CreateBookRequest("Clean Code", "Robert C. Martin", "978-0132350884", 2008, "Software Engineering", 2)
        every { bookRepository.findByIsbn(req.isbn) } returns sampleBook(isbn = req.isbn)

        val result = bookService.createBook(req)

        assertIs<ServiceResult.Conflict>(result)
        verify(exactly = 0) { bookRepository.create(any()) }
    }

    @Test
    fun `getBook caches repository result and serves subsequent reads from cache`() {
        val book = sampleBook(id = 7)
        every { bookRepository.findById(7) } returns book

        val first = bookService.getBook(7)
        val second = bookService.getBook(7)

        assertIs<ServiceResult.Success<Book>>(first)
        assertIs<ServiceResult.Success<Book>>(second)
        assertEquals(book, second.data)
        verify(exactly = 1) { bookRepository.findById(7) }
        assertEquals(1L, bookCache.getStats().hitCount)
        assertEquals(1L, bookCache.getStats().missCount)
    }

    @Test
    fun `getBook returns NotFound when book does not exist`() {
        every { bookRepository.findById(99) } returns null

        val result = bookService.getBook(99)

        assertIs<ServiceResult.NotFound>(result)
    }

    @Test
    fun `updateBook updates book and invalidates cached entry`() {
        bookCache.putBook(1, sampleBook(id = 1))
        val req = UpdateBookRequest("Clean Code 2nd Ed", "Robert C. Martin", "978-0135957059", 2025, "Software", 4)
        val updated = sampleBook(id = 1).copy(title = req.title, publishedYear = 2025, totalCopies = 4)
        every { bookRepository.findByIsbn(req.isbn) } returns sampleBook(id = 1)
        every { bookRepository.update(1, req) } returns updated

        val result = bookService.updateBook(1, req)

        assertIs<ServiceResult.Success<Book>>(result)
        assertEquals("Clean Code 2nd Ed", result.data.title)
        assertNull(bookCache.getBookById(1))
    }

    @Test
    fun `deleteBook invalidates cache on success and returns NotFound when missing`() {
        bookCache.putBook(1, sampleBook(id = 1))
        every { bookRepository.delete(1) } returns true
        every { bookRepository.delete(2) } returns false

        assertIs<ServiceResult.Success<Unit>>(bookService.deleteBook(1))
        assertNull(bookCache.getBookById(1))
        assertIs<ServiceResult.NotFound>(bookService.deleteBook(2))
    }
}
