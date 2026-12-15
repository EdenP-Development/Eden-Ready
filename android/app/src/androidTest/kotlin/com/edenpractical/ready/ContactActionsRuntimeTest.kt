package com.edenpractical.ready

import android.content.Intent
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.edenpractical.ready.core.PlanContact
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ContactActionsRuntimeTest {
    @get:Rule val compose=createComposeRule()
    private val contact=PlanContact(UUID.randomUUID().toString(),"Synthetic",phone="2025550100",email="test@example.invalid")

    @Test fun explicitActionAndUnavailableHandler() {
        val launches=mutableListOf<ContactMethod>()
        compose.setContent { MaterialTheme {Column {ContactActions(contact){launches.add(it);false}}} }
        compose.runOnIdle {assertTrue(launches.isEmpty())}
        compose.onNodeWithText("Call").performClick()
        compose.onNodeWithText("Unable to open the call app. Contact details remain available above.").assertExists()
        compose.onNodeWithText("Text").performClick()
        compose.onNodeWithText("Email").performClick()
        compose.onNodeWithText("Phone: 2025550100").assertExists()
        compose.onNodeWithText("Email: test@example.invalid").assertExists()
        compose.runOnIdle {assertEquals(listOf(ContactMethod.CALL,ContactMethod.TEXT,ContactMethod.EMAIL),launches)}
        assertEquals(Intent.ACTION_DIAL,contactIntent(contact,ContactMethod.CALL)!!.action)
        assertEquals("tel:2025550100",contactIntent(contact,ContactMethod.CALL)!!.data.toString())
        assertEquals(Intent.ACTION_SENDTO,contactIntent(contact,ContactMethod.TEXT)!!.action)
        assertEquals("smsto:2025550100",contactIntent(contact,ContactMethod.TEXT)!!.data.toString())
        assertEquals(Intent.ACTION_SENDTO,contactIntent(contact,ContactMethod.EMAIL)!!.action)
        assertEquals("mailto:test@example.invalid",contactIntent(contact,ContactMethod.EMAIL)!!.data.toString())
        assertNull(contactIntent(contact.copy(phone=""),ContactMethod.CALL))
    }
}
