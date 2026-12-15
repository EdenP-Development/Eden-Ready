package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class ContactActionTargetTest {
    private fun contact(phone:String="",email:String="")=
        PlanContact(UUID.randomUUID().toString(),"Synthetic contact",phone=phone,email=email)

    @Test fun dialAndSmsNormalizeSupportedNumbers() {
        val c=contact("+1 (202) 555-0100")
        assertEquals("tel:+12025550100",ContactActionTarget.dial(c))
        assertEquals("smsto:+12025550100",ContactActionTarget.sms(c))
    }
    @Test fun rejectUnsupportedPhoneActions() {
        for(value in listOf("","tel:911","123#456","123;456","*123#","123,456","123 ext 4","++123","1234567890123456")) {
            assertNull(ContactActionTarget.dial(contact(value)))
            assertNull(ContactActionTarget.sms(contact(value)))
        }
    }
    @Test fun emailEncodesReservedCharactersAndRejectsMultipleRecipients() {
        assertEquals("mailto:synthetic%2Btag@example.invalid",ContactActionTarget.email(contact(email="synthetic+tag@example.invalid")))
        assertEquals("mailto:a%3Fb@example.invalid",ContactActionTarget.email(contact(email="a?b@example.invalid")))
        for(value in listOf("","mailto:a@example.invalid","a@example.invalid?subject=hi","a@example.invalid,b@example.invalid","a b@example.invalid"))
            assertNull(ContactActionTarget.email(contact(email=value)))
    }
    @Test fun oldContactRowsRemainReadableAndEmailRoundTrips() {
        val book=WorkspaceBook().add("Synthetic",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        val catalog=PlanCatalog().create(book,w,"Synthetic plan")
        val plan=catalog.selected(w)!!.addContact("Synthetic contact")
        val old=catalog.replace(w,plan)
        val legacy=PlanCatalogCodec.encode(old)
        assertEquals(8,legacy.lines().first {it.startsWith("C|")}.split('|').size)
        assertEquals("",PlanCatalogCodec.decode(legacy).selected(w)!!.contacts.single().email)
        val next=old.replace(w,plan.replaceContact(plan.contacts.single().copy(email="synthetic@example.invalid")))
        val raw=PlanCatalogCodec.encode(next)
        assertEquals("synthetic@example.invalid",PlanCatalogCodec.decode(raw).selected(w)!!.contacts.single().email)
        assertEquals(raw,PlanCatalogCodec.encode(PlanCatalogCodec.decode(raw)))
    }
}
