package dev.silage.app.detail

import org.siloserver.silo.catalog.filter.CatalogFacet
import org.siloserver.silo.network.apiv2.CatalogItemCollection
import kotlin.test.Test
import kotlin.test.assertEquals

class AlsoInLinksTest {
    @Test fun collectionsComeFirstThenStudiosThenNetworks() {
        val links = alsoInLinks(
            listOf(CatalogItemCollection("7", "library", "Popular Horror", itemCount = 1605),
                CatalogItemCollection("9", "user", "Mine", itemCount = 1)),
            studios = listOf("DC Studios"), networks = listOf("HBO"),
        )
        assertEquals(listOf("Popular Horror", "Mine", "DC Studios", "HBO"), links.map { it.label })
        assertEquals(listOf("1605 titles", "1 title", "Studio", "Network"), links.map { it.detail })
        assertEquals(AlsoInTarget.Facet(CatalogFacet.Network), links.last().target)
    }

    @Test fun dropsBlankAndRepeatedNamesAndCollections() {
        val c = CatalogItemCollection("7", "library", "Horror")
        val links = alsoInLinks(listOf(c, c), studios = listOf(" A24 ", "A24", ""), networks = emptyList())
        assertEquals(listOf("Horror", "A24"), links.map { it.label })
        assertEquals(links.size, links.map { it.key }.toSet().size)
    }

    @Test fun nothingToShow() {
        assertEquals(emptyList(), alsoInLinks(emptyList(), emptyList(), emptyList()))
    }
}
