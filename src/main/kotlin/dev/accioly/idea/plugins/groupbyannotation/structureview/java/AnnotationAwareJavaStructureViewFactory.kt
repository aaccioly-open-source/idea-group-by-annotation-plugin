// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.structureview.java

import com.intellij.ide.structureView.StructureViewBuilder
import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.structureView.impl.java.JavaFileTreeModel
import com.intellij.ide.structureView.impl.java.PropertiesGrouper
import com.intellij.ide.structureView.impl.java.SuperTypesGrouper
import com.intellij.ide.util.treeView.smartTree.Grouper
import com.intellij.ide.util.treeView.smartTree.NodeProvider
import com.intellij.lang.PsiStructureViewFactory
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiJavaFile
import com.intellij.util.ArrayUtil
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationAwareSuperTypesGrouper
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper
import dev.accioly.idea.plugins.groupbyannotation.structureview.ExpandingNodeProvider

/**
 * Java [PsiStructureViewFactory] that adds [AnnotationGrouper] to the standard Java Structure
 * View model.
 *
 * Registered with `order="first"` so it replaces the bundled Java factory. In addition to the
 * grouper, it installs annotation-aware tree elements and wraps node providers so members with
 * multiple annotations receive one variant node per annotation.
 */
class AnnotationAwareJavaStructureViewFactory : PsiStructureViewFactory {
    override fun getStructureViewBuilder(psiFile: PsiFile): StructureViewBuilder? {
        val javaFile = psiFile as? PsiJavaFile ?: return null
        return object : TreeBasedStructureViewBuilder() {
            override fun createStructureViewModel(editor: Editor?): StructureViewModel {
                return object : JavaFileTreeModel(javaFile, editor) {
                    override fun getRoot(): StructureViewTreeElement =
                        AnnotationAwareJavaFileTreeElement(javaFile)

                    override fun getGroupers(): Array<Grouper> {
                        // Keep SuperTypesGrouper first, but wrap it so members it groups are
                        // pre-split into annotation category nodes. This preserves multi-annotation
                        // variants inside supertype groups.
                        val groupers = super.getGroupers().map { grouper ->
                            if (grouper is SuperTypesGrouper) {
                                AnnotationAwareSuperTypesGrouper(grouper)
                            } else {
                                grouper
                            }
                        }

                        // Insert before PropertiesGrouper so property grouping runs inside each
                        // annotation group and properties appear nested under their annotation.
                        val propertiesIndex = groupers.indexOfFirst { it is PropertiesGrouper }
                        val annotationGrouper = AnnotationGrouper()
                        val grouperArray = groupers.toTypedArray()
                        return if (propertiesIndex >= 0) {
                            ArrayUtil.insert(grouperArray, propertiesIndex, annotationGrouper)
                        } else {
                            ArrayUtil.append(grouperArray, annotationGrouper)
                        }
                    }

                    override fun getNodeProviders(): Collection<NodeProvider<*>> =
                        super.getNodeProviders().map { provider ->
                            // Node providers contribute inherited/extra members; wrap them so
                            // those members also receive annotation variants when grouping is active.
                            ExpandingNodeProvider(provider) { children ->
                                expandJavaChildren(
                                    children.filterIsInstance<StructureViewTreeElement>(),
                                    javaFile.project,
                                )
                            }
                        }
                }
            }

            // Matches the standard Java Structure View, which hides the file root node.
            override fun isRootNodeShown(): Boolean = false
        }
    }
}
