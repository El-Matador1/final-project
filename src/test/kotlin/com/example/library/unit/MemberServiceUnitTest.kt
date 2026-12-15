package com.example.library.unit

import com.example.library.models.*
import com.example.library.repositories.MemberRepository
import com.example.library.services.MemberService
import io.mockk.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.*

class MemberServiceUnitTest {

    private lateinit var memberRepository: MemberRepository
    private lateinit var memberService: MemberService

    @BeforeEach
    fun setUp() {
        memberRepository = mockk()
        memberService = MemberService(memberRepository)
    }

    @Test
    fun `createMember succeeds for valid input`() {
        val req = CreateMemberRequest("Ada Lovelace", "ada@library.org", "MEM-2001")
        every { memberRepository.findByEmail(req.email) } returns null
        every { memberRepository.findByMembershipNumber(req.membershipNumber) } returns null
        every { memberRepository.create(req) } returns Member(1, req.fullName, req.email, req.membershipNumber)

        val result = memberService.createMember(req)

        assertIs<ServiceResult.Success<Member>>(result)
        assertEquals("Ada Lovelace", result.data.fullName)
    }

    @Test
    fun `createMember rejects invalid email and blank name`() {
        val req = CreateMemberRequest("", "not-an-email", "")

        val result = memberService.createMember(req)

        assertIs<ServiceResult.ValidationFailure>(result)
        assertEquals(3, result.errors.size)
        verify(exactly = 0) { memberRepository.create(any()) }
    }

    @Test
    fun `createMember returns conflict when email or membership number already registered`() {
        val req = CreateMemberRequest("Ada", "ada@library.org", "MEM-2001")
        every { memberRepository.findByEmail(req.email) } returns Member(1, "Ada", req.email, req.membershipNumber)

        val result = memberService.createMember(req)

        assertIs<ServiceResult.Conflict>(result)
    }

    @Test
    fun `getMember returns NotFound when member does not exist`() {
        every { memberRepository.findById(404) } returns null

        assertIs<ServiceResult.NotFound>(memberService.getMember(404))
    }
}
