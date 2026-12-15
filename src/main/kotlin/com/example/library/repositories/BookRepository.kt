package com.example.library.repositories

import com.example.library.database.Books
import com.example.library.models.Book
import com.example.library.models.CreateBookRequest
import com.example.library.models.UpdateBookRequest
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

interface BookRepository {
    fun findAll(): List<Book>
    fun findById(id: Int): Book?
    fun findByIsbn(isbn: String): Book?
    fun create(request: CreateBookRequest): Book
    fun update(id: Int, request: UpdateBookRequest): Book?
    fun updateAvailableCopies(id: Int, delta: Int): Boolean
    fun delete(id: Int): Boolean
}

class PostgresBookRepository : BookRepository {

    override fun findAll(): List<Book> = transaction {
        Books.selectAll()
            .orderBy(Books.id to SortOrder.ASC)
            .map { it.toBook() }
    }

    override fun findById(id: Int): Book? = transaction {
        Books.selectAll().where { Books.id eq id }.singleOrNull()?.toBook()
    }

    override fun findByIsbn(isbn: String): Book? = transaction {
        Books.selectAll()
            .where { Books.isbn eq isbn.trim() }
            .singleOrNull()
            ?.toBook()
    }

    override fun create(request: CreateBookRequest): Book = transaction {
        val now = LocalDateTime.now()
        val stmt = Books.insert {
            it[title] = request.title.trim()
            it[author] = request.author.trim()
            it[isbn] = request.isbn.trim()
            it[publishedYear] = request.publishedYear
            it[genre] = request.genre.trim()
            it[totalCopies] = request.totalCopies
            it[availableCopies] = request.totalCopies
            it[createdAt] = now
        }
        Book(
            id = stmt[Books.id],
            title = request.title.trim(),
            author = request.author.trim(),
            isbn = request.isbn.trim(),
            publishedYear = request.publishedYear,
            genre = request.genre.trim(),
            totalCopies = request.totalCopies,
            availableCopies = request.totalCopies,
            createdAt = now
        )
    }

    override fun update(id: Int, request: UpdateBookRequest): Book? = transaction {
        val existing = Books.selectAll().where { Books.id eq id }.singleOrNull() ?: return@transaction null
        val borrowedCount = existing[Books.totalCopies] - existing[Books.availableCopies]
        val newAvailable = (request.totalCopies - borrowedCount).coerceAtLeast(0)

        Books.update({ Books.id eq id }) {
            it[title] = request.title.trim()
            it[author] = request.author.trim()
            it[isbn] = request.isbn.trim()
            it[publishedYear] = request.publishedYear
            it[genre] = request.genre.trim()
            it[totalCopies] = request.totalCopies
            it[availableCopies] = newAvailable
        }
        Books.selectAll().where { Books.id eq id }.singleOrNull()?.toBook()
    }

    override fun updateAvailableCopies(id: Int, delta: Int): Boolean = transaction {
        val existing = Books.selectAll().where { Books.id eq id }.singleOrNull() ?: return@transaction false
        val updatedAvailable = existing[Books.availableCopies] + delta
        if (updatedAvailable < 0 || updatedAvailable > existing[Books.totalCopies]) {
            return@transaction false
        }
        Books.update({ Books.id eq id }) {
            it[availableCopies] = updatedAvailable
        } > 0
    }

    override fun delete(id: Int): Boolean = transaction {
        Books.deleteWhere { with(it) { Books.id eq id } } > 0
    }

    private fun ResultRow.toBook(): Book = Book(
        id = this[Books.id],
        title = this[Books.title],
        author = this[Books.author],
        isbn = this[Books.isbn],
        publishedYear = this[Books.publishedYear],
        genre = this[Books.genre],
        totalCopies = this[Books.totalCopies],
        availableCopies = this[Books.availableCopies],
        createdAt = this[Books.createdAt]
    )
}
