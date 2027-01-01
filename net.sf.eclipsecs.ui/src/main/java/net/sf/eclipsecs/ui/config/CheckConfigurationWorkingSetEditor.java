///////////////////////////////////////////////////////////////////////////////////////////////
//
// Copyright (C) 2003-2023  David Schneider, Lars Ködderitzsch
//
// This library is free software; you can redistribute it and/or
// modify it under the terms of the GNU Lesser General Public
// License as published by the Free Software Foundation; either
// version 2.1 of the License, or (at your option) any later version.
//
// This library is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
// Lesser General Public License for more details.
//
// You should have received a copy of the GNU Lesser General Public
// License along with this library; if not, write to the Free Software
// Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301  USA
//
///////////////////////////////////////////////////////////////////////////////////////////////

package net.sf.eclipsecs.ui.config;

import java.io.File;
import java.util.function.Predicate;

import org.eclipse.jface.dialogs.IDialogSettings;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.FileDialog;

import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.config.CheckConfigurationWorkingCopy;
import net.sf.eclipsecs.core.config.CheckConfigurationWorkingSet;
import net.sf.eclipsecs.core.config.GlobalCheckConfigurationWorkingSet;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.config.CheckConfigurationWorkingSetEditorButtonBar.ButtonBarActions;

/**
 * This class provides the editor GUI for a check configuration working set.
 *
 */
public final class CheckConfigurationWorkingSetEditor extends Composite {

    //
    // attributes
    //

    /** The working set being edited. */
    private final CheckConfigurationWorkingSet workingSet;
    /** The editor view. */
    private final CheckConfigurationWorkingSetEditorView editorView;

    //
    // constructors
    //

    /**
     * Creates the configuration working set editor.
     *
     * @param parent
     *            the parent composite
     * @param style
     *            the style bits
     * @param workingSet
     *            the configuration working set to edit
     */
    public CheckConfigurationWorkingSetEditor(Composite parent, int style,
        CheckConfigurationWorkingSet workingSet) {
        super(parent, style);

        this.workingSet = workingSet;

        GridLayoutFactory.fillDefaults().applyTo(this);

        final boolean global = workingSet instanceof GlobalCheckConfigurationWorkingSet;

        final CheckConfigurationWorkingSetEditorModel model =
            new CheckConfigurationWorkingSetEditorModel(workingSet.getWorkingCopies(), global,
                this::isDefaultConfig, getTableSettings());

        editorView = new CheckConfigurationWorkingSetEditorView(this, SWT.NONE, model,
            new ButtonBarActions(this::addCheckConfig, this::editCheckConfig,
                this::configureCheckConfig, this::copyCheckConfig, this::removeCheckConfig,
                this::setDefaultCheckConfig, this::exportCheckstyleCheckConfig));
        GridDataFactory.fillDefaults().grab(true, true).applyTo(editorView);
    }

    /**
     * Determines whether the given check configuration is the default configuration of the working
     * set.
     *
     * @param config
     *            the check configuration to test
     * @return true if the configuration is the default, false otherwise
     */
    private boolean isDefaultConfig(CheckConfigurationWorkingCopy config) {
        boolean configDefault = false;
        if (workingSet instanceof final GlobalCheckConfigurationWorkingSet globalWorkingSet) {
            final CheckConfigurationWorkingCopy defaultConfig =
                globalWorkingSet.getDefaultCheckConfig();
            configDefault = defaultConfig != null && defaultConfig.equals(config);
        }
        return configDefault;
    }

    /**
     * Create a new Check configuration.
     */
    private void addCheckConfig() {
        final CheckConfigurationPropertiesDialog dialog =
            new CheckConfigurationPropertiesDialog(getShell(), null, workingSet);
        dialog.setBlockOnOpen(true);
        if (Window.OK == dialog.open()) {

            final CheckConfigurationWorkingCopy newConfig = dialog.getCheckConfiguration();
            workingSet.addCheckConfiguration(newConfig);

            editorView.setConfigs(workingSet.getWorkingCopies());
            editorView.setSelection(newConfig);
        }
    }

    /**
     * Edit the properties of a check configuration.
     */
    private void editCheckConfig() {
        final CheckConfigurationWorkingCopy config = editorView.getSelectedConfig();
        if (config != null) {
            final CheckConfigurationPropertiesDialog dialog =
                new CheckConfigurationPropertiesDialog(getShell(), config, workingSet);
            dialog.setBlockOnOpen(true);
            if (Window.OK == dialog.open()) {
                editorView.refresh();
            }
        }
    }

    /**
     * Opens the configure dialog for the selected check configuration, showing a warning if its
     * location cannot be resolved.
     */
    private void configureCheckConfig() {
        final CheckConfigurationWorkingCopy config = editorView.getSelectedConfig();

        if (config != null) {

            try {
                // test if file exists
                config.getCheckstyleConfiguration();

                final CheckConfigurationConfigureDialog dialog =
                    new CheckConfigurationConfigureDialog(getShell(), config);
                dialog.setBlockOnOpen(true);
                dialog.open();
            }
            catch (CheckstylePluginException exception) {
                CheckstyleUiPlugin.warningDialog(getShell(),
                    NLS.bind(Messages.errorCannotResolveCheckLocation, config.getLocation(),
                        config.getName()),
                    exception);
            }
        }
    }

    /**
     * Copy an existing config.
     */
    private void copyCheckConfig() {
        final CheckConfiguration sourceConfig = editorView.getSelectedConfig();
        if (sourceConfig != null) {
            try {

                // Open the properties dialog to change default name and description
                final CheckConfigurationPropertiesDialog dialog =
                    new CheckConfigurationPropertiesDialog(getShell(), null, workingSet);
                dialog.setTemplateConfiguration(sourceConfig);

                dialog.setBlockOnOpen(true);
                if (Window.OK == dialog.open()) {

                    final CheckConfigurationWorkingCopy newConfig = dialog.getCheckConfiguration();

                    // Copy the source configuration into the new internal config
                    sourceConfig.copyConfiguration(newConfig);

                    workingSet.addCheckConfiguration(newConfig);

                    editorView.setConfigs(workingSet.getWorkingCopies());
                }
            }
            catch (CheckstylePluginException exception) {
                CheckstyleUiPlugin.errorDialog(getShell(), exception, true);
            }
        }
    }

    /**
     * Remove a config.
     */
    private void removeCheckConfig() {
        final CheckConfigurationWorkingCopy checkConfig = editorView.getSelectedConfig();
        if (checkConfig != null && checkConfig.isEditable()) {
            final boolean confirm = MessageDialog.openQuestion(getShell(),
                Messages.CheckstylePreferencePage_titleDelete,
                NLS.bind(Messages.CheckstylePreferencePage_msgDelete, checkConfig.getName()));
            if (confirm) {

                //
                // Make sure the check config is not in use. Don't let it be
                // deleted if it is.
                //
                if (workingSet.removeCheckConfiguration(checkConfig)) {

                    editorView.setConfigs(workingSet.getWorkingCopies());
                }
                else {
                    MessageDialog.openInformation(getShell(),
                        Messages.CheckstylePreferencePage_titleCantDelete,
                        NLS.bind(Messages.CheckstylePreferencePage_msgCantDelete,
                            checkConfig.getName()));
                }
            }
        }
    }

    /**
     * Sets the selected check configuration as the default configuration of the working set.
     */
    private void setDefaultCheckConfig() {
        final CheckConfigurationWorkingCopy checkConfig = editorView.getSelectedConfig();
        if (checkConfig != null) {
            if (workingSet instanceof GlobalCheckConfigurationWorkingSet) {
                ((GlobalCheckConfigurationWorkingSet) workingSet)
                    .setDefaultCheckConfig(checkConfig);
            }

            editorView.refresh();
        }
    }

    /**
     * Export a configuration.
     */
    private void exportCheckstyleCheckConfig() {
        final CheckConfiguration config = editorView.getSelectedConfig();
        if (config != null) {
            final FileDialog dialog = new FileDialog(getShell(), SWT.SAVE);
            dialog.setText(Messages.CheckstylePreferencePage_titleExportConfig);
            final String path = dialog.open();
            if (path != null) {
                final File file = new File(path);

                try {
                    config.exportConfiguration(file);
                }
                catch (CheckstylePluginException exception) {
                    CheckstyleUiPlugin.errorDialog(getShell(), Messages.msgErrorFailedExportConfig,
                        exception, true);
                }
            }
        }
    }

    /**
     * Returns the dialog settings section for this working set, creating it if it does not yet
     * exist.
     *
     * @return the dialog settings section for the working set
     */
    private IDialogSettings getTableSettings() {
        final String concreteViewId = workingSet.getClass().getName();

        final IDialogSettings workbenchSettings =
            CheckstyleUiPlugin.getDefaultPlugin().getDialogSettings();
        IDialogSettings settings = workbenchSettings.getSection(concreteViewId);

        if (settings == null) {
            settings = workbenchSettings.addNewSection(concreteViewId);
        }

        return settings;
    }

    /**
     * Record containing the model data for the Checkstyle preference page editor.
     *
     * @param configs
     *          the check configurations to edit
     * @param global
     *          whether the editor works on the global configuration workspace
     * @param isDefaultConfig
     *          predicate that determines if a configuration is the default one
     * @param tableSettings
     *          the dialog settings used to persist the table column state
     */
    public record CheckConfigurationWorkingSetEditorModel(
        CheckConfigurationWorkingCopy[] configs,
        boolean global,
        Predicate<CheckConfigurationWorkingCopy> isDefaultConfig,
        IDialogSettings tableSettings) {
    }

}
