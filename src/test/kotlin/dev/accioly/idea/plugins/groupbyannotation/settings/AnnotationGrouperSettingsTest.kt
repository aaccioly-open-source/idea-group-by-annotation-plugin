// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.settings

import dev.accioly.idea.plugins.groupbyannotation.AnnotationGrouperTestBase
import dev.accioly.idea.plugins.groupbyannotation.annotations.GroupingAnnotation

class AnnotationGrouperSettingsTest : AnnotationGrouperTestBase() {
    fun testDefaultJdkAndKotlinAnnotationsAreConsideredByDefault() {
        val settings = AnnotationGrouperSettings.getInstance()

        assertTrue(settings.isConsidered(GroupingAnnotation("java.lang.Override", "Override", isDefault = true)))
        assertTrue(settings.isConsidered(GroupingAnnotation("kotlin.Deprecated", "Deprecated", isDefault = true)))
        assertTrue(settings.isConsidered(GroupingAnnotation("org.junit.Test", "Test", isDefault = false)))
    }

    fun testExcludedDefaultAnnotationCannotBeIncludedByOnlyListedMode() {
        configureSettings(
            onlyListed = true,
            annotations = listOf("Override", "Test"),
            excludeDefaultAnnotations = true,
        )
        val settings = AnnotationGrouperSettings.getInstance()

        assertFalse(settings.isConsidered(GroupingAnnotation("java.lang.Override", "Override", isDefault = true)))
        assertFalse(settings.isConsidered(GroupingAnnotation("Deprecated", "Deprecated", isDefault = true)))
        assertTrue(settings.isConsidered(GroupingAnnotation("org.junit.Test", "Test", isDefault = false)))
    }
}
