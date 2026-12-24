// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.structureview.kotlin

import com.intellij.ide.structureView.StructureViewBuilder
import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.util.treeView.smartTree.Grouper
import com.intellij.ide.util.treeView.smartTree.NodeProvider
import com.intellij.lang.PsiStructureViewFactory
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiFile
import com.intellij.util.ArrayUtil
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper
import dev.accioly.idea.plugins.groupbyannotation.structureview.ExpandingNodeProvider
import org.jetbrains.kotlin.idea.k2.codeinsight.structureView.KotlinFirInheritedMembersNodeProvider
import org.jetbrains.kotlin.idea.k2.codeinsight.structureView.KotlinFirStructureViewElement
import org.jetbrains.kotlin.idea.structureView.KotlinStructureViewModel
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtTypeAlias

/**
 * Kotlin [PsiStructureViewFactory] that mirrors the bundled Kotlin FIR Structure View while
 * adding [AnnotationGrouper].
 *
 * Registered with `order="first"` so it replaces the Kotlin plugin's factory. The factory
 * reuses the public Kotlin Structure View model/element APIs and reimplements the single-class
 * file check locally instead of depending on the internal `KotlinSingleClassFileAnalyzer`.
 */
class AnnotationAwareKotlinStructureViewFactory : PsiStructureViewFactory {
    override fun getStructureViewBuilder(psiFile: PsiFile): StructureViewBuilder? {
        val ktFile = psiFile as? KtFile ?: return null
        return object : TreeBasedStructureViewBuilder() {
            override fun createStructureViewModel(editor: Editor?): StructureViewModel {
                val rootElement = AnnotationAwareKotlinTreeElement(
                    KotlinFirStructureViewElement(ktFile, ktFile, false),
                    annotationIndex = 0,
                )
                return object : KotlinStructureViewModel(ktFile, editor, rootElement) {
                    override fun getGroupers(): Array<Grouper> =
                        ArrayUtil.append(super.getGroupers(), AnnotationGrouper())

                    override fun getNodeProviders(): Collection<NodeProvider<*>> =
                        NODE_PROVIDERS.map { provider ->
                            // Wrap Kotlin's inherited-members provider so members it contributes
                            // also receive annotation variants when grouping is active.
                            ExpandingNodeProvider(provider) { children ->
                                expandKotlinChildren(children, ktFile.project)
                            }
                        }
                }
            }

            // Matches the bundled Kotlin Structure View: hide the file root for single-class files.
            override fun isRootNodeShown(): Boolean = !ktFile.isSingleClassFile()
        }
    }
}

// Kept outside the extension class: extension implementations may only hold constants/logger in
// companion objects.
private val NODE_PROVIDERS: Collection<NodeProvider<*>> =
    listOf(KotlinFirInheritedMembersNodeProvider())

private fun KtFile.isSingleClassFile(): Boolean = singleClassOrNull() != null

/**
 * Mirrors Kotlin's single-class-file detection: the file must be in project or library roots and
 * contain exactly one non-private, non-typealias declaration, which must be a class/object whose
 * name matches the file name. Kotlin's own analyzer for this is internal, so it is replicated
 * here with public PSI APIs.
 */
private fun KtFile.singleClassOrNull(): KtClassOrObject? {
    val virtualFile = virtualFile ?: return null
    val fileIndex = ProjectRootManager.getInstance(project).fileIndex
    if (!fileIndex.isInSourceContent(virtualFile) &&
        !fileIndex.isInLibraryClasses(virtualFile) &&
        !fileIndex.isInLibrarySource(virtualFile)
    ) {
        return null
    }

    var single: KtDeclaration? = null
    for (declaration in declarations) {
        if (declaration.hasModifier(KtTokens.PRIVATE_KEYWORD) || declaration is KtTypeAlias) continue
        if (single != null) return null
        single = declaration
    }

    val classOrObject = single as? KtClassOrObject ?: return null
    return classOrObject.takeIf { StringUtil.getPackageName(name) == it.name }
}
