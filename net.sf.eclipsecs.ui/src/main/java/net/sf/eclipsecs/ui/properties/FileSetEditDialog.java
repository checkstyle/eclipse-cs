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

package net.sf.eclipsecs.ui.properties;

import java.util.LinkedList;
import java.util.List;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;

import net.sf.eclipsecs.core.config.CheckConfigurationWorkingCopy;
import net.sf.eclipsecs.core.projectconfig.FileMatchPattern;
import net.sf.eclipsecs.core.projectconfig.FileSet;
import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.config.CheckConfigurationConfigureDialog;
import net.sf.eclipsecs.ui.properties.FileMatchPatternControl.FileMatchPatternControlCallbacks;
import net.sf.eclipsecs.ui.properties.FileSetEditDialogMatchedFilesPreview.FileSetEditDialogMatchedFilesPreviewFilter;
import net.sf.eclipsecs.ui.util.SwtUtil;

/**
 * Dialog to edit a file set of the project configuration, including its file match patterns and a
 * preview of the matched files.
 *
 */
public final class FileSetEditDialog extends TitleAreaDialog {

    /** The default file match pattern. */
    private static final String DEFAULT_PATTERN = ".java$";

    /** The property page context. */
    private final PropertyPageContext propertyPageContext;
    /** The file set being edited. */
    private FileSet fileSet;
    /** Flag indicating whether a new file set is being created. */
    private boolean isCreatingNewFileset;
    /** The dialog view. */
    private FileSetEditDialogView dialogView;

    /**
     * Constructor for SamplePropertyPage.
     *
     * @param parent
     *            the parent shell
     * @param fileSet
     *            the file set
     * @param propertyPageContext
     *            the property page context
     * @throws CheckstylePluginException
     *             an unexpected exception occurred
     */
    FileSetEditDialog(Shell parent, FileSet fileSet, PropertyPageContext propertyPageContext)
            throws CheckstylePluginException {
        super(parent);
        setShellStyle(getShellStyle() | SWT.RESIZE);
        setHelpAvailable(false);
        this.fileSet = fileSet;
        this.propertyPageContext = propertyPageContext;

        if (fileSet == null) {
            this.fileSet = new FileSet();
            this.fileSet.getFileMatchPatterns().add(new FileMatchPattern(DEFAULT_PATTERN));
            isCreatingNewFileset = true;
        }

    }

    /**
     * Returns the file set edited by the dialog.
     *
     * @return the edited file set
     */
    public FileSet getFileSet() {
        return fileSet;
    }

    @Override
    protected Control createDialogArea(Composite parent) {
        final Composite composite = (Composite) super.createDialogArea(parent);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(composite);
        final FileMatchPatternControlCallbacks callbacks = new FileMatchPatternControlCallbacks(
            this::editFileMatchPattern, this::refreshMatchArea, this::addFileMatchPattern,
            this::removeFileMatchPattern, this::upFileMatchPattern, this::downFileMatchPattern);
        dialogView = new FileSetEditDialogView(composite, SWT.NONE, callbacks,
            new FileSetEditDialogMatchedFilesPreviewFilter(fileSet),
            propertyPageContext.project().getName(), fileSet::setCheckConfig,
            this::configureFileSetConfig);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(dialogView);

        // init the data
        initializeControls();

        return composite;
    }

    /**
     * Initializes the controls with their data.
     */
    private void initializeControls() {

        // init the check configuration combo
        dialogView.setProjectConfiguration(propertyPageContext.configuration());

        this.setTitleImage(CheckstyleUiPluginImages.PLUGIN_LOGO.getImage());
        this.setMessage(Messages.FileSetEditDialog_message);

        if (isCreatingNewFileset) {
            this.setTitle(Messages.FileSetEditDialog_titleCreate);
        }
        else {
            this.setTitle(Messages.FileSetEditDialog_titleEdit);
        }

        dialogView.setFileSet(fileSet);

        // init the test area
        getShell().getDisplay().asyncExec(() -> {
            try {
                dialogView.setProjectFiles(getFiles(propertyPageContext.project()));
            }
            catch (CoreException exception) {
                CheckstyleLog.log(exception);
            }
        });

    }

    @Override
    public void create() {
        super.create();

        SwtUtil.addResizeSupport(this, CheckstyleUiPlugin.getDefaultPlugin().getDialogSettings(),
            FileSetEditDialog.class.getName());
    }

    /**
     * Over-rides method from Window to configure the shell (e.g. the enclosing window).
     */
    @Override
    protected void configureShell(Shell shell) {
        super.configureShell(shell);
        shell.setText(Messages.FileSetEditDialog_titleFilesetEditor);
    }

    @Override
    protected void okPressed() {
        //
        // Get the FileSet name.
        //
        final String name = dialogView.getFileSetName();
        if (name == null || name.trim().length() <= 0) {
            this.setErrorMessage(Messages.FileSetEditDialog_msgNoFilesetName);
        }
        else {
            //
            // Get the CheckConfiguration.
            //
            if (fileSet.getCheckConfig() == null) {
                this.setErrorMessage(Messages.FileSetEditDialog_noCheckConfigSelected);
            }
            else {
                fileSet.setName(name);
                super.okPressed();
            }
        }
    }

    /**
     * Opens a dialog to create a new file match pattern and adds it to the file set.
     */
    private void addFileMatchPattern() {
        final FileMatchPatternEditDialog dialog = new FileMatchPatternEditDialog(getShell(), null);
        if (Window.OK == dialog.open()) {

            final FileMatchPattern pattern = dialog.getPattern();

            fileSet.getFileMatchPatterns().add(pattern);
            dialogView.refreshFileMatchPatternTable();
        }
    }

    /**
     * Opens a dialog to edit the given file match pattern and replaces it in the file set.
     *
     * @param pattern
     *            the file match pattern to edit
     */
    private void editFileMatchPattern(FileMatchPattern pattern) {
        if (pattern != null) {
            final FileMatchPatternEditDialog dialog =
                new FileMatchPatternEditDialog(getShell(), new FileMatchPattern(pattern));

            if (Window.OK == dialog.open()) {

                final FileMatchPattern editedPattern = dialog.getPattern();
                fileSet.getFileMatchPatterns()
                    .set(fileSet.getFileMatchPatterns().indexOf(pattern), editedPattern);
                dialogView.refreshFileMatchPatternTable();
            }
        }
    }

    /**
     * Removes the given file match pattern from the file set.
     *
     * @param pattern
     *            the file match pattern to remove
     */
    private void removeFileMatchPattern(FileMatchPattern pattern) {
        if (pattern != null) {
            fileSet.getFileMatchPatterns().remove(pattern);
            dialogView.refreshFileMatchPatternTable();
        }
    }

    /**
     * Moves the given file match pattern one position up in the file set.
     *
     * @param pattern
     *            the file match pattern to move up
     */
    private void upFileMatchPattern(FileMatchPattern pattern) {
        if (pattern != null) {
            final int index = fileSet.getFileMatchPatterns().indexOf(pattern);
            if (index > 0) {
                fileSet.getFileMatchPatterns().remove(pattern);
                fileSet.getFileMatchPatterns().add(index - 1, pattern);
                dialogView.refreshFileMatchPatternTable();
            }
        }
    }

    /**
     * Moves the given file match pattern one position down in the file set.
     *
     * @param pattern
     *            the file match pattern to move down
     */
    private void downFileMatchPattern(FileMatchPattern pattern) {
        if (pattern != null) {
            final int index = fileSet.getFileMatchPatterns().indexOf(pattern);
            if (index >= 0 && index < fileSet.getFileMatchPatterns().size() - 1) {
                fileSet.getFileMatchPatterns().remove(pattern);
                if (index < fileSet.getFileMatchPatterns().size() - 1) {
                    fileSet.getFileMatchPatterns().add(index + 1, pattern);
                }
                else {
                    fileSet.getFileMatchPatterns().add(pattern);
                }

                dialogView.refreshFileMatchPatternTable();
            }
        }
    }

    /**
     * Refreshes the match area displaying the files matched by the current patterns.
     */
    private void refreshMatchArea() {
        dialogView.refreshMatchArea();
    }

    /**
     * Opens a dialog to configure the check configuration of the file set.
     */
    private void configureFileSetConfig() {
        final CheckConfigurationWorkingCopy config =
            (CheckConfigurationWorkingCopy) fileSet.getCheckConfig();
        if (config != null) {
            try {
                config.getCheckstyleConfiguration();

                final CheckConfigurationConfigureDialog dialog =
                    new CheckConfigurationConfigureDialog(getShell(), config);
                dialog.setBlockOnOpen(true);
                dialog.open();

            }
            catch (CheckstylePluginException exception) {
                CheckstyleUiPlugin.warningDialog(getShell(),
                    NLS.bind(Messages.CheckstylePreferencePage_msgProjectRelativeConfigNoFound,
                        propertyPageContext.project(), config.getLocation()),
                    exception);
            }
        }
    }

    /**
     * Recursively collects all files contained in the given container.
     *
     * @param container
     *            the container to collect files from
     * @return the list of files found in the container
     * @throws CoreException
     *             an error occurred while accessing the container members
     */
    private static List<IFile> getFiles(IContainer container) throws CoreException {
        final LinkedList<IFile> files = new LinkedList<>();
        final LinkedList<IFolder> folders = new LinkedList<>();

        final IResource[] children = container.members();
        for (IResource child : children) {
            final int childType = child.getType();
            if (childType == IResource.FILE) {
                files.add((IFile) child);
            }
            else if (childType == IResource.FOLDER) {
                folders.add((IFolder) child);
            }
        }

        //
        // Get the files from the sub-folders.
        //
        for (IFolder folder : folders) {
            files.addAll(getFiles(folder));
        }

        return files;
    }

}
