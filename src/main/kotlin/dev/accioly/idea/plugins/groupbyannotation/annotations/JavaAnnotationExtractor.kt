// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.annotations

import com.intellij.psi.PsiAnnotation
import com.intellij.psi.PsiModifierListOwner

/**
 * Extracts annotation metadata from Java declarations (methods and fields) for Structure View
 * grouping.
 */
internal object JavaAnnotationExtractor {
    fun extract(owner: PsiModifierListOwner): List<GroupingAnnotation> =
        owner.modifierList?.annotations.orEmpty().mapNotNull { it.toGroupingAnnotation() }

    private fun PsiAnnotation.toGroupingAnnotation(): GroupingAnnotation? {
        // qualifiedName is null when the annotation cannot be resolved; fall back to the
        // reference text so grouping still works without an attached JDK or in dumb mode.
        val name = qualifiedName
            ?: nameReferenceElement?.referenceName
            ?: nameReferenceElement?.text
            ?: text.removePrefix("@").substringBefore('(').trim()
        val qualified = name.removePrefix("@").trim()
        if (qualified.isEmpty()) return null
        val shortName = qualified.substringAfterLast('.')
        return GroupingAnnotation(
            qualifiedName = qualified,
            shortName = shortName,
            isDefault = DefaultAnnotations.isJdk(qualified, shortName),
        )
    }
}
