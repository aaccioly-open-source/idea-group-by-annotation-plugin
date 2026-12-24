// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation

import com.intellij.ide.projectView.PresentationData
import com.intellij.ide.structureView.StructureViewFactoryEx
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.AbstractTreeNode
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.psi.PsiField
import com.intellij.psi.PsiMethod
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper
import dev.accioly.idea.plugins.groupbyannotation.settings.AnnotationGrouperSettings
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty

/**
 * Shared fixture for tests that exercise annotation grouping.
 *
 * Resets persisted settings and ensures the Annotations grouper is marked active for Structure
 * View tree elements, since tree wrappers only create annotation variants while it is active.
 */
abstract class AnnotationGrouperTestBase : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        resetSettings()
        setAnnotationGrouperActive(true)
    }

    override fun tearDown() {
        try {
            resetSettings()
            setAnnotationGrouperActive(false)
        } finally {
            super.tearDown()
        }
    }

    protected fun setAnnotationGrouperActive(active: Boolean) {
        StructureViewFactoryEx.getInstanceEx(project).setActiveAction(AnnotationGrouper.ID, active)
    }

    protected fun resetSettings() {
        configureSettings(onlyListed = false, annotations = emptyList())
    }

    protected fun configureSettings(
        onlyListed: Boolean,
        annotations: List<String>,
        excludeDefaultAnnotations: Boolean = false,
    ) {
        AnnotationGrouperSettings.getInstance().loadState(
            AnnotationGrouperSettings.State().apply {
                this.onlyListed = onlyListed
                this.annotations.addAll(annotations)
                this.excludeDefaultAnnotations = excludeDefaultAnnotations
            },
        )
    }

    protected fun dummyParent(): AbstractTreeNode<Any> =
        object : AbstractTreeNode<Any>(project, Any()) {
            override fun getChildren(): Collection<AbstractTreeNode<*>> = emptyList()

            override fun update(presentation: PresentationData) = Unit
        }

    protected fun TreeElement.memberName(): String =
        when (val value = (this as StructureViewTreeElement).value) {
            is PsiMethod -> value.name
            is PsiField -> value.name
            is KtNamedFunction -> value.name.orEmpty()
            is KtProperty -> value.name.orEmpty()
            is KtParameter -> value.name.orEmpty()
            else -> error("Unexpected tree element: $value")
        }
}
