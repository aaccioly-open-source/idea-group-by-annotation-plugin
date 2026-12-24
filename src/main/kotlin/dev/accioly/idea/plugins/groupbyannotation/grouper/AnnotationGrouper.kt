// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.grouper

import com.intellij.icons.AllIcons
import com.intellij.ide.structureView.StructureViewFactoryEx
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.AbstractTreeNode
import com.intellij.ide.util.treeView.smartTree.ActionPresentation
import com.intellij.ide.util.treeView.smartTree.ActionPresentationData
import com.intellij.ide.util.treeView.smartTree.Group
import com.intellij.ide.util.treeView.smartTree.Grouper
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiField
import com.intellij.psi.PsiMethod
import dev.accioly.idea.plugins.groupbyannotation.AnnotationGrouperBundle
import dev.accioly.idea.plugins.groupbyannotation.annotations.JavaAnnotationExtractor
import dev.accioly.idea.plugins.groupbyannotation.annotations.KotlinAnnotationExtractor
import dev.accioly.idea.plugins.groupbyannotation.settings.AnnotationGrouperSettings
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import javax.swing.Icon

/**
 * Structure View grouper that organizes methods, fields, properties, and constructor properties
 * into `@Annotation` groups.
 *
 * Members without a considered annotation are left ungrouped, so they stay directly under their
 * enclosing class, file, or supertype group alongside the annotation groups. Which annotations are
 * considered is controlled by [AnnotationGrouperSettings].
 *
 * A member with multiple annotations must appear in multiple groups. Since IntelliJ's smart tree
 * allows a tree element in only one group, the language-specific tree elements create one
 * [AnnotationVariant] per considered annotation and this grouper selects the annotation matching
 * each variant's [AnnotationVariant.annotationIndex]. See
 * [dev.accioly.idea.plugins.groupbyannotation.structureview.java.expandJavaChildren] and
 * [dev.accioly.idea.plugins.groupbyannotation.structureview.kotlin.expandKotlinChildren].
 */
class AnnotationGrouper : Grouper {
    override fun group(
        parent: AbstractTreeNode<*>,
        children: Collection<TreeElement>,
    ): Collection<Group> {
        // The smart tree applies every grouper recursively to newly created group nodes. Skip
        // grouping inside our own groups so annotations are never nested inside annotations.
        if (isInsideAnnotationGroup(parent)) return emptyList()
        return groupByAnnotation(children)
    }

    override fun getPresentation(): ActionPresentation =
        ActionPresentationData(
            AnnotationGrouperBundle.message("grouper.action.text"),
            AnnotationGrouperBundle.message("grouper.action.description"),
            AllIcons.Nodes.Annotationtype,
        )

    override fun getName(): String = ID

    private fun isInsideAnnotationGroup(node: AbstractTreeNode<*>?): Boolean {
        var current = node
        while (current != null) {
            if (current.value is AnnotationGroup) return true
            current = current.parent
        }
        return false
    }

    companion object {
        const val ID: String = "SHOW_ANNOTATIONS"

        /**
         * Structure View stores toggled actions per project. Tree wrappers consult this to add
         * annotation variants only while the Annotations grouper is actually enabled.
         */
        internal fun isActive(project: Project): Boolean =
            StructureViewFactoryEx.getInstanceEx(project).isActionActive(ID)

        /**
         * Groups existing member tree elements (or their [AnnotationVariant] copies) into
         * annotation groups. Exposed internally so [AnnotationAwareSuperTypesGrouper] can apply
         * the same grouping inside supertype groups without creating a nested smart-tree pass that
         * would deduplicate same-PSI sibling nodes.
         *
         * Elements without a considered annotation are skipped so the smart tree leaves them
         * ungrouped at the current level.
         */
        internal fun groupByAnnotation(children: Collection<TreeElement>): Collection<Group> {
            val groups = LinkedHashMap<AnnotationGroupKey, MutableList<TreeElement>>()
            for (child in children) {
                val key = groupKeyFor(child) ?: continue
                groups.getOrPut(key) { mutableListOf() }.add(child)
            }
            return groups.map { (key, elements) -> AnnotationGroup(key, elements) }
        }

        /**
         * Resolves the annotation category for a member tree element (or an
         * [AnnotationVariant] copy of it). Returns null for unsupported elements and for members
         * without a considered annotation.
         */
        private fun groupKeyFor(element: TreeElement): AnnotationGroupKey? {
            val psiElement = (element as? StructureViewTreeElement)?.value as? PsiElement ?: return null
            val annotations = when (psiElement) {
                is PsiMethod -> JavaAnnotationExtractor.extract(psiElement)
                is PsiField -> JavaAnnotationExtractor.extract(psiElement)
                is KtNamedFunction -> KotlinAnnotationExtractor.extract(psiElement)
                is KtProperty -> KotlinAnnotationExtractor.extract(psiElement)
                is KtParameter -> KotlinAnnotationExtractor.extract(psiElement)
                // Classes, objects, and other non-member elements stay ungrouped.
                else -> return null
            }

            val settings = AnnotationGrouperSettings.getInstance()
            val considered = settings.considered(annotations)

            // Tree wrappers create one element per considered annotation; the original element
            // is variant 0, and each extra variant carries the index of the annotation it
            // represents.
            val index = (element as? AnnotationVariant)?.annotationIndex ?: 0
            val annotation = considered.getOrNull(index) ?: return null
            return AnnotationGroupKey(annotation.qualifiedName, annotation.shortName)
        }
    }
}

/** Smart-tree group that represents one annotation category. */
internal class AnnotationGroup(
    private val key: AnnotationGroupKey,
    private val elements: Collection<TreeElement>,
) : Group {
    override fun getPresentation(): ItemPresentation = AnnotationGroupPresentation(key)

    override fun getChildren(): Collection<TreeElement> = elements

    override fun equals(other: Any?): Boolean =
        other is AnnotationGroup && key == other.key

    override fun hashCode(): Int = key.hashCode()

    override fun toString(): String =
        AnnotationGrouperBundle.message("grouper.group.annotation", key.shortName)
}

/** Key identifying an annotation group. */
internal data class AnnotationGroupKey(
    val qualifiedName: String,
    val shortName: String,
)

/** Shared presentation for annotation groups. */
internal class AnnotationGroupPresentation(
    private val key: AnnotationGroupKey,
) : ItemPresentation {
    override fun getPresentableText(): String =
        AnnotationGrouperBundle.message("grouper.group.annotation", key.shortName)

    override fun getLocationString(): String? =
        key.qualifiedName.takeIf { it != key.shortName }

    override fun getIcon(unused: Boolean): Icon = AllIcons.Nodes.Annotationtype
}
