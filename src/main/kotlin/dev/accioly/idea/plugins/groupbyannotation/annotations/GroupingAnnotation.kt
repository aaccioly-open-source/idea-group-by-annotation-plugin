// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.annotations

/**
 * Normalized metadata for an annotation declared on a method, field, or property.
 *
 * @property qualifiedName fully qualified name when resolution is available, otherwise the name
 *   as written in source
 * @property shortName simple annotation name used for display and short-name matching
 * @property isDefault true when this is a standard JDK or Kotlin library annotation, used by the
 *   "exclude default annotations" setting
 */
data class GroupingAnnotation(
    val qualifiedName: String,
    val shortName: String,
    val isDefault: Boolean,
)
