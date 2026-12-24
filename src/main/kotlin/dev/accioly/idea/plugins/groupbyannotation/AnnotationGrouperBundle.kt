// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation

import com.intellij.DynamicBundle
import org.jetbrains.annotations.PropertyKey

private const val BUNDLE = "messages.AnnotationGrouperBundle"

/**
 * Access point for localized UI strings in [BUNDLE].
 */
internal object AnnotationGrouperBundle {
    private val instance = DynamicBundle(AnnotationGrouperBundle::class.java, BUNDLE)

    @JvmStatic
    fun message(key: @PropertyKey(resourceBundle = BUNDLE) String, vararg params: Any?): String =
        instance.getMessage(key, *params)
}
