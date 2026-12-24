// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.structureview

import com.intellij.ide.util.treeView.smartTree.ActionPresentation
import com.intellij.ide.util.treeView.smartTree.NodeProvider
import com.intellij.ide.util.treeView.smartTree.TreeElement

/**
 * Decorates a [NodeProvider] so members it contributes receive the same annotation-variant
 * expansion as regular tree children.
 *
 * Node providers add extra members (for example inherited methods) after a tree element's direct
 * children are built. Wrapping them here ensures those members also get variant nodes for
 * multi-annotation members. The action name, presentation and dumb-aware flag are delegated
 * unchanged so the wrapper is enabled or disabled exactly like the original provider.
 */
internal class ExpandingNodeProvider(
    private val delegate: NodeProvider<*>,
    private val expand: (Collection<TreeElement>) -> Collection<TreeElement>,
) : NodeProvider<TreeElement> {
    override fun provideNodes(treeElement: TreeElement): Collection<TreeElement> =
        expand(delegate.provideNodes(treeElement))

    override fun getPresentation(): ActionPresentation = delegate.presentation

    override fun getName(): String = delegate.name
}
