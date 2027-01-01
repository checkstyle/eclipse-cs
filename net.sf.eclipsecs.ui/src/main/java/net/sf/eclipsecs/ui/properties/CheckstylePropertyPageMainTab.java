///////////////////////////////////////////////////////////////////////////////////////////////
//
// Copyright (C) 2003-2023 the original author or authors.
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

package net.sf.eclipsecs.ui.properties;

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.MessageDialogWithToggle;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.CheckstyleUiPluginPrefs;
import net.sf.eclipsecs.ui.Messages;

/**
 * Main tab of the checkstyle property page, providing controls to enable checkstyle, toggle the
 * simple configuration and to edit the file sets and filters of the project.
 *
 */
public final class CheckstylePropertyPageMainTab extends Composite {

    /** The property page context. */
    private final PropertyPageContext propertyPageContext;
    /** The checkbox for simple configuration. */
    private final Button chkSimpleConfig;
    /** The checkbox to enable checkstyle. */
    private final Button chkEnable;
    /** The container for file sets editor. */
    private final Composite fileSetsContainer;

    /** The file sets editor. */
    private FileSetsEditor fileSetsEditor;

    /**
     * Creates the main tab of the checkstyle property page.
     *
     * @param parent
     *            the parent composite
     * @param style
     *            the widget style
     * @param propertyPageContext
     *            the property page context
     * @param checkstyleInitiallyActivated
     *            whether checkstyle is initially activated
     */
    public CheckstylePropertyPageMainTab(Composite parent, int style,
        PropertyPageContext propertyPageContext, boolean checkstyleInitiallyActivated) {
        super(parent, style);
        this.propertyPageContext = propertyPageContext;

        GridLayoutFactory.fillDefaults().numColumns(2).applyTo(this);

        // create the checkbox to enable/disable checkstyle
        this.chkEnable = new Button(this, SWT.CHECK);
        this.chkEnable.setText(Messages.CheckstylePropertyPage_btnActivateCheckstyle);
        this.chkEnable.setSelection(checkstyleInitiallyActivated);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(chkEnable);

        // create the checkbox to enable/disable the simple configuration
        this.chkSimpleConfig = new Button(this, SWT.CHECK);
        this.chkSimpleConfig.setText(Messages.CheckstylePropertyPage_btnUseSimpleConfig);
        this.chkSimpleConfig.addSelectionListener(new ChkSimpleConfigController());
        this.chkSimpleConfig.setSelection(propertyPageContext.configuration().isUseSimpleConfig());
        GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).applyTo(chkSimpleConfig);

        // create the checkbox for formatter syncing
        final Button mChkSyncFormatter = new Button(this, SWT.CHECK);
        mChkSyncFormatter.setText(Messages.CheckstylePropertyPage_btnSyncFormatter);
        mChkSyncFormatter.addSelectionListener(SelectionListener.widgetSelectedAdapter(event -> {
            propertyPageContext.configuration().setSyncFormatter(mChkSyncFormatter.getSelection());
        }));
        mChkSyncFormatter.setSelection(propertyPageContext.configuration().isSyncFormatter());
        GridDataFactory.fillDefaults().grab(true, false).applyTo(mChkSyncFormatter);

        // create the configuration area
        fileSetsContainer = new Composite(this, SWT.NULL);
        GridDataFactory.fillDefaults().grab(true, true).span(2, 1).applyTo(fileSetsContainer);
        createFileSetsArea();

        // create the filter area
        final Control filterArea = new FilterSettings(this, SWT.NONE,
            propertyPageContext.configuration().getProject(),
            propertyPageContext.configuration().getFilters(), propertyPageContext.updateButtons());
        GridDataFactory.fillDefaults().grab(true, true).span(2, 1).applyTo(filterArea);
    }

    /**
     * Returns whether checkstyle is enabled on the property page.
     *
     * @return whether checkstyle is enabled
     */
    public boolean isCheckstyleEnabled() {
        return chkEnable.getSelection();
    }

    /**
     * Refreshes the file sets editor.
     */
    public void refreshFileSetEditor() {
        fileSetsEditor.refresh();
    }

    /**
     * Creates the file sets area.
     */
    private void createFileSetsArea() {
        final Control[] controls = fileSetsContainer.getChildren();
        for (Control control : controls) {
            control.dispose();
        }

        this.fileSetsEditor = FileSetsEditorFactory.createEditor(getShell(), propertyPageContext,
            propertyPageContext.configuration().isUseSimpleConfig());
        fileSetsEditor.setFileSets(propertyPageContext.configuration().getFileSets());

        fileSetsEditor.createContents(fileSetsContainer);

        fileSetsContainer.setLayout(new FillLayout());
    }

    /**
     * Selection adapter that toggles the simple configuration mode and recreates the file sets
     * editor accordingly.
     *
     */
    private final class ChkSimpleConfigController extends SelectionAdapter {

        /**
         * Creates a new instance.
         */
        private ChkSimpleConfigController() {
        }

        @Override
        public void widgetSelected(SelectionEvent e) {
            propertyPageContext.configuration().setUseSimpleConfig(chkSimpleConfig.getSelection());

            final boolean showWarning =
                CheckstyleUiPluginPrefs.getBoolean(CheckstyleUiPluginPrefs.PREF_FILESET_WARNING);
            if (showWarning && propertyPageContext.configuration().isUseSimpleConfig()) {
                final MessageDialogWithToggle dialog = new MessageDialogWithToggle(getShell(),
                    Messages.CheckstylePropertyPage_titleWarnFilesets, null,
                    Messages.CheckstylePropertyPage_msgWarnFilesets, MessageDialog.WARNING,
                    new String[] {
                        IDialogConstants.OK_LABEL,
                    }, 0, Messages.CheckstylePropertyPage_mgsWarnFileSetNagOption, showWarning) {
                    /**
                     * Overwritten because we don't want to store which button the user pressed but
                     * the state of the toggle.
                     */
                    @Override
                    protected void buttonPressed(int buttonId) {
                        getPrefStore().setValue(getPrefKey(), getToggleState());
                        setReturnCode(buttonId);
                        close();
                    }

                };
                dialog.setPrefStore(CheckstyleUiPlugin.getDefaultPlugin().getPreferenceStore());
                dialog.setPrefKey(CheckstyleUiPluginPrefs.PREF_FILESET_WARNING);
                dialog.open();

            }

            createFileSetsArea();
            fileSetsContainer.redraw();
            fileSetsContainer.update();
            fileSetsContainer.layout();
        }

    }

}
