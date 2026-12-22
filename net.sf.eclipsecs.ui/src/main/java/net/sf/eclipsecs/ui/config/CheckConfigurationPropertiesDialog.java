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

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;

import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.config.CheckConfigurationTester;
import net.sf.eclipsecs.core.config.CheckConfigurationWorkingCopy;
import net.sf.eclipsecs.core.config.CheckConfigurationWorkingSet;
import net.sf.eclipsecs.core.config.configtypes.ConfigurationType;
import net.sf.eclipsecs.core.config.configtypes.ConfigurationTypes;
import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.config.configtypes.CheckConfigurationEditor;
import net.sf.eclipsecs.ui.config.configtypes.ConfigurationTypesUi;

/**
 * Dialog to show/edit the properties (name, location, description) of a check configuration. Also
 * used to create new check configurations.
 *
 */
public class CheckConfigurationPropertiesDialog extends TitleAreaDialog {

    /** Button to add the additional properties dialog. */
    private Button btnProperties;

    /** The working set. */
    private CheckConfigurationWorkingSet workingSet;

    /** The check configuration. */
    private CheckConfigurationWorkingCopy checkConfiguration;

    /** The editor for the configuration location. */
    private CheckConfigurationEditor configurationEditor;

    /** The template configuration for a new config. */
    private CheckConfiguration templateConfiguration;

    /** The dialog view managing the UI components. */
    private CheckConfigurationPropertiesDialogView dialogView;

    //
    // constructor
    //

    /**
     * Creates the properties dialog for check configurations.
     *
     * @param parent
     *            the parent shell
     * @param checkConfig
     *            the check configuration or {@code null} if a new check config should be
     *            created
     * @param workingSet
     *            the working set the check config is changed in
     */
    public CheckConfigurationPropertiesDialog(Shell parent,
        CheckConfigurationWorkingCopy checkConfig, CheckConfigurationWorkingSet workingSet) {
        super(parent);
        setHelpAvailable(false);
        this.workingSet = workingSet;
        this.checkConfiguration = checkConfig;
    }

    //
    // methods
    //

    /**
     * Returns the working set this dialog is operating on.
     *
     * @return the check configuration working set
     */
    public CheckConfigurationWorkingSet getWorkingSet() {
        return workingSet;
    }

    /**
     * Sets the template for a new check configuration.
     *
     * @param template
     *            the template configuration
     */
    public void setTemplateConfiguration(CheckConfiguration template) {
        this.templateConfiguration = template;
    }

    /**
     * Get the check configuration from the editor.
     *
     * @return the check configuration
     */
    public CheckConfigurationWorkingCopy getCheckConfiguration() {
        return checkConfiguration;
    }

    @Override
    public void create() {
        super.create();
        initialize();
    }

    /**
     * Creates the dialogs main contents.
     *
     * @param parent
     *            the parent composite
     */
    @Override
    protected Control createDialogArea(Composite parent) {

        // set the logo
        this.setTitleImage(CheckstyleUiPluginImages.PLUGIN_LOGO.getImage());

        final Composite composite = (Composite) super.createDialogArea(parent);

        dialogView = new CheckConfigurationPropertiesDialogView(composite, SWT.NULL,
            this::changeSelectedConfigurationType);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(dialogView);

        return composite;
    }

    /**
     * Recreates the configuration editor when the configuration type selection changed.
     *
     * @param type
     *            the new configuration type
     * @param isComboEnabled
     *            whether the type combo is enabled
     */
    private void changeSelectedConfigurationType(ConfigurationType type, boolean isComboEnabled) {
        if (isComboEnabled) {
            final String oldName = checkConfiguration.getName();
            final String oldDescr = checkConfiguration.getDescription();
            checkConfiguration = workingSet.newWorkingCopy(type);
            try {
                checkConfiguration.setName(oldName);
            }
            catch (CheckstylePluginException exception) {
                // NOOP
            }
            checkConfiguration.setDescription(oldDescr);
        }
        createConfigurationEditor(checkConfiguration);
    }

    @Override
    protected Control createButtonBar(Composite parent) {
        final Composite composite = new Composite(parent, SWT.NONE);
        GridLayoutFactory.fillDefaults().numColumns(2).applyTo(composite);
        GridDataFactory.create(GridData.FILL_HORIZONTAL).applyTo(composite);

        btnProperties = new Button(composite, SWT.PUSH);
        btnProperties.setText(Messages.CheckConfigurationPropertiesDialog_btnAdditionalProps);
        GridDataFactory.swtDefaults().align(SWT.BEGINNING, SWT.CENTER)
            .indent(convertHorizontalDLUsToPixels(IDialogConstants.HORIZONTAL_MARGIN), 0)
            .applyTo(btnProperties);

        btnProperties.addSelectionListener(SelectionListener.widgetSelectedAdapter(event -> {
            try {
                configurationEditor.getEditedWorkingCopy();
                new ResolvablePropertiesDialog(getShell(), checkConfiguration).open();
            }
            catch (CheckstylePluginException exception) {
                setErrorMessage(exception.getLocalizedMessage());
            }
        }));

        final Control buttonBar = super.createButtonBar(composite);
        GridDataFactory.create(GridData.FILL_HORIZONTAL).align(SWT.END, SWT.CENTER)
            .applyTo(buttonBar);

        return composite;
    }

    @Override
    protected void configureShell(Shell newShell) {

        super.configureShell(newShell);
        newShell.setText(Messages.CheckConfigurationPropertiesDialog_titleCheckProperties);
    }

    @Override
    protected void okPressed() {
        try {
            // Check if the configuration is valid
            checkConfiguration = configurationEditor.getEditedWorkingCopy();

            final int numUnresolvedProps =
                CheckConfigurationTester.getUnresolvedProperties(checkConfiguration).size();

            if (numUnresolvedProps > 0) {

                final MessageDialog dialog =
                    new MessageDialog(getShell(),
                        Messages.CheckConfigurationPropertiesDialog_titleUnresolvedProps, null,
                        NLS.bind(Messages.CheckConfigurationPropertiesDialog_msgUnresolvedProps,
                            Integer.toString(numUnresolvedProps)),
                        MessageDialog.WARNING, new String[] {
                            Messages.CheckConfigurationPropertiesDialog_btnEditProps,
                            Messages.CheckConfigurationPropertiesDialog_btnContinue,
                            Messages.CheckConfigurationPropertiesDialog_btnCancel,
                        }, 0);
                final int result = dialog.open();

                if (result == 0) {
                    final ResolvablePropertiesDialog propsDialog =
                        new ResolvablePropertiesDialog(getShell(), checkConfiguration);
                    propsDialog.open();
                }
                else if (result == 1) {
                    super.okPressed();
                }
            }
            else {
                super.okPressed();
            }
        }
        catch (CheckstylePluginException exception) {
            CheckstyleLog.log(exception);
            this.setErrorMessage(exception.getLocalizedMessage());
        }
    }

    /**
     * Creates the configuration type specific location editor.
     *
     * @param config
     *            the configuration working copy
     */
    private void createConfigurationEditor(CheckConfigurationWorkingCopy config) {

        try {
            configurationEditor = ConfigurationTypesUi.getNewEditor(config.getType());
            configurationEditor.initialize(config, this);

            dialogView.bindEditor(configurationEditor);

            final Point initialSize = this.getInitialSize();
            getShell().setSize(initialSize);

            btnProperties.setEnabled(checkConfiguration.getType().isEditable());
        }
        catch (CheckstylePluginException exception) {
            CheckstyleUiPlugin.errorDialog(getShell(), exception, true);
        }
    }

    /**
     * Initialize the dialogs controls with the data.
     */
    private void initialize() {
        final ConfigurationType[] types;
        if (checkConfiguration == null) {
            if (templateConfiguration != null) {
                types = ConfigurationTypes.getConfigurableConfigTypes();
            }
            else {
                types = ConfigurationTypes.getCreatableConfigTypes();
            }

            checkConfiguration = workingSet.newWorkingCopy(types[0]);

            if (templateConfiguration != null) {

                this.setTitle(
                    NLS.bind(Messages.CheckConfigurationPropertiesDialog_titleCopyConfiguration,
                        templateConfiguration.getName()));
                this.setMessage(Messages.CheckConfigurationPropertiesDialog_msgCopyConfiguration);

                final String nameProposal =
                    NLS.bind(Messages.CheckConfigurationPropertiesDialog_CopyOfAddition,
                        templateConfiguration.getName());
                setUniqueName(checkConfiguration, nameProposal);
                checkConfiguration.setDescription(templateConfiguration.getDescription());
                checkConfiguration.getResolvableProperties()
                    .addAll(templateConfiguration.getResolvableProperties());
            }
            else {
                this.setTitle(Messages.CheckConfigurationPropertiesDialog_titleCheckConfig);
                this.setMessage(
                    Messages.CheckConfigurationPropertiesDialog_msgCreateNewCheckConfig);
            }
        }
        else {
            this.setTitle(Messages.CheckConfigurationPropertiesDialog_titleCheckConfig);
            this.setMessage(Messages.CheckConfigurationPropertiesDialog_msgEditCheckConfig);
            dialogView.disable();
            types = new ConfigurationType[] {
                checkConfiguration.getType(),
            };
        }
        dialogView.initConfigType(types);
        createConfigurationEditor(checkConfiguration);
    }

    /**
     * Creates a non conflicting name out of a name proposal.
     *
     * @param config
     *            the working copy to set the name on
     * @param checkConfigName
     *            the name proposal
     */
    private static void setUniqueName(CheckConfigurationWorkingCopy config,
        String checkConfigName) {
        String uniqueName = checkConfigName;

        int counter = 2;
        while (true) {
            try {
                config.setName(uniqueName);
                break;
            }
            catch (CheckstylePluginException exception) {
                uniqueName = checkConfigName + " (" + counter + ")";
                counter++;
            }
        }
    }

}
