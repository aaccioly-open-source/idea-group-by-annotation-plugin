// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.structureview.kotlin

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Queryable
import com.intellij.psi.NavigatablePsiElement
import dev.accioly.idea.plugins.groupbyannotation.annotations.GroupingAnnotation
import dev.accioly.idea.plugins.groupbyannotation.annotations.KotlinAnnotationExtractor
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationVariant
import dev.accioly.idea.plugins.groupbyannotation.settings.AnnotationGrouperSettings
import org.jetbrains.kotlin.idea.k2.codeinsight.structureView.KotlinFirStructureViewElement
import org.jetbrains.kotlin.idea.structureView.AbstractKotlinStructureViewElement
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty

/**
 * Kotlin Structure View tree element that delegates to [KotlinFirStructureViewElement] while
 * exposing each considered annotation of a function or property as a separate variant node.
 *
 * This is the Kotlin counterpart of the Java variant tree elements and exists for the same reason:
 * the smart tree allows a tree element in only one group, so members with multiple annotations
 * need distinct nodes per annotation. Delegating presentation, navigation, children and
 * Kotlin-specific interfaces keeps filtering and selection behaviour identical to the bundled
 * Kotlin element.
 */
internal class AnnotationAwareKotlinTreeElement(
    private val delegate: KotlinFirStructureViewElement,
    override val annotationIndex: Int,
) : StructureViewTreeElement, AbstractKotlinStructureViewElement, Queryable, AnnotationVariant {
    override fun getPresentation(): ItemPresentation = delegate.presentation

    override fun getChildren(): Array<TreeElement> {
        val value = delegate.value
        if (!AnnotationGrouper.isActive(value.project)) {
            // When grouping is off, preserve the original Kotlin tree exactly.
            return delegate.children.map { it as TreeElement }.toTypedArray()
        }
        return expandKotlinChildren(delegate.children.toList(), value.project).toTypedArray()
    }

    override fun getValue(): Any = delegate.value

    override fun navigate(requestFocus: Boolean) = delegate.navigate(requestFocus)

    override fun canNavigate(): Boolean = delegate.canNavigate()

    override fun canNavigateToSource(): Boolean = delegate.canNavigateToSource()

    override val accessLevel: Int?
        get() = (delegate as? AbstractKotlinStructureViewElement)?.accessLevel

    override val isPublic: Boolean
        get() = (delegate as? AbstractKotlinStructureViewElement)?.isPublic ?: true

    override val element: NavigatablePsiElement
        get() = delegate.value

    override fun putInfo(info: MutableMap<in String, in String>) {
        (delegate as? Queryable)?.putInfo(info)
    }

    // Include the variant index so sibling variants stay distinct while equivalent elements
    // remain equal across structure view rebuilds.
    override fun equals(other: Any?): Boolean =
        other is AnnotationAwareKotlinTreeElement &&
            annotationIndex == other.annotationIndex &&
            delegate == other.delegate

    override fun hashCode(): Int = 31 * delegate.hashCode() + annotationIndex
}

/**
 * Expands Kotlin structure view children to support grouping under every declared annotation.
 *
 * When the Annotations grouper is active, every [KotlinFirStructureViewElement] child is wrapped
 * in an [AnnotationAwareKotlinTreeElement]. Functions, properties, and constructor properties
 * with multiple considered annotations get one wrapper per annotation (variant 0 is the first
 * annotation, subsequent variants cover the rest), mirroring
 * [dev.accioly.idea.plugins.groupbyannotation.structureview.java.expandJavaChildren].
 */
internal fun expandKotlinChildren(
    children: Collection<TreeElement>,
    project: Project,
): List<TreeElement> {
    if (!AnnotationGrouper.isActive(project)) return children.toList()

    val settings = AnnotationGrouperSettings.getInstance()
    return buildList {
        for (child in children) {
            val delegate = child as? KotlinFirStructureViewElement
            if (delegate == null) {
                add(child)
                continue
            }
            val count = settings.considered(annotationsFor(delegate.value)).size
            add(AnnotationAwareKotlinTreeElement(delegate, 0))
            for (index in 1 until count) {
                add(AnnotationAwareKotlinTreeElement(delegate, index))
            }
        }
    }
}

/** Returns the annotations of supported Kotlin structure view members. */
private fun annotationsFor(value: NavigatablePsiElement): List<GroupingAnnotation> =
    when (value) {
        is KtNamedFunction -> KotlinAnnotationExtractor.extract(value)
        is KtProperty -> KotlinAnnotationExtractor.extract(value)
        is KtParameter -> KotlinAnnotationExtractor.extract(value)
        else -> emptyList()
    }
