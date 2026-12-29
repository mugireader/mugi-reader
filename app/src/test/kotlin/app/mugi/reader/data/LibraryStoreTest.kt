package app.mugi.reader.data

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LibraryStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val file by lazy { File(tmp.root, "library.json") }

    @Test fun `FR-01 positions survive a restart`() {
        LibraryStore(file).upsert("v1") { it.copy(positionSec = 1200.0, durationSec = 2700.0) }
        assertEquals(1200.0, LibraryStore(file).record("v1")!!.positionSec, 0.0)
    }

    @Test fun `FR-01 a damaged library file is set aside, not overwritten`() {
        LibraryStore(file).upsert("v1") { it.copy(positionSec = 1200.0, durationSec = 2700.0) }
        val damaged = file.readText().dropLast(5)
        file.writeText(damaged)
        LibraryStore(file).addFolder("f")
        assertEquals(damaged, File(tmp.root, "library.json.damaged").readText())
        assertEquals(listOf("f"), LibraryStore(file).state.value.folders)
    }

    @Test fun `FR-01 a first start leaves nothing set aside`() {
        LibraryStore(file).addFolder("f")
        assertEquals(listOf("library.json"), tmp.root.list()!!.toList())
    }
}
