package com.example

import com.example.data.UserFacingException
import com.example.data.cloudTimeoutsFor
import com.example.data.parseTranslation
import com.example.model.SupportedLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TranslationParsingTest {

  @Test
  fun `cut-off reply never exposes the conversation`() {
    val error = assertThrows(UserFacingException::class.java) {
      parseTranslation("""{"original_text":"my secret sentence","translated_text":"mein gehei""", null)
    }
    assertFalse(error.stackTraceToString().contains("secret"))
    assertNull(error.cause)
  }

  @Test
  fun `valid reply is parsed`() {
    val result = parseTranslation(
      """{"detected_language":"German","original_text":"Hallo","translated_text":"Hello"}""",
      null
    )
    assertEquals(SupportedLanguage.GERMAN, result.detectedLanguage)
    assertEquals(SupportedLanguage.ENGLISH, result.targetLanguage)
    assertEquals("Hello", result.translatedText)
  }

  @Test
  fun `text waits 15 seconds and a full recording at most 30`() {
    val text = cloudTimeoutsFor(audioSizeBytes = 0)
    assertEquals(15_000L, text.primaryMs + text.fallbackMs)
    val audio = cloudTimeoutsFor(audioSizeBytes = 18 * 1024 * 1024)
    assertEquals(30_000L, audio.primaryMs + audio.fallbackMs)
    assertTrue(audio.primaryMs > audio.fallbackMs)
  }
}
