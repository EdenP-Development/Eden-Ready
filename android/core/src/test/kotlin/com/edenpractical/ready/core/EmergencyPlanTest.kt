package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*

class EmergencyPlanTest {
    @Test fun workspaceIsolation() {
        val first=WorkspaceBook().add("Synthetic residence",WorkspaceCategory.RESIDENCE)
        val a=first.selectedId!!
        val book=first.add("Synthetic business",WorkspaceCategory.BUSINESS)
        val b=book.selectedId!!
        val catalog=PlanCatalog().create(book,a,"Household plan").create(book,b,"Business plan")
        val plan=catalog.selected(a)!!
        val changed=catalog.replace(a,plan.edit("Revised plan","Fire","Synthetic notes"))
        assertEquals("Revised plan",changed.selected(a)!!.title)
        assertEquals("Business plan",changed.selected(b)!!.title)
        assertEquals("Household plan",catalog.selected(a)!!.title)
        assertThrows(IllegalArgumentException::class.java){catalog.select(b,plan.id)}
        assertThrows(IllegalArgumentException::class.java){catalog.replace(b,plan)}
    }
    @Test fun optionalPaceAndReplacement() {
        val book=WorkspaceBook().add("Synthetic",WorkspaceCategory.RESIDENCE)
        val plan=PlanCatalog().create(book,book.selectedId!!,"Plan").selected(book.selectedId!!)!!
        assertTrue(plan.arrangements.isEmpty())
        val revised=plan.arrange(ContingencyTier.EMERGENCY,"Synthetic fallback")
            .arrange(ContingencyTier.PRIMARY,"First")
            .arrange(ContingencyTier.PRIMARY,"Revised")
        assertEquals(listOf(ContingencyTier.PRIMARY,ContingencyTier.EMERGENCY),revised.arrangements.map { it.tier })
        assertEquals("Revised",revised.arrangements.first().instructions)
        assertTrue(plan.arrangements.isEmpty())
    }
    @Test fun invalidInputRejected() {
        val book=WorkspaceBook().add("Synthetic",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        assertThrows(IllegalArgumentException::class.java){PlanCatalog().create(book,w," ")}
        assertThrows(IllegalArgumentException::class.java){PlanCatalog().create(book,w,"a".repeat(81))}
        assertThrows(IllegalArgumentException::class.java){PlanArrangement(ContingencyTier.PRIMARY,"a".repeat(4001))}
        assertThrows(IllegalArgumentException::class.java){PlanCatalog().create(book,"invalid","Plan")}
    }
}
