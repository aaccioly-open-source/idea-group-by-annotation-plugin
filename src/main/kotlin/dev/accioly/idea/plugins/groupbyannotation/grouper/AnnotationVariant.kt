// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.grouper

import dev.accioly.idea.plugins.groupbyannotation.settings.AnnotationGrouperSettings

/**
 * Marks a structure view tree element as one of several copies of the same member.
 *
 * IntelliJ's smart tree manages grouping by reparenting existing tree element nodes into group
 * wrappers, which allows a tree element to belong to only one group. To show a member under all
 * of its annotations, language-specific tree wrappers create one tree element instance per
 * considered annotation. [annotationIndex] identifies which annotation (in the order returned by
 * [AnnotationGrouperSettings.considered]) this instance represents.
 */
internal interface AnnotationVariant {
    val annotationIndex: Int
}
