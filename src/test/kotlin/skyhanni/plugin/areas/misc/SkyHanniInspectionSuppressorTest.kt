package skyhanni.plugin.areas.misc

import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import skyhanni.plugin.SkyHanniStub
import skyhanni.plugin.SkyHanniTestCase

class SkyHanniInspectionSuppressorTest : SkyHanniTestCase() {

    fun testSuppressorHidesUnusedOnModuleAndHandler() {
        addStubs(SkyHanniStub.EVENT, SkyHanniStub.MODULE)
        val file = myFixture.configureByText(
            "Test.kt",
            """
            package at.hannibal2.skyhanni.features
            import at.hannibal2.skyhanni.api.event.HandleEvent
            import at.hannibal2.skyhanni.skyhannimodule.SkyHanniModule
            @SkyHanniModule
            object Feature {
                @HandleEvent
                private fun onTick() {}
                private fun helper() {}
            }
            """.trimIndent(),
        ) as KtFile
        val module = file.declarations.filterIsInstance<KtObjectDeclaration>().single()
        val functions = module.declarations.filterIsInstance<KtNamedFunction>()
        val suppressor = SkyHanniInspectionSuppressor()
        assertTrue(suppressor.isSuppressedFor(module, "unused"))
        assertTrue(suppressor.isSuppressedFor(functions.first { it.name == "onTick" }, "unused"))
        assertFalse(suppressor.isSuppressedFor(functions.first { it.name == "helper" }, "unused"))
    }
}
