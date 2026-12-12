package com.example

import com.example.data.model.DocType
import com.example.data.model.DocumentRecord
import com.example.data.model.PersonalCard
import com.example.widget.SarToBdtRateFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testDocTypeDefinitions() {
        assertEquals("ekama", DocType.EKAMA.id)
        assertEquals("driving_licence", DocType.DRIVING_LICENCE.id)
        assertEquals("home_id", DocType.HOME_ID.id)
        assertEquals("passport", DocType.PASSPORT.id)

        assertEquals(DocType.EKAMA, DocType.fromId("ekama"))
        assertEquals(DocType.DRIVING_LICENCE, DocType.fromId("driving_licence"))
    }

    @Test
    fun testDocumentRecordCompletionStatus() {
        val emptyDoc = DocumentRecord(
            id = "ekama",
            docType = DocType.EKAMA,
            title = "My Ekama (ID)"
        )
        assertFalse(emptyDoc.isComplete)
        assertFalse(emptyDoc.hasAnyImage)
        assertEquals("Not Added", emptyDoc.statusText)

        val frontOnly = emptyDoc.copy(frontImagePath = "/data/user/0/app/files/doc_front.jpg")
        assertFalse(frontOnly.isComplete)
        assertTrue(frontOnly.hasAnyImage)
        assertEquals("Front Side Added", frontOnly.statusText)

        val completeDoc = frontOnly.copy(backImagePath = "/data/user/0/app/files/doc_back.jpg")
        assertTrue(completeDoc.isComplete)
        assertTrue(completeDoc.hasAnyImage)
        assertEquals("Front & Back Added", completeDoc.statusText)
    }

    @Test
    fun testPersonalCardStatus() {
        val card = PersonalCard(
            id = "card_1",
            slotIndex = 0,
            title = "Gym Card",
            cardNumber = "GYM-123",
            frontImagePath = "/path/front.jpg",
            backImagePath = "/path/back.jpg"
        )
        assertTrue(card.isComplete)
        assertEquals("Both Sides Added", card.statusText)
    }

    @Test
    fun testUnlimitedPersonalCardsSlotIndices() {
        val cards = (0 until 15).map { index ->
            PersonalCard(
                id = "card_$index",
                slotIndex = index,
                title = "Card $index",
                cardNumber = "NUM-$index"
            )
        }
        assertEquals(15, cards.size)
        assertEquals(14, cards.last().slotIndex)
    }

    @Test
    fun testSarToBdtStrictFormatting() {
        assertEquals("BDT:33.00 TK", SarToBdtRateFetcher.formatRateText(33.0))
        assertEquals("BDT:32.46 TK", SarToBdtRateFetcher.formatRateText(32.456))
        assertEquals("BDT:--.-- TK", SarToBdtRateFetcher.formatRateText(null))
    }

    @Test
    fun testGoogleFinanceHtmlParsing() {
        val sampleHtml = """<div data-source="SAR" data-target="BDT" data-last-price="32.6815" data-last-normal-market-timestamp="1700000000"></div>"""
        val parsed = SarToBdtRateFetcher.parseGoogleFinanceHtml(sampleHtml)
        assertEquals(32.6815, parsed!!, 0.0001)

        val divHtml = """<div class="YMlKec fxKbKc">32.75</div>"""
        val divParsed = SarToBdtRateFetcher.parseGoogleFinanceHtml(divHtml)
        assertEquals(32.75, divParsed!!, 0.0001)

        val invalidHtml = """<div data-last-price="0.01"></div>"""
        assertNull(SarToBdtRateFetcher.parseGoogleFinanceHtml(invalidHtml))
    }
}
