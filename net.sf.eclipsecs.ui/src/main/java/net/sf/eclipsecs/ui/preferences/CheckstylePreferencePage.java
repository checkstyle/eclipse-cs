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

package net.sf.eclipsecs.ui.preferences;

import java.util.Collection;

import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialogWithToggle;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Group;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.osgi.service.prefs.BackingStoreException;

import net.sf.eclipsecs.core.CheckstylePluginPrefs;
import net.sf.eclipsecs.core.builder.CheckstyleBuilder;
import net.sf.eclipsecs.core.config.CheckConfigurationFactory;
import net.sf.eclipsecs.core.config.CheckConfigurationWorkingSet;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.CheckstyleUiPluginPrefs;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.config.CheckConfigurationWorkingSetEditor;

/**
 * This class represents a preference page that is contributed to the Preferences dialog.
 *
 * <p>
 * This page is used to modify preferences only. They are stored in the preference store that
 * belongs to the main plug-in class. That way, preferences can be accessed directly via the
 * preference store.
 * </p>
 */
public class CheckstylePreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

    /** The working set of check configurations. */
    private final CheckConfigurationWorkingSet workingSet;
    /** The general settings composite. */
    private CheckstylePreferencePageGeneralSettings generalSettings;
    /** Flag indicating whether all projects need a rebuild. */
    private boolean rebuildAll;

    /**
     * Constructor.
     */
    public CheckstylePreferencePage() {
        setPreferenceStore(CheckstyleUiPlugin.getDefaultPlugin().getPreferenceStore());

        workingSet = CheckConfigurationFactory.newWorkingSet();
        noDefaultAndApplyButton();
    }

    @Override
    public Control createContents(Composite ancestor) {
        final Control header = new CheckstylePreferencePageHeader(ancestor, SWT.NONE);
        GridDataFactory.fillDefaults().applyTo(header);

        this.generalSettings = new CheckstylePreferencePageGeneralSettings(ancestor, SWT.NONE,
            () -> rebuildAll = true);
        GridDataFactory.fillDefaults().applyTo(generalSettings);

        final Composite configComposite = createCheckConfigContents(ancestor);
        GridDataFactory.fillDefaults().applyTo(configComposite);

        return configComposite;
    }

    /**
     * Creates the content regarding the management of check configurations.
     *
     * @param parent
     *            the parent composite
     * @return the configuration area
     */
    private Composite createCheckConfigContents(Composite parent) {
        final Group configComposite = new Group(parent, SWT.NULL);
        configComposite.setText(Messages.CheckstylePreferencePage_titleCheckConfigs);
        GridLayoutFactory.fillDefaults().applyTo(configComposite);

        final Composite editor =
            new CheckConfigurationWorkingSetEditor(configComposite, SWT.NONE, workingSet);
        GridDataFactory.fillDefaults().grab(true, true).applyTo(editor);

        return configComposite;
    }

    @Override
    public void init(IWorkbench workbench) {
    }

    @Override
    public boolean performOk() {
        try {
            //
            // Save the check configurations.
            //
            workingSet.store();

            CheckstylePluginPrefs.setString(CheckstylePluginPrefs.PREF_LOCALE_LANGUAGE,
                generalSettings.getLanguageIf());

            //
            // Save the general preferences.
            //
            CheckstyleUiPluginPrefs.setString(CheckstyleUiPluginPrefs.PREF_ASK_BEFORE_REBUILD,
                generalSettings.getRebuildIfNeeded());

            //
            // fileset warning preference
            //
            final boolean warnFileSetsNow = generalSettings.getWarnBeforeLosingFilesets();
            CheckstyleUiPluginPrefs.setBoolean(CheckstyleUiPluginPrefs.PREF_FILESET_WARNING,
                warnFileSetsNow);

            //
            // Include rule names preference.
            //
            final boolean includeRuleNamesHasChanged =
                updateBooleanPreference(generalSettings.getIncludeRuleNames(),
                    CheckstylePluginPrefs.PREF_INCLUDE_RULE_NAMES);

            //
            // Include module id preference.
            //
            final boolean includeModuleIdHasChanged =
                updateBooleanPreference(generalSettings.getIncludeModuleIdButton(),
                    CheckstylePluginPrefs.PREF_INCLUDE_MODULE_IDS);

            //
            // Limit markers preference
            //

            final boolean limitMarkersHasChanged =
                updateBooleanPreference(generalSettings.getLimitCheckstyleMarkers(),
                    CheckstylePluginPrefs.PREF_LIMIT_MARKERS_PER_RESOURCE);

            final int markerLimitNow = Integer.parseInt(generalSettings.getTxtMarkerLimit());
            final int markerLimitOriginal =
                CheckstylePluginPrefs.getInt(CheckstylePluginPrefs.PREF_MARKER_AMOUNT_LIMIT);
            CheckstylePluginPrefs.setInt(CheckstylePluginPrefs.PREF_MARKER_AMOUNT_LIMIT,
                markerLimitNow);
            final boolean markerLimitHasChanged = markerLimitNow != markerLimitOriginal;

            //
            // Include background build preference.
            //
            final boolean runInBackgroundNow = generalSettings.getBackgroundFullBuild();
            CheckstylePluginPrefs.setBoolean(CheckstylePluginPrefs.PREF_BACKGROUND_FULL_BUILD,
                runInBackgroundNow);

            // See if all projects need rebuild
            final boolean needRebuildAllProjects =
                needRebuildAllProjects(includeRuleNamesHasChanged, includeModuleIdHasChanged,
                    limitMarkersHasChanged, markerLimitHasChanged);

            // Get projects that need rebuild considering the changes
            final Collection<IProject> projectsToBuild = workingSet.getAffectedProjects();

            if (needRebuildAllProjects || !projectsToBuild.isEmpty()) {
                final String promptRebuildPref = CheckstyleUiPluginPrefs
                    .getString(CheckstyleUiPluginPrefs.PREF_ASK_BEFORE_REBUILD);

                boolean rebuild = MessageDialogWithToggle.ALWAYS.equals(promptRebuildPref);

                //
                // Prompt for rebuild
                //
                if (MessageDialogWithToggle.PROMPT.equals(promptRebuildPref)) {

                    final MessageDialogWithToggle dialog =
                        MessageDialogWithToggle.openYesNoQuestion(getShell(),
                            Messages.CheckstylePreferencePage_titleRebuild,
                            Messages.CheckstylePreferencePage_msgRebuild,
                            Messages.CheckstylePreferencePage_nagRebuild, false,
                            CheckstyleUiPlugin.getDefaultPlugin().getPreferenceStore(),
                            CheckstyleUiPluginPrefs.PREF_ASK_BEFORE_REBUILD);

                    rebuild = dialog.getReturnCode() == IDialogConstants.YES_ID;
                }

                if (rebuild) {
                    try {
                        if (needRebuildAllProjects) {
                            CheckstyleBuilder.buildAllProjects();
                        }
                        else {
                            CheckstyleBuilder.buildProjects(projectsToBuild);
                        }

                    }
                    catch (CheckstylePluginException exception) {
                        CheckstyleUiPlugin.errorDialog(getShell(),
                            NLS.bind(Messages.errorFailedRebuild, exception.getMessage()),
                            exception, true);
                    }
                }
            }
        }
        catch (CheckstylePluginException | BackingStoreException exception) {
            CheckstyleUiPlugin.errorDialog(getShell(),
                NLS.bind(Messages.errorFailedSavePreferences,
                    exception.getLocalizedMessage()), exception, true);
        }

        return true;
    }

    /**
     * Updates the boolean preference with the given selection.
     *
     * @param selection
     *            the new value of the preference
     * @param preference
     *            the key of the preference to update
     * @return true if the preference value changed, false otherwise
     * @throws BackingStoreException
     *             if the preference could not be stored
     */
    private static boolean updateBooleanPreference(boolean selection, String preference)
            throws BackingStoreException {
        final boolean original = CheckstylePluginPrefs.getBoolean(preference);
        CheckstylePluginPrefs.setBoolean(preference, selection);
        return selection != original;
    }

    /**
     * Determines whether all projects need to be rebuilt after the preference change.
     *
     * @param includeRuleNamesHasChanged
     *            whether the {@code includeRuleNames} preference changed
     * @param includeModuleIdHasChanged
     *            whether the {@code includeModuleId} preference changed
     * @param limitMarkersHasChanged
     *            whether the {@code limitMarkers} preference changed
     * @param markerLimitHasChanged
     *            whether the {@code markerLimit} preference changed
     * @return true if any relevant preference changed or a full rebuild is required
     */
    private boolean needRebuildAllProjects(boolean includeRuleNamesHasChanged,
        boolean includeModuleIdHasChanged, boolean limitMarkersHasChanged,
        boolean markerLimitHasChanged) {
        return includeRuleNamesHasChanged || includeModuleIdHasChanged || limitMarkersHasChanged
            || markerLimitHasChanged || rebuildAll;
    }

}
