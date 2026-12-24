// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.structureview.java

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.impl.java.JavaClassTreeElement
import com.intellij.ide.structureView.impl.java.JavaFileTreeElement
import com.intellij.ide.structureView.impl.java.PsiFieldTreeElement
import com.intellij.ide.structureView.impl.java.PsiMethodTreeElement
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiClassOwner
import com.intellij.psi.PsiField
import com.intellij.psi.PsiMethod
import dev.accioly.idea.plugins.groupbyannotation.annotations.JavaAnnotationExtractor
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationVariant
import dev.accioly.idea.plugins.groupbyannotation.settings.AnnotationGrouperSettings

/**
 * Java file tree element that installs annotation-aware class elements below it.
 */
internal class AnnotationAwareJavaFileTreeElement(
    psiClassOwner: PsiClassOwner,
) : JavaFileTreeElement(psiClassOwner) {
    override fun getChildrenBase(): Collection<StructureViewTreeElement> = buildList {
        for (child in super.getChildrenBase()) {
            if (child is JavaClassTreeElement) {
                val psiClass = child.element
                if (psiClass != null) {
                    add(AnnotationAwareJavaClassTreeElement(psiClass, child.isInherited))
                } else {
                    add(child)
                }
            } else {
                add(child)
            }
        }
    }
}

/**
 * Java class tree element that adds annotation variant nodes to its children when the
 * Annotations grouper is active.
 */
internal class AnnotationAwareJavaClassTreeElement(
    psiClass: PsiClass,
    inherited: Boolean,
) : JavaClassTreeElement(psiClass, inherited) {
    override fun getChildrenBase(): Collection<StructureViewTreeElement> {
        val psiClass = element ?: return super.getChildrenBase()
        return expandJavaChildren(super.getChildrenBase(), psiClass.project)
    }
}

/**
 * Expands Java structure view children to support grouping under every declared annotation.
 *
 * The smart tree reparents original tree element nodes into a single group wrapper, so the same
 * [PsiMethodTreeElement] or [PsiFieldTreeElement] cannot be returned by several groups: only the
 * group that reparented it last would keep the element. Therefore each additional considered
 * annotation gets its own variant tree element. These are distinct child nodes, so every
 * annotation group receives at least one node and remains visible; [AnnotationGrouper] uses
 * [AnnotationVariant.annotationIndex] to place each variant in the correct group.
 *
 * Nested classes are wrapped recursively, and node-provider children are routed through this
 * same function by [dev.accioly.idea.plugins.groupbyannotation.structureview.ExpandingNodeProvider].
 */
internal fun expandJavaChildren(
    children: Collection<StructureViewTreeElement>,
    project: Project,
): Collection<StructureViewTreeElement> {
    val active = AnnotationGrouper.isActive(project)
    val settings = AnnotationGrouperSettings.getInstance()
    return buildList {
        for (child in children) {
            when (child) {
                is JavaClassTreeElement -> {
                    val psiClass = child.element
                    if (psiClass != null) {
                        add(AnnotationAwareJavaClassTreeElement(psiClass, child.isInherited))
                    } else {
                        add(child)
                    }
                }

                is PsiMethodTreeElement -> {
                    add(child)
                    if (active) {
                        val annotations = settings.considered(JavaAnnotationExtractor.extract(child.method))
                        for (index in 1 until annotations.size) {
                            add(
                                AnnotationVariantJavaMethodTreeElement(
                                    method = child.method,
                                    inherited = child.isInherited,
                                    annotationIndex = index,
                                ),
                            )
                        }
                    }
                }

                is PsiFieldTreeElement -> {
                    add(child)
                    if (active) {
                        val annotations = settings.considered(JavaAnnotationExtractor.extract(child.field))
                        for (index in 1 until annotations.size) {
                            add(
                                AnnotationVariantJavaFieldTreeElement(
                                    field = child.field,
                                    inherited = child.isInherited,
                                    annotationIndex = index,
                                ),
                            )
                        }
                    }
                }

                else -> add(child)
            }
        }
    }
}

/**
 * A copy of a [PsiMethodTreeElement] representing an additional annotation of the same method.
 */
internal class AnnotationVariantJavaMethodTreeElement(
    method: PsiMethod,
    inherited: Boolean,
    override val annotationIndex: Int,
) : PsiMethodTreeElement(method, inherited), AnnotationVariant {
    // PsiTreeElementBase.equals compares only runtime class and PSI value, which would make all
    // variants equal. Include the index so sibling node deduplication keeps every variant.
    override fun equals(other: Any?): Boolean =
        other is AnnotationVariantJavaMethodTreeElement &&
            annotationIndex == other.annotationIndex &&
            super.equals(other)

    override fun hashCode(): Int = 31 * super.hashCode() + annotationIndex
}

/**
 * A copy of a [PsiFieldTreeElement] representing an additional annotation of the same field.
 */
internal class AnnotationVariantJavaFieldTreeElement(
    field: PsiField,
    inherited: Boolean,
    override val annotationIndex: Int,
) : PsiFieldTreeElement(field, inherited), AnnotationVariant {
    // PsiTreeElementBase.equals compares only runtime class and PSI value, which would make all
    // variants equal. Include the index so sibling node deduplication keeps every variant.
    override fun equals(other: Any?): Boolean =
        other is AnnotationVariantJavaFieldTreeElement &&
            annotationIndex == other.annotationIndex &&
            super.equals(other)

    override fun hashCode(): Int = 31 * super.hashCode() + annotationIndex
}
