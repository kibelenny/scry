package com.kibelenny.scry.share

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedTextTest {
    @Test
    fun subjectWins() {
        assertEquals("Bien - Omoka", sharedTitle("https://youtu.be/abcdefghijk", "Bien - Omoka"))
    }

    @Test
    fun watchOnYouTubeWrapperIsStripped() {
        assertEquals("Omoka", sharedTitle("https://youtu.be/abcdefghijk", "Watch \"Omoka\" on YouTube"))
        assertEquals("Omoka", sharedTitle("https://youtu.be/abcdefghijk", "Watch “Omoka” on YouTube"))
    }

    @Test
    fun browserTitleSuffixIsStripped() {
        assertEquals("Bien - Omoka (Official Video)", sharedTitle("https://www.youtube.com/watch?v=abcdefghijk", "Bien - Omoka (Official Video) - YouTube"))
    }

    @Test
    fun textBeforeTheLinkWhenNoSubject() {
        assertEquals("Kaumbete by Bien", sharedTitle("Kaumbete by Bien https://youtu.be/abcdefghijk?si=x", null))
        assertEquals("Kaumbete", sharedTitle("Kaumbete: youtube.com/watch?v=abcdefghijk", ""))
        assertEquals("Kaumbete", sharedTitle("\"Kaumbete\"\nhttps://youtu.be/abcdefghijk", null))
    }

    @Test
    fun defaultWhenOnlyALink() {
        assertEquals(DEFAULT_TITLE, sharedTitle("https://youtu.be/abcdefghijk", null))
        assertEquals(DEFAULT_TITLE, sharedTitle("https://youtu.be/abcdefghijk", "https://youtu.be/abcdefghijk"))
        assertEquals(DEFAULT_TITLE, sharedTitle("  https://youtu.be/abcdefghijk  ", "   "))
        assertEquals(DEFAULT_TITLE, sharedTitle(null, null))
    }
}
