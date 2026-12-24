// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.grouper

import com.intellij.ide.structureView.impl.java.SuperTypeGroup
import com.intellij.ide.structureView.impl.java.SuperTypesGrouper
import com.intellij.ide.util.treeView.AbstractTreeNode
import com.intellij.ide.util.treeView.smartTree.ActionPresentation
import com.intellij.ide.util.treeView.smartTree.Group
import com.intellij.ide.util.treeView.smartTree.Grouper
import com.intellij.ide.util.treeView.smartTree.TreeElement

/**
 * Decorates the bundled [SuperTypesGrouper] so annotation groups can live inside supertype
 * ("Methods by Defining Type") groups while preserving multi-annotation member variants.
 *
 * At the class level this delegates to the bundled grouper for supertype groups, then groups the
 * remaining (non-overriding) members by annotation in the same grouper pass. Doing that in one
 * pass matters: the smart tree rebuilds its child list after each grouper and its node wrappers
 * compare equal by underlying PSI, so annotation variant siblings must be moved into annotation
 * groups before the next grouper runs or all but one variant would be deduplicated.
 *
 * When the supertype grouper is applied recursively inside a [SuperTypeGroup], the smart tree
 * would similarly collapse sibling variant nodes if the grouper simply returned no groups.
 * Instead, while the Annotations grouper is active, this grouper performs annotation grouping
 * directly inside the supertype group by returning groups whose children are the existing variant
 * nodes. That yields the desired hierarchy: supertype group → annotation group → member.
 */
internal class AnnotationAwareSuperTypesGrouper(
    private val delegate: SuperTypesGrouper,
) : Grouper {
    override fun group(
        parent: AbstractTreeNode<*>,
        children: Collection<TreeElement>,
    ): Collection<Group> {
        // Annotation groups already exist (or we are nested under one): do not group again.
        if (isInsideAnnotationGroup(parent)) return emptyList()

        // Inside one of our supertype groups, split its children by annotation. Returning groups
        // with existing child nodes avoids the extra pass that would deduplicate same-PSI variants.
        // Unannotated members stay directly under the supertype group.
        if (isInsideSuperTypeGroup(parent)) {
            return if (AnnotationGrouper.isActive(parent.project)) {
                AnnotationGrouper.groupByAnnotation(children)
            } else {
                emptyList()
            }
        }

        val superTypeGroups = delegate.group(parent, children)
        if (!AnnotationGrouper.isActive(parent.project)) return superTypeGroups

        val superTypeMembers = superTypeGroups.flatMapTo(HashSet()) { it.children }
        val remaining = children.filterNot { it in superTypeMembers }
        if (remaining.isEmpty()) return superTypeGroups

        return buildList {
            addAll(superTypeGroups)
            addAll(AnnotationGrouper.groupByAnnotation(remaining))
        }
    }

    override fun getPresentation(): ActionPresentation = delegate.presentation

    override fun getName(): String = delegate.name

    private fun isInsideAnnotationGroup(node: AbstractTreeNode<*>?): Boolean {
        var current = node
        while (current != null) {
            if (current.value is AnnotationGroup) return true
            current = current.parent
        }
        return false
    }

    private fun isInsideSuperTypeGroup(node: AbstractTreeNode<*>?): Boolean {
        var current = node
        while (current != null) {
            if (current.value is SuperTypeGroup) return true
            current = current.parent
        }
        return false
    }
}
