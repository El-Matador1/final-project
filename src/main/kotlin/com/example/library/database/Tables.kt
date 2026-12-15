package com.example.library.database

import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.datetime
import java.time.LocalDateTime

object Users : Table("users") {
    val id = integer("id").autoIncrement()
    val username = varchar("username", 100).uniqueIndex("uq_users_username")
    val passwordHash = varchar("password_hash", 255)
    val role = varchar("role", 32).default("MEMBER")
    val createdAt = datetime("created_at").default(LocalDateTime.now())

    override val primaryKey = PrimaryKey(id)
}

object Books : Table("books") {
    val id = integer("id").autoIncrement()
    val title = varchar("title", 255)
    val author = varchar("author", 200)
    val isbn = varchar("isbn", 32).uniqueIndex("uq_books_isbn")
    val publishedYear = integer("published_year")
    val genre = varchar("genre", 100)
    val totalCopies = integer("total_copies").default(1)
    val availableCopies = integer("available_copies").default(1)
    val createdAt = datetime("created_at").default(LocalDateTime.now())

    override val primaryKey = PrimaryKey(id)
}

object Members : Table("members") {
    val id = integer("id").autoIncrement()
    val fullName = varchar("full_name", 200)
    val email = varchar("email", 255).uniqueIndex("uq_members_email")
    val membershipNumber = varchar("membership_number", 50).uniqueIndex("uq_members_number")
    val active = bool("active").default(true)
    val joinedAt = datetime("joined_at").default(LocalDateTime.now())

    override val primaryKey = PrimaryKey(id)
}

object Loans : Table("loans") {
    val id = integer("id").autoIncrement()
    val bookId = integer("book_id").references(Books.id, onDelete = ReferenceOption.RESTRICT)
    val memberId = integer("member_id").references(Members.id, onDelete = ReferenceOption.RESTRICT)
    val borrowedAt = datetime("borrowed_at").default(LocalDateTime.now())
    val dueAt = datetime("due_at")
    val returnedAt = datetime("returned_at").nullable()
    val status = varchar("status", 32).default("ACTIVE")

    override val primaryKey = PrimaryKey(id)
}
