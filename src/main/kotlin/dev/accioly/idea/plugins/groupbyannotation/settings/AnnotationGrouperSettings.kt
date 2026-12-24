// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.settings

import com.intellij.ide.structureView.StructureViewFactoryEx
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.project.ProjectManager
import dev.accioly.idea.plugins.groupbyannotation.annotations.GroupingAnnotation

/**
 * Persistent application-level settings for [dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper].
 *
 * Two annotation selection modes are supported:
 * - group by all annotations except the configured patterns (`onlyListed == false`), or
 * - group only by the configured patterns (`onlyListed == true`).
 *
 * Patterns may be short names, fully qualified names, or glob-style wildcards. Standard JDK and
 * Kotlin annotations can additionally be excluded with [State.excludeDefaultAnnotations].
 */
@State(name = "AnnotationGrouperSettings", storages = [Storage("annotationGrouper.xml")])
class AnnotationGrouperSettings : PersistentStateComponent<AnnotationGrouperSettings.State> {
    class State {
        /** When true, only entries in [annotations] are considered; otherwise they are excluded. */
        var onlyListed: Boolean = false

        /** Annotation patterns configured by the user. */
        var annotations: MutableList<String> = mutableListOf()

        /** When true, default JDK and Kotlin annotations are ignored even if they match. */
        var excludeDefaultAnnotations: Boolean = false
    }

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    /**
     * Stores new settings and schedules a rebuild of open Structure Views so the change is
     * reflected immediately.
     */
    fun update(onlyListed: Boolean, annotations: List<String>, excludeDefaultAnnotations: Boolean) {
        myState.onlyListed = onlyListed
        myState.annotations = annotations.toMutableList()
        myState.excludeDefaultAnnotations = excludeDefaultAnnotations
        refreshStructureViews()
    }

    /**
     * Returns whether [annotation] should be used as a grouping category under the current
     * settings.
     */
    fun isConsidered(annotation: GroupingAnnotation): Boolean {
        if (myState.excludeDefaultAnnotations && annotation.isDefault) return false
        val listed = myState.annotations.any { it.matches(annotation.qualifiedName, annotation.shortName) }
        return if (myState.onlyListed) listed else !listed
    }

    /**
     * Returns the distinct considered annotations for a member, preserving declaration order.
     * Deduplication prevents repeated annotations from creating duplicate variants or groups.
     */
    fun considered(annotations: List<GroupingAnnotation>): List<GroupingAnnotation> =
        annotations
            .filter { isConsidered(it) }
            .distinctBy { it.qualifiedName }

    private fun refreshStructureViews() {
        ApplicationManager.getApplication().invokeLater {
            for (project in ProjectManager.getInstance().openProjects) {
                if (project.isDisposed) continue
                val factory = StructureViewFactoryEx.getInstanceEx(project)
                // StructureViewFactory.refreshStructureView() was added after 2023.3 and is marked
                // @ApiStatus.Experimental. Invoke it reflectively when available; on older IDEs,
                // fall back to rebuilding the wrapper implementation directly.
                if (factory.refreshStructureViewIfAvailable()) continue

                val wrapper = factory.structureViewWrapper ?: continue
                val rebuildMethod = wrapper.javaClass.methods.firstOrNull {
                    it.name == "rebuildNow" &&
                        it.parameterTypes.contentEquals(arrayOf(String::class.java))
                } ?: continue
                runCatching { rebuildMethod.invoke(wrapper, "annotation grouper settings changed") }
            }
        }
    }

    private fun StructureViewFactoryEx.refreshStructureViewIfAvailable(): Boolean {
        val method = javaClass.methods.firstOrNull {
            it.name == "refreshStructureView" && it.parameterCount == 0
        } ?: return false
        return runCatching { method.invoke(this) }.isSuccess
    }

    /**
     * Matches a pattern against an annotation's qualified and short names. Patterns without a
     * dot apply to the short name as well; `*` and `?` are treated as wildcards.
     */
    private fun String.matches(qualifiedName: String, shortName: String): Boolean {
        val pattern = trim().removePrefix("@")
        if (pattern.isEmpty()) return false
        val regex = globToRegex(pattern)
        return regex.matches(qualifiedName) || (!pattern.contains('.') && regex.matches(shortName))
    }

    private fun globToRegex(pattern: String): Regex {
        val regex = StringBuilder()
        for (ch in pattern) {
            when (ch) {
                '*' -> regex.append(".*")
                '?' -> regex.append('.')
                else -> regex.append(Regex.escape(ch.toString()))
            }
        }
        return Regex(regex.toString())
    }

    companion object {
        @JvmStatic
        fun getInstance(): AnnotationGrouperSettings =
            ApplicationManager.getApplication().getService(AnnotationGrouperSettings::class.java)
    }
}
