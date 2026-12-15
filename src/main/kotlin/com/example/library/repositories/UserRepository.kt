package com.example.library.repositories

import com.example.library.database.Users
import com.example.library.models.UserRecord
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

interface UserRepository {
    fun findById(id: Int): UserRecord?
    fun findByUsername(username: String): UserRecord?
    fun create(username: String, passwordHash: String, role: String = "MEMBER"): UserRecord
}

class PostgresUserRepository : UserRepository {

    override fun findById(id: Int): UserRecord? = transaction {
        Users.selectAll().where { Users.id eq id }.singleOrNull()?.toUserRecord()
    }

    override fun findByUsername(username: String): UserRecord? = transaction {
        Users.selectAll()
            .where { Users.username.lowerCase() eq username.trim().lowercase() }
            .singleOrNull()
            ?.toUserRecord()
    }

    override fun create(username: String, passwordHash: String, role: String): UserRecord = transaction {
        val now = LocalDateTime.now()
        val stmt = Users.insert {
            it[Users.username] = username.trim()
            it[Users.passwordHash] = passwordHash
            it[Users.role] = role
            it[Users.createdAt] = now
        }
        UserRecord(
            id = stmt[Users.id],
            username = username.trim(),
            passwordHash = passwordHash,
            role = role,
            createdAt = now
        )
    }

    private fun ResultRow.toUserRecord(): UserRecord = UserRecord(
        id = this[Users.id],
        username = this[Users.username],
        passwordHash = this[Users.passwordHash],
        role = this[Users.role],
        createdAt = this[Users.createdAt]
    )
}
