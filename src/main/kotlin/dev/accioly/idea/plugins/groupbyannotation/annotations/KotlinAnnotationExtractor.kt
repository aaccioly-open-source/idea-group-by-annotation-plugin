// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.annotations

import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtAnnotationEntry

/**
 * Extracts annotation metadata from Kotlin declarations (functions, properties, and constructor
 * properties) for Structure View grouping.
 */
internal object KotlinAnnotationExtractor {
    fun extract(owner: KtAnnotated): List<GroupingAnnotation> =
        owner.annotationEntries.mapNotNull { it.toGroupingAnnotation() }

    private fun KtAnnotationEntry.toGroupingAnnotation(): GroupingAnnotation? {
        // Kotlin PSI exposes the annotation type as written in source (simple or qualified), so
        // default-imported/unresolved annotations may only provide a simple name.
        val shortName = shortName?.asString()
            ?: typeReference?.text?.substringAfterLast('.')
            ?: return null
        val qualified = typeReference?.text?.trim().orEmpty().ifEmpty { shortName }
        return GroupingAnnotation(
            qualifiedName = qualified,
            shortName = shortName,
            isDefault = DefaultAnnotations.isJdk(qualified, shortName) ||
                DefaultAnnotations.isKotlin(qualified, shortName),
        )
    }
}
