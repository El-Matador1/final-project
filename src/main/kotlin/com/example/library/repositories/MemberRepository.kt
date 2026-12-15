package com.example.library.repositories

import com.example.library.database.Members
import com.example.library.models.CreateMemberRequest
import com.example.library.models.Member
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

interface MemberRepository {
    fun findAll(): List<Member>
    fun findById(id: Int): Member?
    fun findByEmail(email: String): Member?
    fun findByMembershipNumber(membershipNumber: String): Member?
    fun create(request: CreateMemberRequest): Member
    fun delete(id: Int): Boolean
}

class PostgresMemberRepository : MemberRepository {

    override fun findAll(): List<Member> = transaction {
        Members.selectAll()
            .orderBy(Members.id to SortOrder.ASC)
            .map { it.toMember() }
    }

    override fun findById(id: Int): Member? = transaction {
        Members.selectAll().where { Members.id eq id }.singleOrNull()?.toMember()
    }

    override fun findByEmail(email: String): Member? = transaction {
        Members.selectAll()
            .where { Members.email.lowerCase() eq email.trim().lowercase() }
            .singleOrNull()
            ?.toMember()
    }

    override fun findByMembershipNumber(membershipNumber: String): Member? = transaction {
        Members.selectAll()
            .where { Members.membershipNumber eq membershipNumber.trim() }
            .singleOrNull()
            ?.toMember()
    }

    override fun create(request: CreateMemberRequest): Member = transaction {
        val now = LocalDateTime.now()
        val stmt = Members.insert {
            it[fullName] = request.fullName.trim()
            it[email] = request.email.trim().lowercase()
            it[membershipNumber] = request.membershipNumber.trim()
            it[active] = true
            it[joinedAt] = now
        }
        Member(
            id = stmt[Members.id],
            fullName = request.fullName.trim(),
            email = request.email.trim().lowercase(),
            membershipNumber = request.membershipNumber.trim(),
            active = true,
            joinedAt = now
        )
    }

    override fun delete(id: Int): Boolean = transaction {
        Members.deleteWhere { with(it) { Members.id eq id } } > 0
    }

    private fun ResultRow.toMember(): Member = Member(
        id = this[Members.id],
        fullName = this[Members.fullName],
        email = this[Members.email],
        membershipNumber = this[Members.membershipNumber],
        active = this[Members.active],
        joinedAt = this[Members.joinedAt]
    )
}
