package app.mugi.reader.dict

import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryOrderTest {
    private fun dict(title: String, terms: Long = 1) = InstalledDictionary(title, title, terms, 0, 0, 0)

    @Test fun `FR-08 updating a dictionary keeps its place`() {
        val got = withImported(listOf(dict("A"), dict("B"), dict("C")), dict("A", terms = 2))
        assertEquals(listOf("A" to 2L, "B" to 1L, "C" to 1L), got.map { it.title to it.terms })
    }

    @Test fun `FR-08 a new dictionary goes last`() {
        assertEquals(listOf("A", "B"), withImported(listOf(dict("A")), dict("B")).map { it.title })
    }
}
