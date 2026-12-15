package com.example.library.services

import com.example.library.models.*
import com.example.library.repositories.MemberRepository

class MemberService(private val memberRepository: MemberRepository) {

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun getAllMembers(): ServiceResult<List<Member>> =
        ServiceResult.Success(memberRepository.findAll())

    fun getMember(id: Int): ServiceResult<Member> {
        val member = memberRepository.findById(id)
            ?: return ServiceResult.NotFound("Member with id $id not found")
        return ServiceResult.Success(member)
    }

    fun createMember(request: CreateMemberRequest): ServiceResult<Member> {
        val errors = mutableListOf<ValidationError>()
        if (request.fullName.isBlank()) {
            errors.add(ValidationError("fullName", "Full name cannot be blank"))
        }
        if (!emailRegex.matches(request.email.trim())) {
            errors.add(ValidationError("email", "Email must be a valid email address"))
        }
        if (request.membershipNumber.isBlank()) {
            errors.add(ValidationError("membershipNumber", "Membership number cannot be blank"))
        }
        if (errors.isNotEmpty()) {
            return ServiceResult.ValidationFailure(errors)
        }

        if (memberRepository.findByEmail(request.email) != null) {
            return ServiceResult.Conflict("A member with email '${request.email}' already exists")
        }
        if (memberRepository.findByMembershipNumber(request.membershipNumber) != null) {
            return ServiceResult.Conflict("A member with membership number '${request.membershipNumber}' already exists")
        }

        return ServiceResult.Success(memberRepository.create(request))
    }

    fun deleteMember(id: Int): ServiceResult<Unit> {
        return if (memberRepository.delete(id)) {
            ServiceResult.Success(Unit)
        } else {
            ServiceResult.NotFound("Member with id $id not found")
        }
    }
}
