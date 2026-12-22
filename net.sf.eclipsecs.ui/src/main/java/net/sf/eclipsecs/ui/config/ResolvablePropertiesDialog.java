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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.IDialogSettings;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;

import net.sf.eclipsecs.core.config.CheckConfigurationTester;
import net.sf.eclipsecs.core.config.CheckConfigurationWorkingCopy;
import net.sf.eclipsecs.core.config.ResolvableProperty;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.util.SwtUtil;

/**
 * Dialog to show/edit the properties (name, location, description) of a check configuration. Also
 * used to create new check configurations.
 *
 */
public class ResolvablePropertiesDialog extends TitleAreaDialog {

    /** Initial dialog size. */
    private static final Point INITIAL_SIZE = new Point(650, 500);

    //
    // attributes
    //

    /** The check configuration. */
    private CheckConfigurationWorkingCopy checkConfiguration;

    /** The list of properties. */
    private List<ResolvableProperty> resolvableProperties;

    /** The dialog view managing the UI components. */
    private ResolvablePropertiesDialogView dialogView;

    //
    // constructor
    //

    /**
     * Creates the properties dialog for check configurations.
     *
     * @param parent
     *            the parent shell
     * @param checkConfig
     *            the check configuration to edit
     */
    public ResolvablePropertiesDialog(Shell parent, CheckConfigurationWorkingCopy checkConfig) {
        super(parent);
        setShellStyle(getShellStyle() | SWT.RESIZE | SWT.MAX);
        setHelpAvailable(false);
        this.checkConfiguration = checkConfig;
    }

    //
    // methods
    //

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

        SwtUtil.addResizeSupport(this, CheckstyleUiPlugin.getDefaultPlugin().getDialogSettings(),
            ResolvablePropertiesDialog.class.getName());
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
        this.setTitle(Messages.ResolvablePropertiesDialog_titleMessageArea);
        this.setMessage(Messages.ResolvablePropertiesDialog_msgAdditionalProperties);

        final Composite composite = (Composite) super.createDialogArea(parent);

        this.dialogView = new ResolvablePropertiesDialogView(composite, SWT.NULL,
            getTableSettings(), this::openPropertyItemEditor, this::removePropertyItems);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(dialogView);

        return composite;
    }

    @Override
    protected Control createButtonBar(Composite parent) {
        final Composite composite = new Composite(parent, SWT.NONE);
        GridLayoutFactory.swtDefaults().numColumns(2).margins(0, 0).applyTo(composite);
        GridDataFactory.create(GridData.FILL_HORIZONTAL).applyTo(composite);

        final Button mBtnFind = new Button(composite, SWT.PUSH);
        mBtnFind.setText(Messages.ResolvablePropertiesDialog_btnFind);
        GridDataFactory.swtDefaults().align(SWT.BEGINNING, SWT.CENTER)
            .indent(convertHorizontalDLUsToPixels(IDialogConstants.HORIZONTAL_MARGIN), 0)
            .applyTo(mBtnFind);
        mBtnFind.addSelectionListener(
            SelectionListener.widgetSelectedAdapter(event -> findPropertyItems()));

        final Control buttonBar = super.createButtonBar(composite);
        GridDataFactory.create(GridData.FILL_HORIZONTAL).align(SWT.END, SWT.CENTER)
            .applyTo(buttonBar);

        return composite;
    }

    @Override
    protected Point getInitialSize() {
        return INITIAL_SIZE;
    }

    @Override
    protected void configureShell(Shell newShell) {

        super.configureShell(newShell);
        newShell.setText(Messages.ResolvablePropertiesDialog_titleDialog);
    }

    @Override
    protected void okPressed() {
        // check for properties without value - these must be fixed before
        // OK'ing
        boolean error = false;
        for (ResolvableProperty prop : resolvableProperties) {
            if (StringUtils.isBlank(prop.getValue())) {
                this.setErrorMessage(
                    NLS.bind(Messages.ResolvablePropertiesDialog_msgMissingPropertyValue,
                        prop.getPropertyName()));
                error = true;
                break;
            }
        }

        if (!error) {
            checkConfiguration.getResolvableProperties().clear();
            checkConfiguration.getResolvableProperties().addAll(resolvableProperties);
            super.okPressed();
        }
    }

    /**
     * Initialize the dialogs controls with the data.
     */
    private void initialize() {
        // clone the properties so that changes don't directly reflect back into
        // the configuration
        resolvableProperties = new ArrayList<>();
        for (ResolvableProperty prop : checkConfiguration.getResolvableProperties()) {
            resolvableProperties.add(new ResolvableProperty(prop));
        }
        dialogView.setResolvableProperties(resolvableProperties);
    }

    /**
     * Opens the editor for the given property or creates a new property when it is null.
     *
     * @param prop
     *            the property to edit or null to create a new one
     */
    private void openPropertyItemEditor(ResolvableProperty prop) {

        if (prop == null) {
            final ResolvableProperty newProp = new ResolvableProperty(null, null);

            final ResolvablePropertyEditDialog dialog =
                new ResolvablePropertyEditDialog(getShell(), newProp);
            if (Window.OK == dialog.open()) {
                resolvableProperties.add(newProp);
                dialogView.refresh();
            }
        }
        else {
            final ResolvablePropertyEditDialog dialog =
                new ResolvablePropertyEditDialog(getShell(), prop);
            if (Window.OK == dialog.open()) {
                dialogView.refresh();
            }
        }
    }

    /**
     * Removes the given resolvable properties after confirmation.
     *
     * @param resolvablePropertiesToRemove
     *            the resolvable properties to remove
     */
    private void removePropertyItems(List<ResolvableProperty> resolvablePropertiesToRemove) {
        final boolean confirm = MessageDialog.openQuestion(getShell(),
            Messages.ResolvablePropertiesDialog_titleRemoveConfirmation,
            Messages.ResolvablePropertiesDialog_msgRemoveConfirmation);
        if (confirm) {
            resolvableProperties.removeAll(resolvablePropertiesToRemove);
            dialogView.refresh();
        }
    }

    /**
     * Searches for unresolved properties and offers to add them to the dialog.
     */
    private void findPropertyItems() {
        final CheckConfigurationWorkingCopy clone =
            new CheckConfigurationWorkingCopy(checkConfiguration);
        clone.getResolvableProperties().clear();
        clone.getResolvableProperties().addAll(resolvableProperties);

        try {
            final List<ResolvableProperty> unresolvedProps =
                CheckConfigurationTester.getUnresolvedProperties(clone);

            // filter props already in the dialogs list
            Iterator<ResolvableProperty> iter = unresolvedProps.iterator();
            while (iter.hasNext()) {

                final ResolvableProperty prop = iter.next();

                final Iterator<ResolvableProperty> it2 = resolvableProperties.iterator();
                while (it2.hasNext()) {

                    if (prop.getPropertyName().equals(it2.next().getPropertyName())) {
                        // remove the current entry
                        iter.remove();
                        break;
                    }
                }
            }

            if (!unresolvedProps.isEmpty()) {

                final StringBuilder buf = new StringBuilder();
                iter = unresolvedProps.iterator();
                while (iter.hasNext()) {
                    buf.append("\t${").append(iter.next().getPropertyName()).append("}\n");
                }

                final boolean confirm = MessageDialog.openQuestion(getShell(),
                    Messages.ResolvablePropertiesDialog_titleFoundProperties,
                    NLS.bind(Messages.ResolvablePropertiesDialog_msgFoundProperties, buf));
                if (confirm) {
                    resolvableProperties.addAll(unresolvedProps);
                    dialogView.refresh();
                }
            }
            else {
                MessageDialog.openInformation(getShell(),
                    Messages.ResolvablePropertiesDialog_titleNoUnresolvedProps,
                    Messages.ResolvablePropertiesDialog_msgNoUnresolvedProps);
            }
        }
        catch (CheckstylePluginException exception) {
            CheckstyleUiPlugin.errorDialog(getShell(), exception, true);
        }
    }

    /**
     * Returns the dialog settings section for the properties table.
     *
     * @return the dialog settings
     */
    private static IDialogSettings getTableSettings() {
        final String concreteViewId = ResolvablePropertiesDialog.class.getName();

        final IDialogSettings workbenchSettings =
            CheckstyleUiPlugin.getDefaultPlugin().getDialogSettings();
        IDialogSettings settings = workbenchSettings.getSection(concreteViewId);

        if (settings == null) {
            settings = workbenchSettings.addNewSection(concreteViewId);
        }

        return settings;
    }

}
