package app.template.patches.bankwir

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.document
import org.w3c.dom.Element

private const val ORIGINAL_PACKAGE = "ch.wir.ebanking"
private const val TEST_PACKAGE = "ch.wir.ebanking.morphetest"

@Suppress("unused")
val renameAppPatch = patch(
    name = "Rename Bank WIR for testing",
    description = "Changes the package to ch.wir.ebanking.morphetest and the label to Bank WIR Test for a separate installation.",
    default = false,
) {
    compatibleWith(Compatibility(
        name = "Bank WIR",
        packageName = ORIGINAL_PACKAGE,
        targets = listOf(AppTarget(version = "1.25.0")),
    ))

    execute {
        document("AndroidManifest.xml").use { manifest ->
            val root = manifest.documentElement
            check(root.getAttribute("package") == ORIGINAL_PACKAGE) { "Unexpected source package" }
            // Providers and signature permissions must not collide with the original installation.
            val elements = manifest.getElementsByTagName("*")
            for (index in 0 until elements.length) {
                val attributes = elements.item(index).attributes
                for (attributeIndex in 0 until attributes.length) {
                    val attribute = attributes.item(attributeIndex)
                    val value = attribute.nodeValue
                    if (value.startsWith("$ORIGINAL_PACKAGE.")) {
                        attribute.nodeValue = TEST_PACKAGE + value.removePrefix(ORIGINAL_PACKAGE)
                    }
                }
            }
            root.setAttribute("package", TEST_PACKAGE)
            (manifest.getElementsByTagName("application").item(0) as Element)
                .setAttribute("android:label", "Bank WIR Test")
        }
    }
}
