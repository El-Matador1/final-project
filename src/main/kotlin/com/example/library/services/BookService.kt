package com.example.library.services

import com.example.library.cache.BookCache
import com.example.library.models.*
import com.example.library.repositories.BookRepository

class BookService(
    private val bookRepository: BookRepository,
    private val bookCache: BookCache
) {

    fun getAllBooks(genre: String? = null, author: String? = null, availableOnly: Boolean = false): ServiceResult<List<Book>> {
        val isUnfiltered = genre.isNullOrBlank() && author.isNullOrBlank() && !availableOnly
        if (isUnfiltered) {
            val cached = bookCache.getAllBooks()
            if (cached != null) {
                return ServiceResult.Success(cached)
            }
        }

        val books = bookRepository.findAll().filter { book ->
            val matchesGenre = genre.isNullOrBlank() || book.genre.contains(genre, ignoreCase = true)
            val matchesAuthor = author.isNullOrBlank() || book.author.contains(author, ignoreCase = true)
            val matchesAvailable = !availableOnly || book.availableCopies > 0
            matchesGenre && matchesAuthor && matchesAvailable
        }

        if (isUnfiltered) {
            bookCache.putAllBooks(books)
        }
        return ServiceResult.Success(books)
    }

    fun getBook(id: Int): ServiceResult<Book> {
        val cached = bookCache.getBookById(id)
        if (cached != null) {
            return ServiceResult.Success(cached)
        }

        val book = bookRepository.findById(id)
            ?: return ServiceResult.NotFound("Book with id $id not found")

        bookCache.putBook(id, book)
        return ServiceResult.Success(book)
    }

    fun createBook(request: CreateBookRequest): ServiceResult<Book> {
        val errors = validateBook(
            title = request.title,
            author = request.author,
            isbn = request.isbn,
            publishedYear = request.publishedYear,
            genre = request.genre,
            totalCopies = request.totalCopies
        )
        if (errors.isNotEmpty()) {
            return ServiceResult.ValidationFailure(errors)
        }

        if (bookRepository.findByIsbn(request.isbn) != null) {
            return ServiceResult.Conflict("A book with ISBN '${request.isbn}' already exists")
        }

        val created = bookRepository.create(request)
        bookCache.invalidateAll()
        return ServiceResult.Success(created)
    }

    fun updateBook(id: Int, request: UpdateBookRequest): ServiceResult<Book> {
        val errors = validateBook(
            title = request.title,
            author = request.author,
            isbn = request.isbn,
            publishedYear = request.publishedYear,
            genre = request.genre,
            totalCopies = request.totalCopies
        )
        if (errors.isNotEmpty()) {
            return ServiceResult.ValidationFailure(errors)
        }

        val existingWithIsbn = bookRepository.findByIsbn(request.isbn)
        if (existingWithIsbn != null && existingWithIsbn.id != id) {
            return ServiceResult.Conflict("A book with ISBN '${request.isbn}' already exists")
        }

        val updated = bookRepository.update(id, request)
            ?: return ServiceResult.NotFound("Book with id $id not found")

        bookCache.invalidateBook(id)
        return ServiceResult.Success(updated)
    }

    fun deleteBook(id: Int): ServiceResult<Unit> {
        return if (bookRepository.delete(id)) {
            bookCache.invalidateBook(id)
            ServiceResult.Success(Unit)
        } else {
            ServiceResult.NotFound("Book with id $id not found")
        }
    }

    private fun validateBook(
        title: String,
        author: String,
        isbn: String,
        publishedYear: Int,
        genre: String,
        totalCopies: Int
    ): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        if (title.isBlank()) errors.add(ValidationError("title", "Title cannot be blank"))
        if (title.length > 255) errors.add(ValidationError("title", "Title cannot exceed 255 characters"))
        if (author.isBlank()) errors.add(ValidationError("author", "Author cannot be blank"))
        if (isbn.isBlank()) errors.add(ValidationError("isbn", "ISBN cannot be blank"))
        if (genre.isBlank()) errors.add(ValidationError("genre", "Genre cannot be blank"))
        if (publishedYear < 1450 || publishedYear > 2100) {
            errors.add(ValidationError("publishedYear", "Published year must be between 1450 and 2100"))
        }
        if (totalCopies < 1) {
            errors.add(ValidationError("totalCopies", "Total copies must be at least 1"))
        }
        return errors
    }
}
