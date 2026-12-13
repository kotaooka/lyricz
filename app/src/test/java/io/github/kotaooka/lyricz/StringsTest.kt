package io.github.kotaooka.lyricz

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringsTest {
    private fun keys(path: String): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it).attributes }
            .filter { it.getNamedItem("translatable")?.nodeValue != "false" }
            .map { it.getNamedItem("name").nodeValue }
            .toSet()
    }

    @Test
    fun `英語と日本語の文言が同じ項目をそろえている`() {
        assertEquals(keys("src/main/res/values/strings.xml"), keys("src/main/res/values-ja/strings.xml"))
    }
}
