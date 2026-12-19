package com.edenpractical.ready

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PackagePasswordDialogTest {
    @get:Rule val compose=createComposeRule()
    private val synthetic="synthetic passphrase 01"

    @Test fun creationRequiresMatchingSupportedPassphraseAndPreservesExactCharacters() {
        var received:CharArray?=null
        compose.setContent {MaterialTheme {
            PackagePasswordDialog(true,{}, {received=it})
        }}
        compose.onNodeWithText("Protect package").assertIsNotEnabled()
        compose.onNodeWithText("Sharing passphrase").performTextInput("short")
        compose.onNodeWithText("Protect package").assertIsNotEnabled()
        compose.onNodeWithText("Sharing passphrase").performTextReplacement(" "+synthetic+" ")
        compose.onNodeWithText("Repeat passphrase").performTextInput(synthetic)
        compose.onNodeWithText("Passphrases do not match.").assertExists()
        compose.onNodeWithText("Protect package").assertIsNotEnabled()
        compose.onNodeWithText("Repeat passphrase").performTextReplacement(" "+synthetic+" ")
        compose.onNodeWithText("Protect package").assertIsEnabled().performClick()
        compose.runOnIdle {
            val chars=requireNotNull(received)
            assertArrayEquals((" "+synthetic+" ").toCharArray(),chars)
            chars.fill('\u0000')
        }
        compose.onNodeWithText("Protect package").assertIsNotEnabled()
    }
    @Test fun unlockCancellationClearsEntryAndNeverSubmits() {
        var open by mutableStateOf(true)
        var calls=0
        compose.setContent {MaterialTheme {
            if(open)PackagePasswordDialog(false,{open=false},{calls++;it.fill('\u0000')})
        }}
        compose.onNodeWithText("Repeat passphrase").assertDoesNotExist()
        compose.onNodeWithText("Sharing passphrase").performTextInput(synthetic)
        compose.onNodeWithText("Unlock package").assertIsEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {assertEquals(0,calls);open=true}
        compose.onNodeWithText("Unlock package").assertIsNotEnabled()
    }
}
