package dev.silage.app.home

import org.siloserver.silo.model.section.SectionCollectionCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class CollectionRowCardsTest {
    @Test fun aCollectionBecomesAPosterCardThatKnowsWhichCollectionItIs() {
        val c = SectionCollectionCard(id = "7", source = "library", title = "Harry Potter", posterUrl = "", itemCount = 8,
            backdropUrl = "https://x/b.jpg", libraryId = "2")
        val card = c.toCard()
        assertEquals("collection:library:7", card.id)
        assertEquals("8 titles", card.caption)
        assertNull(card.imageUrl, "a blank poster shows the placeholder")
        assertEquals("https://x/b.jpg", card.backdropUrl)
        assertFalse(card.landscape)
        assertEquals(card.id, collectionCardId(c))
    }

    @Test fun personalCollectionsSaySo() {
        assertEquals("Your collection", SectionCollectionCard(id = "7", source = "user", title = "Mine", itemCount = 1).toCard().metaLine)
        assertEquals("1 title", SectionCollectionCard(id = "7", source = "user", title = "Mine", itemCount = 1).toCard().caption)
    }
}
