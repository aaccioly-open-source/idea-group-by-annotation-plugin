// SPDX-FileCopyrightText: 2026 Anthony Accioly
//
// SPDX-License-Identifier: Apache-2.0

package dev.accioly.idea.plugins.groupbyannotation.settings

import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.ui.Messages
import com.intellij.ui.CollectionListModel
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.util.ui.FormBuilder
import dev.accioly.idea.plugins.groupbyannotation.AnnotationGrouperBundle
import java.awt.Dimension
import javax.swing.ButtonGroup
import javax.swing.JComponent
import javax.swing.JRadioButton
import javax.swing.ListSelectionModel

/**
 * Settings page for [dev.accioly.idea.plugins.groupbyannotation.grouper.AnnotationGrouper].
 *
 * Lets the user choose between excluding configured annotations from all annotations, or
 * considering only configured annotations, edit the annotation pattern list, and toggle
 * exclusion of standard JDK/Kotlin annotations.
 */
class AnnotationGrouperConfigurable : SearchableConfigurable {
    private var allExceptListedRadio: JRadioButton? = null
    private var onlyListedRadio: JRadioButton? = null
    private var excludeDefaultAnnotationsCheckBox: JBCheckBox? = null
    private var annotationsModel: CollectionListModel<String>? = null
    private var annotationsList: JBList<String>? = null

    override fun getId(): String = "dev.accioly.idea.plugins.groupbyannotation"

    override fun getDisplayName(): String =
        AnnotationGrouperBundle.message("configurable.displayName")

    override fun createComponent(): JComponent {
        val allExceptListed = JRadioButton(
            AnnotationGrouperBundle.message("configurable.mode.allExceptListed"),
            true,
        )
        val onlyListed = JRadioButton(
            AnnotationGrouperBundle.message("configurable.mode.onlyListed"),
        )
        ButtonGroup().apply {
            add(allExceptListed)
            add(onlyListed)
        }

        val excludeDefaultAnnotations = JBCheckBox(
            AnnotationGrouperBundle.message("configurable.excludeDefault"),
        )

        val model = CollectionListModel<String>()
        val list = JBList(model).apply {
            selectionMode = ListSelectionModel.SINGLE_SELECTION
            emptyText.text = AnnotationGrouperBundle.message("configurable.annotations.empty")
        }

        // List entries are annotation patterns (short name, qualified name, or glob pattern).
        val listPanel = ToolbarDecorator.createDecorator(list)
            .disableUpDownActions()
            .setAddAction {
                val value = Messages.showInputDialog(
                    list,
                    AnnotationGrouperBundle.message("configurable.addAnnotation.prompt"),
                    AnnotationGrouperBundle.message("configurable.addAnnotation.title"),
                    Messages.getQuestionIcon(),
                )
                if (!value.isNullOrBlank()) {
                    val annotation = value.trim()
                    if (!model.contains(annotation)) model.add(annotation)
                }
            }
            .setRemoveAction {
                val index = list.selectedIndex
                if (index >= 0) model.remove(index)
            }
            .setRemoveActionUpdater { list.selectedIndex >= 0 }
            .createPanel()
        listPanel.preferredSize = Dimension(400, 200)

        val hint = JBLabel(AnnotationGrouperBundle.message("configurable.annotations.hint"))

        val createdPanel = FormBuilder.createFormBuilder()
            .addComponent(allExceptListed)
            .addComponent(onlyListed)
            .addVerticalGap(8)
            .addComponent(excludeDefaultAnnotations)
            .addComponent(hint)
            .addComponentFillVertically(listPanel, 0)
            .panel

        allExceptListedRadio = allExceptListed
        onlyListedRadio = onlyListed
        excludeDefaultAnnotationsCheckBox = excludeDefaultAnnotations
        annotationsModel = model
        annotationsList = list
        reset()
        return createdPanel
    }

    override fun isModified(): Boolean {
        val state = AnnotationGrouperSettings.getInstance().state
        val model = annotationsModel ?: return false
        return onlyListedRadio?.isSelected != state.onlyListed ||
            excludeDefaultAnnotationsCheckBox?.isSelected != state.excludeDefaultAnnotations ||
            model.items.toList() != state.annotations
    }

    @Throws(ConfigurationException::class)
    override fun apply() {
        val model = annotationsModel ?: return
        AnnotationGrouperSettings.getInstance().update(
            onlyListed = onlyListedRadio?.isSelected == true,
            annotations = model.items
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct(),
            excludeDefaultAnnotations = excludeDefaultAnnotationsCheckBox?.isSelected == true,
        )
    }

    override fun reset() {
        val state = AnnotationGrouperSettings.getInstance().state
        allExceptListedRadio?.isSelected = !state.onlyListed
        onlyListedRadio?.isSelected = state.onlyListed
        excludeDefaultAnnotationsCheckBox?.isSelected = state.excludeDefaultAnnotations
        annotationsModel?.replaceAll(state.annotations.toList())
    }

    override fun getPreferredFocusedComponent(): JComponent? = annotationsList

    override fun disposeUIResources() {
        allExceptListedRadio = null
        onlyListedRadio = null
        excludeDefaultAnnotationsCheckBox = null
        annotationsModel = null
        annotationsList = null
    }
}
