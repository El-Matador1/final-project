package com.example.library.repositories

import com.example.library.database.Books
import com.example.library.database.Loans
import com.example.library.models.CreateLoanRequest
import com.example.library.models.Loan
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

interface LoanRepository {
    fun findAll(memberId: Int? = null, activeOnly: Boolean = false): List<Loan>
    fun findById(id: Int): Loan?
    fun findOverdue(now: LocalDateTime = LocalDateTime.now()): List<Loan>
    fun createLoanAtomically(request: CreateLoanRequest): Loan?
    fun returnLoanAtomically(loanId: Int): Loan?
}

class PostgresLoanRepository : LoanRepository {

    override fun findAll(memberId: Int?, activeOnly: Boolean): List<Loan> = transaction {
        val query = Loans.selectAll()
        val filtered = when {
            memberId != null && activeOnly -> query.where { (Loans.memberId eq memberId) and (Loans.status eq "ACTIVE") }
            memberId != null -> query.where { Loans.memberId eq memberId }
            activeOnly -> query.where { Loans.status eq "ACTIVE" }
            else -> query
        }
        filtered.orderBy(Loans.id to SortOrder.DESC).map { it.toLoan() }
    }

    override fun findById(id: Int): Loan? = transaction {
        Loans.selectAll().where { Loans.id eq id }.singleOrNull()?.toLoan()
    }

    override fun findOverdue(now: LocalDateTime): List<Loan> = transaction {
        Loans.selectAll()
            .where { (Loans.status eq "ACTIVE") and (Loans.dueAt less now) }
            .orderBy(Loans.dueAt to SortOrder.ASC)
            .map { it.toLoan() }
    }

    override fun createLoanAtomically(request: CreateLoanRequest): Loan? = transaction {
        val book = Books.selectAll().where { Books.id eq request.bookId }.singleOrNull() ?: return@transaction null
        if (book[Books.availableCopies] <= 0) return@transaction null

        val updated = Books.update({ (Books.id eq request.bookId) and (Books.availableCopies greater 0) }) {
            with(SqlExpressionBuilder) {
                it[availableCopies] = availableCopies - 1
            }
        }
        if (updated == 0) return@transaction null

        val now = LocalDateTime.now()
        val due = now.plusDays(request.loanDays.toLong())
        val stmt = Loans.insert {
            it[bookId] = request.bookId
            it[memberId] = request.memberId
            it[borrowedAt] = now
            it[dueAt] = due
            it[returnedAt] = null
            it[status] = "ACTIVE"
        }
        Loan(
            id = stmt[Loans.id],
            bookId = request.bookId,
            memberId = request.memberId,
            borrowedAt = now,
            dueAt = due,
            returnedAt = null,
            status = "ACTIVE"
        )
    }

    override fun returnLoanAtomically(loanId: Int): Loan? = transaction {
        val existing = Loans.selectAll().where { Loans.id eq loanId }.singleOrNull() ?: return@transaction null
        if (existing[Loans.status] == "RETURNED") return@transaction null

        val now = LocalDateTime.now()
        Loans.update({ Loans.id eq loanId }) {
            it[status] = "RETURNED"
            it[returnedAt] = now
        }
        Books.update({ Books.id eq existing[Loans.bookId] }) {
            with(SqlExpressionBuilder) {
                it[availableCopies] = availableCopies + 1
            }
        }
        Loans.selectAll().where { Loans.id eq loanId }.singleOrNull()?.toLoan()
    }

    private fun ResultRow.toLoan(): Loan = Loan(
        id = this[Loans.id],
        bookId = this[Loans.bookId],
        memberId = this[Loans.memberId],
        borrowedAt = this[Loans.borrowedAt],
        dueAt = this[Loans.dueAt],
        returnedAt = this[Loans.returnedAt],
        status = this[Loans.status]
    )
}
