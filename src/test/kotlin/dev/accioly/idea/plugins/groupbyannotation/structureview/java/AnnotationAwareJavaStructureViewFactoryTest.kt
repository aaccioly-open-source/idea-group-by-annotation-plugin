// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.structureview.java

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.structureView.impl.java.PropertiesGrouper
import com.intellij.ide.structureView.newStructureView.StructureViewComponent
import com.intellij.ide.util.treeView.AbstractTreeNode
import com.intellij.ide.util.treeView.smartTree.Filter
import com.intellij.ide.util.treeView.smartTree.Group
import com.intellij.ide.util.treeView.smartTree.Grouper
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.ide.util.treeView.smartTree.TreeModel
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiJavaFile
import com.intellij.psi.PsiMethod
import dev.accioly.idea.plugins.groupbyannotation.AnnotationGrouperTestBase
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationAwareSuperTypesGrouper
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper

class AnnotationAwareJavaStructureViewFactoryTest : AnnotationGrouperTestBase() {
    fun testMethodsWithMultipleAnnotationsAreGroupedUnderAllAnnotations() {
        val file = myFixture.configureByText(
            "Test.java",
            """
            import org.junit.Test;

            class Test {
                @Test void testMethod() {}
                @Deprecated @Test void deprecatedTestMethod() {}
                void helper() {}
            }
            """.trimIndent(),
        ) as PsiJavaFile

        val groups = AnnotationGrouper().group(dummyParent(), javaClassElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Test", "@Deprecated"), groupsByText.keys)
        assertEquals(
            listOf("testMethod", "deprecatedTestMethod"),
            groupsByText.getValue("@Test").children.map { it.memberName() },
        )
        assertEquals(
            listOf("deprecatedTestMethod"),
            groupsByText.getValue("@Deprecated").children.map { it.memberName() },
        )
        assertTrue(groups.none { group -> group.children.any { it.memberName() == "helper" } })
    }

    fun testFieldsWithMultipleAnnotationsAreGroupedUnderAllAnnotations() {
        val file = myFixture.configureByText(
            "Test.java",
            """
            class Test {
                @Deprecated @SuppressWarnings("unused") String both;
                @Deprecated String deprecatedOnly;
                @SuppressWarnings("unused") String suppressedOnly;
                String plain;
            }
            """.trimIndent(),
        ) as PsiJavaFile

        val groups = AnnotationGrouper().group(dummyParent(), javaClassElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Deprecated", "@SuppressWarnings"), groupsByText.keys)
        assertEquals(
            listOf("both", "deprecatedOnly"),
            groupsByText.getValue("@Deprecated").children.map { it.memberName() },
        )
        assertEquals(
            listOf("both", "suppressedOnly"),
            groupsByText.getValue("@SuppressWarnings").children.map { it.memberName() },
        )
        assertTrue(groups.none { group -> group.children.any { it.memberName() == "plain" } })
    }

    fun testExcludedAnnotationIsNotUsedForGrouping() {
        configureSettings(onlyListed = false, annotations = listOf("Override"))
        val file = myFixture.configureByText(
            "Test.java",
            """
            import org.junit.Test;

            class Test {
                @Override void overridden() {}
                @Test @Override void testOverridden() {}
                @Test void testMethod() {}
            }
            """.trimIndent(),
        ) as PsiJavaFile

        val groups = AnnotationGrouper().group(dummyParent(), javaClassElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Test"), groupsByText.keys)
        assertEquals(
            listOf("testOverridden", "testMethod"),
            groupsByText.getValue("@Test").children.map { it.memberName() },
        )
        assertTrue(groups.none { group -> group.children.any { it.memberName() == "overridden" } })
    }

    fun testOnlyListedAnnotationsAreConsidered() {
        configureSettings(onlyListed = true, annotations = listOf("*Test"))
        val file = myFixture.configureByText(
            "Test.java",
            """
            import org.junit.Test;

            class Test {
                @Test void testMethod() {}
                @Deprecated void deprecatedMethod() {}
                void helper() {}
            }
            """.trimIndent(),
        ) as PsiJavaFile

        val groups = AnnotationGrouper().group(dummyParent(), javaClassElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Test"), groupsByText.keys)
        assertEquals(
            listOf("testMethod"),
            groupsByText.getValue("@Test").children.map { it.memberName() },
        )
    }

    fun testDefaultJdkAnnotationsCanBeExcluded() {
        configureSettings(
            onlyListed = false,
            annotations = emptyList(),
            excludeDefaultAnnotations = true,
        )
        val file = myFixture.configureByText(
            "Test.java",
            """
            import org.junit.Test;

            class Test {
                @Override void overridden() {}
                @Test @Override void testOverridden() {}
                @Deprecated void deprecatedMethod() {}
                @Test void testMethod() {}
            }
            """.trimIndent(),
        ) as PsiJavaFile

        val groups = AnnotationGrouper().group(dummyParent(), javaClassElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Test"), groupsByText.keys)
        assertEquals(
            listOf("testOverridden", "testMethod"),
            groupsByText.getValue("@Test").children.map { it.memberName() },
        )
    }

    fun testStaticMethodWithMultipleAnnotationsIsNotCollapsedWhenSuperTypesGrouperIsActive() {
        val file = myFixture.configureByText(
            "Test.java",
            """
            class Test {
                @Deprecated @SuppressWarnings("unused") static void both() {}
                static void plain() {}
            }
            """.trimIndent(),
        ) as PsiJavaFile

        val classElement = javaClassElement(file)
        val groupers = javaGroupers(file)
        val treeModel = object : TreeModel {
            override fun getRoot(): TreeElement = classElement
            override fun getGroupers(): Array<Grouper> = groupers
            override fun getSorters(): Array<Sorter> = Sorter.EMPTY_ARRAY
            override fun getFilters(): Array<Filter> = Filter.EMPTY_ARRAY
        }

        val wrapper = StructureViewComponent.createWrapper(project, classElement, treeModel)

        val nodes = mutableListOf<AbstractTreeNode<*>>()
        fun collectNodes(node: AbstractTreeNode<*>) {
            nodes.add(node)
            node.children.forEach { collectNodes(it as AbstractTreeNode<*>) }
        }
        collectNodes(wrapper)

        val categoryNodes = nodes.filter { it.presentationText()?.startsWith("@") == true }
        assertEquals(
            setOf("@Deprecated", "@SuppressWarnings"),
            categoryNodes.mapNotNull { it.presentationText() }.toSet(),
        )
        for (node in categoryNodes) {
            assertTrue(
                "Method should be present under ${node.presentationText()}",
                node.containsMethod("both"),
            )
        }
    }

    fun testAnnotationsAreNotCollapsedWhenSuperTypesGrouperIsActive() {
        val file = myFixture.configureByText(
            "Test.java",
            """
            import org.junit.Test;

            class Base {
                void overridden() {}
                void inheritedHelper() {}
            }

            class Test extends Base {
                @Deprecated @Test void overridden() {}
                void inheritedHelper() {}
                void localHelper() {}
            }
            """.trimIndent(),
        ) as PsiJavaFile

        val builder = AnnotationAwareJavaStructureViewFactory().getStructureViewBuilder(file)
            as TreeBasedStructureViewBuilder
        val model = builder.createStructureViewModel(null)
        val classElement = model.root.children
            .first { (it as StructureViewTreeElement).value.let { value -> (value as? PsiClass)?.name == "Test" } }
        val activeGroupers = model.groupers
        val treeModel = object : TreeModel {
            override fun getRoot(): TreeElement = classElement
            override fun getGroupers(): Array<Grouper> = activeGroupers
            override fun getSorters(): Array<Sorter> = Sorter.EMPTY_ARRAY
            override fun getFilters(): Array<Filter> = Filter.EMPTY_ARRAY
        }

        // Use the real Structure View node wrapper here: its equality compares unwrapped PSI
        // elements, which is what previously collapsed sibling annotation variants.
        val wrapper = StructureViewComponent.createWrapper(project, classElement, treeModel)
        val superTypeGroups = wrapper.children.mapNotNull { (it.value as? Group) }
        val baseGroupNode = wrapper.children
            .first { (it.value as? Group)?.presentation?.presentableText == "Base" }
        assertTrue(superTypeGroups.any { it.presentation.presentableText == "Base" })

        val nodes = mutableListOf<AbstractTreeNode<*>>()
        fun collectNodes(node: AbstractTreeNode<*>) {
            nodes.add(node)
            node.children.forEach { collectNodes(it as AbstractTreeNode<*>) }
        }
        collectNodes(wrapper)

        val categoryNodes = nodes.filter { it.presentationText()?.startsWith("@") == true }
        assertEquals(
            setOf("@Deprecated", "@Test"),
            categoryNodes.mapNotNull { it.presentationText() }.toSet(),
        )
        for (node in categoryNodes) {
            val category = node.presentationText().orEmpty()
            assertTrue(
                "Method should be present under $category",
                node.containsMethod("overridden"),
            )
        }

        // Unannotated methods stay directly under their supertype group or class instead of being
        // collected into an extra fallback group.
        assertTrue(
            baseGroupNode.children.any { node ->
                val value = (node.value as? StructureViewTreeElement)?.value
                value is PsiMethod && value.name == "inheritedHelper"
            },
        )
        assertTrue(
            wrapper.children.any { node ->
                val value = (node.value as? StructureViewTreeElement)?.value
                value is PsiMethod && value.name == "localHelper"
            },
        )
        assertTrue(categoryNodes.none { it.containsMethod("inheritedHelper") || it.containsMethod("localHelper") })
    }

    fun testFactoryKeepsSuperTypesFirstAndPlacesAnnotationBeforeProperties() {
        val file = myFixture.configureByText("Test.java", "class Test {}") as PsiJavaFile
        val builder = AnnotationAwareJavaStructureViewFactory().getStructureViewBuilder(file)
        assertNotNull(builder)
        builder as TreeBasedStructureViewBuilder
        assertFalse(builder.isRootNodeShown)

        val model = builder.createStructureViewModel(null)
        val groupers = model.groupers.toList()
        val superTypesIndex = groupers.indexOfFirst { it is AnnotationAwareSuperTypesGrouper }
        val annotationIndex = groupers.indexOfFirst { it is AnnotationGrouper }
        val propertiesIndex = groupers.indexOfFirst { it is PropertiesGrouper }
        assertEquals(0, superTypesIndex)
        assertTrue(annotationIndex > superTypesIndex)
        assertTrue(propertiesIndex > annotationIndex)
    }

    private fun javaClassElements(file: PsiJavaFile): List<TreeElement> =
        javaClassElement(file).children.toList()

    private fun javaClassElement(file: PsiJavaFile): StructureViewTreeElement {
        val builder = AnnotationAwareJavaStructureViewFactory().getStructureViewBuilder(file)
            as TreeBasedStructureViewBuilder
        val model = builder.createStructureViewModel(null)
        return model.root.children.single() as StructureViewTreeElement
    }

    private fun javaGroupers(file: PsiJavaFile): Array<Grouper> {
        val builder = AnnotationAwareJavaStructureViewFactory().getStructureViewBuilder(file)
            as TreeBasedStructureViewBuilder
        return builder.createStructureViewModel(null).groupers
    }

    private fun AbstractTreeNode<*>.presentationText(): String? =
        when (val nodeValue = value) {
            is Group -> nodeValue.presentation.presentableText
            is StructureViewTreeElement -> nodeValue.presentation.presentableText
            else -> null
        }

    private fun AbstractTreeNode<*>.containsMethod(methodName: String): Boolean {
        val elementValue = (value as? StructureViewTreeElement)?.value
        if (elementValue is PsiMethod && elementValue.name == methodName) return true
        return children.any { (it as AbstractTreeNode<*>).containsMethod(methodName) }
    }
}
