// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.structureview.kotlin

import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.util.treeView.smartTree.TreeElement
import dev.accioly.idea.plugins.groupbyannotation.AnnotationGrouperTestBase
import dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper
import org.jetbrains.kotlin.psi.KtFile

class AnnotationAwareKotlinStructureViewFactoryTest : AnnotationGrouperTestBase() {
    fun testFunctionsWithMultipleAnnotationsAreGroupedUnderAllAnnotations() {
        val file = myFixture.configureByText(
            "Test.kt",
            """
            annotation class Custom

            @Custom
            fun annotated() {}

            @Deprecated("old")
            @Custom
            fun both() {}

            fun helper() {}
            """.trimIndent(),
        ) as KtFile

        val groups = AnnotationGrouper().group(dummyParent(), kotlinTopLevelElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Custom", "@Deprecated"), groupsByText.keys)
        assertEquals(
            listOf("annotated", "both"),
            groupsByText.getValue("@Custom").children.map { it.memberName() },
        )
        assertEquals(
            listOf("both"),
            groupsByText.getValue("@Deprecated").children.map { it.memberName() },
        )
        assertTrue(groups.none { group -> group.children.any { it.memberName() == "helper" } })
    }

    fun testKotlinDefaultAnnotationsCanBeExcluded() {
        configureSettings(
            onlyListed = false,
            annotations = emptyList(),
            excludeDefaultAnnotations = true,
        )
        val file = myFixture.configureByText(
            "Test.kt",
            """
            annotation class Custom

            @Deprecated("old")
            fun deprecatedFunction() {}

            @Suppress("UNUSED")
            fun suppressedFunction() {}

            @JvmStatic
            fun jvmStaticFunction() {}

            @Custom
            fun customFunction() {}

            fun helper() {}
            """.trimIndent(),
        ) as KtFile

        val groups = AnnotationGrouper().group(dummyParent(), kotlinTopLevelElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Custom"), groupsByText.keys)
        assertEquals(
            listOf("customFunction"),
            groupsByText.getValue("@Custom").children.map { it.memberName() },
        )
    }

    fun testTopLevelPropertiesWithAnnotationsAreGroupedUnderAllAnnotations() {
        val file = myFixture.configureByText(
            "Test.kt",
            """
            @Deprecated("old")
            @Suppress("unused")
            val both: Int = 1

            @Deprecated("old")
            var deprecatedOnly: String = ""

            @Suppress("unused")
            val suppressedOnly: Boolean = true

            val plain: String = "plain"
            """.trimIndent(),
        ) as KtFile

        val groups = AnnotationGrouper().group(dummyParent(), kotlinTopLevelElements(file))
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Deprecated", "@Suppress"), groupsByText.keys)
        assertEquals(
            listOf("both", "deprecatedOnly"),
            groupsByText.getValue("@Deprecated").children.map { it.memberName() },
        )
        assertEquals(
            listOf("both", "suppressedOnly"),
            groupsByText.getValue("@Suppress").children.map { it.memberName() },
        )
        assertTrue(groups.none { group -> group.children.any { it.memberName() == "plain" } })
    }

    fun testClassPropertiesWithAnnotationsAreGroupedUnderAllAnnotations() {
        val file = myFixture.configureByText(
            "Test.kt",
            """
            class Holder(
                @Deprecated("old") @Suppress("unused") val constructorBoth: Long,
                @Deprecated("old") val constructorDeprecated: String,
                val constructorPlain: Int = 0,
            ) {
                @Deprecated("old") @Suppress("unused") val memberBoth: Int = 1
                @Suppress("unused") var memberSuppressed: String = ""
                val memberPlain: String = ""
            }
            """.trimIndent(),
        ) as KtFile

        val holder = kotlinTopLevelElements(file).single()
        val groups = AnnotationGrouper().group(dummyParent(), holder.children.toList())
        val groupsByText = groups.associateBy { it.presentation.presentableText }

        assertEquals(setOf("@Deprecated", "@Suppress"), groupsByText.keys)
        assertEquals(
            listOf("constructorBoth", "constructorDeprecated", "memberBoth"),
            groupsByText.getValue("@Deprecated").children.map { it.memberName() },
        )
        assertEquals(
            listOf("constructorBoth", "memberBoth", "memberSuppressed"),
            groupsByText.getValue("@Suppress").children.map { it.memberName() },
        )
        assertTrue(
            groups.none { group ->
                group.children.any { it.memberName() in setOf("constructorPlain", "memberPlain") }
            },
        )
    }

    fun testFactoryAddsAnnotationGrouper() {
        val file = myFixture.configureByText("Test.kt", "fun test() {}") as KtFile
        val builder = AnnotationAwareKotlinStructureViewFactory().getStructureViewBuilder(file)
        assertNotNull(builder)
        builder as TreeBasedStructureViewBuilder

        val model = builder.createStructureViewModel(null)
        assertTrue(model.groupers.any { it is AnnotationGrouper })
    }

    private fun kotlinTopLevelElements(file: KtFile): List<TreeElement> {
        val builder = AnnotationAwareKotlinStructureViewFactory().getStructureViewBuilder(file)
            as TreeBasedStructureViewBuilder
        val model = builder.createStructureViewModel(null)
        return model.root.children.toList()
    }
}
