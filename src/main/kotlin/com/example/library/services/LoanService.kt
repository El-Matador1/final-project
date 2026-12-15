package com.example.library.services

import com.example.library.cache.BookCache
import com.example.library.models.*
import com.example.library.repositories.BookRepository
import com.example.library.repositories.LoanRepository
import com.example.library.repositories.MemberRepository

class LoanService(
    private val loanRepository: LoanRepository,
    private val bookRepository: BookRepository,
    private val memberRepository: MemberRepository,
    private val bookCache: BookCache
) {

    fun getAllLoans(memberId: Int? = null, activeOnly: Boolean = false): ServiceResult<List<Loan>> =
        ServiceResult.Success(loanRepository.findAll(memberId, activeOnly))

    fun getLoan(id: Int): ServiceResult<Loan> {
        val loan = loanRepository.findById(id)
            ?: return ServiceResult.NotFound("Loan with id $id not found")
        return ServiceResult.Success(loan)
    }

    fun getOverdueLoans(): ServiceResult<List<Loan>> =
        ServiceResult.Success(loanRepository.findOverdue())

    fun borrowBook(request: CreateLoanRequest): ServiceResult<Loan> {
        val errors = mutableListOf<ValidationError>()
        if (request.bookId <= 0) errors.add(ValidationError("bookId", "bookId must be positive"))
        if (request.memberId <= 0) errors.add(ValidationError("memberId", "memberId must be positive"))
        if (request.loanDays < 1 || request.loanDays > 90) {
            errors.add(ValidationError("loanDays", "loanDays must be between 1 and 90"))
        }
        if (errors.isNotEmpty()) {
            return ServiceResult.ValidationFailure(errors)
        }

        val member = memberRepository.findById(request.memberId)
            ?: return ServiceResult.NotFound("Member with id ${request.memberId} not found")
        if (!member.active) {
            return ServiceResult.ValidationFailure(
                listOf(ValidationError("memberId", "Member account is inactive and cannot borrow books"))
            )
        }

        val book = bookRepository.findById(request.bookId)
            ?: return ServiceResult.NotFound("Book with id ${request.bookId} not found")
        if (book.availableCopies <= 0) {
            return ServiceResult.ValidationFailure(
                listOf(ValidationError("bookId", "No copies currently available for '${book.title}'"))
            )
        }

        val loan = loanRepository.createLoanAtomically(request)
            ?: return ServiceResult.ValidationFailure(
                listOf(ValidationError("bookId", "Unable to borrow book because no copies remain available"))
            )

        bookCache.invalidateAll()
        return ServiceResult.Success(loan)
    }

    fun returnBook(loanId: Int): ServiceResult<Loan> {
        val existing = loanRepository.findById(loanId)
            ?: return ServiceResult.NotFound("Loan with id $loanId not found")

        if (existing.status == "RETURNED") {
            return ServiceResult.ValidationFailure(
                listOf(ValidationError("status", "Loan with id $loanId has already been returned"))
            )
        }

        val returned = loanRepository.returnLoanAtomically(loanId)
            ?: return ServiceResult.ValidationFailure(
                listOf(ValidationError("status", "Unable to return loan with id $loanId"))
            )

        bookCache.invalidateAll()
        return ServiceResult.Success(returned)
    }
}
