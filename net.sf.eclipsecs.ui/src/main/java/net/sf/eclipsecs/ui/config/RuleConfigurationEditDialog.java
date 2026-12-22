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

import java.util.Map;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.osgi.service.prefs.BackingStoreException;

import net.sf.eclipsecs.core.config.Module;
import net.sf.eclipsecs.core.config.Severity;
import net.sf.eclipsecs.core.config.meta.MetadataFactory;
import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.CheckstyleUiPluginPrefs;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.util.SwtUtil;

/**
 * Edit dialog for property values.
 */
public class RuleConfigurationEditDialog extends TitleAreaDialog {

    /** Number of columns of the button bar. */
    private static final int BUTTON_BAR_NUM_COLUMNS = 3;

    /** The rule being edited. */
    private final Module rule;
    /** The dialog title. */
    private final String title;
    /** Whether the dialog is read-only. */
    private final boolean readonly;

    /** The general settings tab. */
    private RuleConfigurationEditDialogGeneralSettings generalSettings;
    /** The advanced settings tab. */
    private RuleConfigurationEditDialogAdvancedSettings advancedSettings;

    /**
     * Constructor.
     *
     * @param parent
     *            Parent shell.
     * @param rule
     *            Rule being edited.
     * @param readonly
     *            whether the dialog is read-only
     * @param title
     *            the dialog title
     */
    public RuleConfigurationEditDialog(Shell parent, Module rule, boolean readonly, String title) {
        super(parent);
        setShellStyle(getShellStyle() | SWT.RESIZE);
        setHelpAvailable(false);
        this.rule = rule;
        this.readonly = readonly;
        this.title = title;
    }

    @Override
    protected Control createDialogArea(Composite parent) {
        final Composite composite = (Composite) super.createDialogArea(parent);

        final TabFolder mMainTab = new TabFolder(composite, SWT.NULL);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(mMainTab);

        generalSettings =
            new RuleConfigurationEditDialogGeneralSettings(mMainTab, SWT.NULL, rule, readonly);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(generalSettings);

        advancedSettings =
            new RuleConfigurationEditDialogAdvancedSettings(mMainTab, SWT.NULL, rule, readonly);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(advancedSettings);

        final TabItem mainItem = new TabItem(mMainTab, SWT.NULL);
        mainItem.setControl(generalSettings);
        mainItem.setText(Messages.RuleConfigurationEditDialog_tabGeneral);

        final TabItem advancedItem = new TabItem(mMainTab, SWT.NULL);
        advancedItem.setControl(advancedSettings);
        advancedItem.setText(Messages.RuleConfigurationEditDialog_tabAdvanced);

        initialize();
        return composite;
    }

    @Override
    protected Control createButtonBar(Composite parent) {
        final Composite composite = new Composite(parent, SWT.NONE);
        GridLayoutFactory.swtDefaults().numColumns(BUTTON_BAR_NUM_COLUMNS).margins(0, 0)
            .applyTo(composite);
        GridDataFactory.create(GridData.FILL_HORIZONTAL).applyTo(composite);

        final Button mBtnTranslate = new Button(composite, SWT.CHECK);
        mBtnTranslate.setText(Messages.RuleConfigurationEditDialog_btnTranslateTokens);
        GridDataFactory.swtDefaults()
            .indent(convertHorizontalDLUsToPixels(IDialogConstants.HORIZONTAL_MARGIN), 0)
            .applyTo(mBtnTranslate);

        // Init the translate tokens preference
        mBtnTranslate.setSelection(
            CheckstyleUiPluginPrefs.getBoolean(CheckstyleUiPluginPrefs.PREF_TRANSLATE_TOKENS));
        mBtnTranslate.addSelectionListener(SelectionListener.widgetSelectedAdapter(event -> {
            // store translation preference
            try {
                CheckstyleUiPluginPrefs.setBoolean(CheckstyleUiPluginPrefs.PREF_TRANSLATE_TOKENS,
                    ((Button) event.widget).getSelection());
            }
            catch (BackingStoreException exception) {
                CheckstyleLog.log(exception);
            }
        }));

        final Button mBtnSort = new Button(composite, SWT.CHECK);
        mBtnSort.setText(Messages.RuleConfigurationEditDialog_btnSortTokens);
        GridDataFactory.swtDefaults()
            .indent(convertHorizontalDLUsToPixels(IDialogConstants.HORIZONTAL_MARGIN), 0)
            .applyTo(mBtnSort);

        // Init the sort tokens preference
        mBtnSort.setSelection(
            CheckstyleUiPluginPrefs.getBoolean(CheckstyleUiPluginPrefs.PREF_SORT_TOKENS));
        mBtnSort.addSelectionListener(SelectionListener.widgetSelectedAdapter(event -> {
            // store translation preference
            try {
                CheckstyleUiPluginPrefs.setBoolean(CheckstyleUiPluginPrefs.PREF_SORT_TOKENS,
                    ((Button) event.widget).getSelection());
            }
            catch (BackingStoreException exception) {
                CheckstyleLog.log(exception);
            }
        }));

        final Control buttonBar = super.createButtonBar(composite);
        GridDataFactory.create(GridData.FILL_HORIZONTAL).align(SWT.END, SWT.CENTER)
            .applyTo(buttonBar);

        return composite;
    }

    @Override
    protected void createButtonsForButtonBar(Composite parent) {

        final Button defautlt = createButton(parent, IDialogConstants.BACK_ID,
            Messages.RuleConfigurationEditDialog_btnDefaul, false);
        defautlt.setEnabled(!readonly);

        // create OK and Cancel buttons by default
        createButton(parent, IDialogConstants.OK_ID, IDialogConstants.OK_LABEL, true);
        createButton(parent, IDialogConstants.CANCEL_ID, IDialogConstants.CANCEL_LABEL, false);
    }

    /**
     * Initializes the dialog title, message and image.
     */
    private void initialize() {

        this.setTitle(
            NLS.bind(Messages.RuleConfigurationEditDialog_titleRuleConfigEditor, rule.getName()));
        if (readonly) {
            this.setMessage(Messages.RuleConfigurationEditDialog_msgReadonlyModule);
        }
        else {
            this.setMessage(Messages.RuleConfigurationEditDialog_msgEditRuleConfig);
        }

        // set the logo
        this.setTitleImage(CheckstyleUiPluginImages.PLUGIN_LOGO.getImage());
    }

    @Override
    protected void buttonPressed(int buttonId) {
        if (IDialogConstants.BACK_ID == buttonId) {

            if (MessageDialog.openConfirm(getShell(),
                Messages.RuleConfigurationEditDialog_titleRestoreDefault,
                Messages.RuleConfigurationEditDialog_msgRestoreDefault)) {

                if (rule.getMetaData().hasSeverity()) {
                    generalSettings.setSeverity(rule.getMetaData().defaultSeverity());
                    advancedSettings.resetComment();
                }

                // restore the default value for the properties
                generalSettings.restoreProperties();
            }
        }
        else {
            super.buttonPressed(buttonId);
        }
    }

    /**
     * OK button was selected.
     */
    @Override
    protected void okPressed() {
        //
        // Get the selected severity level.
        //
        Severity severity = rule.getSeverity();
        try {
            severity = generalSettings.getSeverity();
        }
        catch (IllegalArgumentException exception) {
            CheckstyleLog.log(exception);
        }

        // Get the comment.
        final String comment = StringUtils.trimToNull(advancedSettings.getComment());

        // Get the id
        final String id = StringUtils.trimToNull(advancedSettings.getId());

        // Get the custom message
        for (Map.Entry<String, String> entry : advancedSettings.getCustomMessages().entrySet()) {

            final String msgKey = entry.getKey();

            String standardMessage = MetadataFactory.getStandardMessage(msgKey,
                rule.getMetaData().identity().internalName());
            if (standardMessage == null) {
                standardMessage = "";
            }

            final String message = StringUtils.trimToNull(entry.getValue());
            if (message != null && !message.equals(standardMessage)) {
                rule.getCustomMessages().put(msgKey, message);
            }
            else {
                rule.getCustomMessages().remove(msgKey);
            }
        }

        //
        // Build a new collection of configuration properties.
        //
        // Note: if the rule does not have any configuration properties then
        // skip over the populating of the config property hash map.
        //
        final Optional<String> widgetValiationError = generalSettings.validatePropertyWidgets();
        if (widgetValiationError.isPresent()) {
            setErrorMessage(widgetValiationError.get());
        }
        else {
            // If we made it this far then all of the user input validated and we
            // can
            // update the final rule with the values the user entered.
            rule.setSeverity(severity);
            rule.setComment(comment);
            rule.setId(id);
            super.okPressed();
        }
    }

    @Override
    public void create() {
        super.create();

        // add resize support - for each different module the settings will be
        // stored separately
        SwtUtil.addResizeSupport(this, CheckstyleUiPlugin.getDefaultPlugin().getDialogSettings(),
            RuleConfigurationEditDialog.class.getName() + "#"
                + rule.getMetaData().identity().internalName());
    }

    /**
     * Over-rides method from Window to configure the shell (e.g. the enclosing window).
     */
    @Override
    protected void configureShell(Shell shell) {
        super.configureShell(shell);

        shell.setText(title);
    }

}
