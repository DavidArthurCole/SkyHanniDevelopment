package skyhanni.plugin.areas.config

import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.ElementManipulators
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.PsiReferenceContributor
import com.intellij.psi.PsiReferenceProvider
import com.intellij.psi.PsiReferenceRegistrar
import com.intellij.util.ProcessingContext
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.KtValueArgument
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType
import skyhanni.plugin.api.SkyHanniIds
import skyhanni.plugin.api.annotation
import skyhanni.plugin.api.classArguments
import skyhanni.plugin.api.constantText
import skyhanni.plugin.api.findKtClass
import skyhanni.plugin.api.resolvesTo

class ConfigLinkReferenceContributor : PsiReferenceContributor() {
    override fun registerReferenceProviders(registrar: PsiReferenceRegistrar) {
        registrar.registerReferenceProvider(
            PlatformPatterns.psiElement(KtStringTemplateExpression::class.java),
            ConfigLinkReferenceProvider(),
        )
    }
}

private class ConfigLinkReferenceProvider : PsiReferenceProvider() {
    override fun getReferencesByElement(element: PsiElement, context: ProcessingContext): Array<PsiReference> {
        val template = element as? KtStringTemplateExpression ?: return PsiReference.EMPTY_ARRAY
        val argument = template.parent as? KtValueArgument ?: return PsiReference.EMPTY_ARRAY
        if (argument.getArgumentName()?.asName?.asString() != "field") return PsiReference.EMPTY_ARRAY
        val entry = argument.getStrictParentOfType<KtAnnotationEntry>() ?: return PsiReference.EMPTY_ARRAY
        if (!analyze(entry) { resolvesTo(entry, SkyHanniIds.CONFIG_LINK) }) return PsiReference.EMPTY_ARRAY
        return arrayOf(ConfigLinkFieldReference(template, entry))
    }
}

private class ConfigLinkFieldReference(
    element: KtStringTemplateExpression,
    private val entry: KtAnnotationEntry,
) : PsiReferenceBase<KtStringTemplateExpression>(element, ElementManipulators.getValueTextRange(element), true) {

    override fun resolve(): PsiElement? {
        val name = element.constantText()?.takeIf { it.isNotEmpty() } ?: return null
        return ownerProperties().firstOrNull { it.name == name }
    }

    override fun getVariants(): Array<Any> = ownerProperties()
        .mapNotNull { property -> property.name?.let { LookupElementBuilder.create(property, it) } }
        .toTypedArray()

    private fun ownerProperties(): List<KtProperty> {
        val owner = ownerClass() ?: return emptyList()
        return owner.declarations.filterIsInstance<KtProperty>()
    }

    private fun ownerClass(): KtClassOrObject? {
        val declaration = entry.getStrictParentOfType<KtDeclaration>() ?: return null
        val ownerId = analyze(declaration) {
            annotation(declaration, SkyHanniIds.CONFIG_LINK)?.classArguments("owner")?.firstOrNull()
        }
        return ownerId?.findKtClass(element.project)
    }
}
