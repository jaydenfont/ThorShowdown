package com.example.thorshowdown.ui

import com.example.thorshowdown.R
import com.example.thorshowdown.data.local.StorageOperation
import com.example.thorshowdown.data.local.StoreKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The words the player reads for each storage problem, from the case to the text in `strings.xml`. */
class StorageNoticeTextTest {
    @Test
    fun StorageNotice_EachProblem_ShowsItsOwnText() {
        val expected =
            mapOf(
                (StoreKind.Login to StorageOperation.Reset) to "Your saved login was damaged and had to be reset. Log in again.",
                (StoreKind.Formats to StorageOperation.Reset) to "Your recent formats were damaged and had to be reset.",
                (StoreKind.Teams to StorageOperation.Reset) to
                    "Your saved teams were damaged and had to be reset. You'll need to import them again.",
                (StoreKind.Login to StorageOperation.Save) to
                    "Your login couldn't be saved on this device. You'll need to type it again next time.",
                (StoreKind.Login to StorageOperation.Read) to "Your saved login couldn't be read. Log in again.",
                (StoreKind.Login to StorageOperation.Delete) to "Your saved login couldn't be removed from this device.",
                (StoreKind.Formats to StorageOperation.Save) to
                    "Your format choice couldn't be saved. It's kept until you close the app.",
                (StoreKind.Teams to StorageOperation.Save) to "Your team changes couldn't be saved. They're kept until you close the app.",
                (StoreKind.Teams to StorageOperation.Read) to
                    "Your saved teams couldn't be read. Restart the app to try again; team changes won't be saved until then.",
            )

        val shown = expected.keys.associateWith { (store, operation) -> textOfResource(storageTextOf(store, operation)) }

        assertEquals(expected, shown)
    }

    /** Resources can't be loaded on the JVM, so this looks up the resource's name, then its text in the source file. */
    private fun textOfResource(id: Int): String {
        val name =
            R.string::class.java.fields
                .single { it.getInt(null) == id }
                .name
        val strings =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(File(STRINGS_FILE))
                .getElementsByTagName("string")
        val text = (0 until strings.length).map(strings::item).single { it.attributes.getNamedItem("name").nodeValue == name }.textContent
        return text.replace("\\'", "'")
    }

    private companion object {
        /** Unit tests run in the module's folder. */
        const val STRINGS_FILE = "src/main/res/values/strings.xml"
    }
}
