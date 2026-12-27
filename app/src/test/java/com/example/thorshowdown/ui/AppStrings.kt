package com.example.thorshowdown.ui

import com.example.thorshowdown.R
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's own string resources, read from the source tree, for tests that run without Android. */
object AppStrings {
    private const val STRINGS_FILE = "src/main/res/values/strings.xml"
    private const val STRING_TAG = "string"
    private const val NAME = "name"

    private val texts: Map<String, String> by lazy {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(STRINGS_FILE))
        val nodes = document.getElementsByTagName(STRING_TAG)
        (0 until nodes.length).map { nodes.item(it) as Element }.associate { it.getAttribute(NAME) to it.textContent }
    }

    private val names: Map<Int, String> by lazy { R.string::class.java.fields.associate { it.getInt(null) to it.name } }

    /** What `stringResource(id, *arguments)` gives. Android's own escapes (`\'`) are left as written. */
    fun format(
        id: Int,
        vararg arguments: Any,
    ): String = texts.getValue(names.getValue(id)).format(*arguments)
}
