package nl.arnoldkolkman.laadwacht

import java.io.File

object TestData {
    /** Unit tests draaien met de app-module als werkmap. */
    fun read(name: String): String {
        val candidates = listOf(File("../docs/$name"), File("docs/$name"))
        return candidates.first { it.exists() }.readText()
    }
}
