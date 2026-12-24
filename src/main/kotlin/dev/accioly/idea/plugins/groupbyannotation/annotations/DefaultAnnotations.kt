// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.annotations

/**
 * Detects standard JDK and Kotlin library annotations.
 *
 * Resolved annotations are recognized by package prefix. Short-name fallbacks are also needed:
 * unresolved Java annotations (for example without an attached JDK or in dumb mode) and Kotlin
 * PSI annotation references may expose only the simple name from source text. A dotted name that
 * is not in a known package is never matched by short name, avoiding false positives for custom
 * annotations that happen to share a standard annotation's simple name.
 */
internal object DefaultAnnotations {
    private val JDK_SHORT_NAMES = setOf(
        "Override",
        "Deprecated",
        "SuppressWarnings",
        "SafeVarargs",
        "FunctionalInterface",
        "Documented",
        "Inherited",
        "Native",
        "Repeatable",
        "Retention",
        "Target",
    )

    private val KOTLIN_SHORT_NAMES = setOf(
        "Deprecated",
        "Suppress",
        "SinceKotlin",
        "RequiresOptIn",
        "OptIn",
        "Experimental",
        "ExperimentalMultiplatform",
        "ExperimentalStdlibApi",
        "ExperimentalUnsignedTypes",
        "ExperimentalContracts",
        "ExperimentalTypeInference",
        "OverloadResolutionByLambdaReturnType",
        "DslMarker",
        "Throws",
        "JvmStatic",
        "JvmName",
        "JvmOverloads",
        "JvmField",
        "JvmSynthetic",
        "JvmSuppressWildcards",
        "JvmWildcard",
        "JvmInline",
        "JvmRecord",
        "JvmMultifileClass",
        "JvmPackageName",
        "JvmExposeBoxed",
        "Volatile",
        "Synchronized",
        "Transient",
        "Strictfp",
        "PublishedApi",
        "Target",
        "Retention",
        "Repeatable",
        "MustBeDocumented",
    )

    /** Returns true for annotations from `java.lang` / `java.lang.annotation`. */
    fun isJdk(qualifiedName: String, shortName: String): Boolean =
        qualifiedName.startsWith("java.lang.") ||
            (!qualifiedName.contains('.') && shortName in JDK_SHORT_NAMES)

    /** Returns true for annotations from Kotlin standard library packages (`kotlin.*`). */
    fun isKotlin(qualifiedName: String, shortName: String): Boolean =
        qualifiedName.startsWith("kotlin.") ||
            (!qualifiedName.contains('.') && shortName in KOTLIN_SHORT_NAMES)
}
