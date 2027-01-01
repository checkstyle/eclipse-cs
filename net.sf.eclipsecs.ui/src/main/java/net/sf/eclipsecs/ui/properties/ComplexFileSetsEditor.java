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

import java.util.List;

import org.eclipse.jface.viewers.CheckStateChangedEvent;
import org.eclipse.jface.viewers.ITableLabelProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;

import net.sf.eclipsecs.core.projectconfig.FileSet;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.config.CheckConfigurationLabelProvider;

/**
 * Property page.
 */
public class ComplexFileSetsEditor implements FileSetsEditor {

    /** The property page context. */
    private final PropertyPageContext propertyPageContext;
    /** The editor view. */
    private ComplexFileSetsEditorView editorView;
    /** The shell. */
    private Shell shell;
    /** The list of file sets. */
    private List<FileSet> fileSets;

    /**
     * Creates the ComplexFileSetsEditor.
     *
     * @param propertyPageContext
     *            the property page context
     */
    public ComplexFileSetsEditor(PropertyPageContext propertyPageContext) {
        this.propertyPageContext = propertyPageContext;
    }

    @Override
    public void setFileSets(List<FileSet> fileSets) {
        this.fileSets = fileSets;

    }

    @Override
    public List<FileSet> getFileSets() {
        return fileSets;
    }

    @Override
    public Control createContents(Composite parent) {
        this.shell = parent.getShell();

        editorView = new ComplexFileSetsEditorView(parent, SWT.NONE, this::changeEnabledState,
            this::editFileSet, this::addFileSet, this::removeFileSet, fileSets);

        return editorView;
    }

    @Override
    public void refresh() {
        // NOOP
    }

    /**
     * Opens a dialog to create a new file set and adds it to the list.
     */
    private void addFileSet() {
        try {
            final FileSetEditDialog dialog =
                new FileSetEditDialog(shell, null, propertyPageContext);
            if (Window.OK == dialog.open()) {
                final FileSet fileSet = dialog.getFileSet();
                fileSets.add(fileSet);
                editorView.refresh();
                editorView.setChecked(fileSet, fileSet.isEnabled());

                propertyPageContext.updateButtons();
            }
        }
        catch (CheckstylePluginException exception) {
            CheckstyleUiPlugin.errorDialog(shell,
                NLS.bind(Messages.errorFailedAddFileset, exception.getMessage()), exception, true);
        }
    }

    /**
     * Opens a dialog to edit the given file set and updates it in the list.
     *
     * @param fileSet
     *            the file set to edit
     */
    private void editFileSet(FileSet fileSet) {
        if (fileSet != null) {
            try {
                final FileSetEditDialog dialog =
                    new FileSetEditDialog(shell, new FileSet(fileSet), propertyPageContext);
                if (Window.OK == dialog.open()) {
                    final FileSet newFileSet = dialog.getFileSet();
                    fileSets.remove(fileSet);
                    fileSets.add(newFileSet);
                    editorView.refresh();
                    editorView.setChecked(newFileSet, newFileSet.isEnabled());

                    propertyPageContext.updateButtons();
                }
            }
            catch (CheckstylePluginException exception) {
                CheckstyleUiPlugin.errorDialog(shell,
                    NLS.bind(Messages.errorFailedEditFileset, exception.getMessage()),
                    exception, true);
            }
        }
    }

    /**
     * Removes the given file set from the list.
     *
     * @param fileSet
     *            the file set to remove
     */
    private void removeFileSet(FileSet fileSet) {
        if (fileSet != null) {
            fileSets.remove(fileSet);
            editorView.refresh();
            propertyPageContext.updateButtons();
        }
    }

    /**
     * Updates the enabled state of the file set whose checked state changed.
     *
     * @param event
     *            the check state change event
     */
    private void changeEnabledState(CheckStateChangedEvent event) {
        if (event.getElement() instanceof FileSet) {
            final FileSet fileSet = (FileSet) event.getElement();
            fileSet.setEnabled(event.getChecked());
            editorView.refresh();
        }
    }

    /**
     * Provides the labels for the FileSet list display.
     */
    public static final class FileSetLabelProvider extends LabelProvider
        implements ITableLabelProvider {

        /** The singleton instance. */
        public static final FileSetLabelProvider INSTANCE = new FileSetLabelProvider();

        /**
         * Creates the singleton file set label provider.
         */
        private FileSetLabelProvider() {

        }

        @Override
        public String getColumnText(Object element, int columnIndex) {
            final String columnText;
            if (element instanceof final FileSet fileSet) {
                columnText = switch (columnIndex) {
                    case 0 -> new String();
                    case 1 -> fileSet.getName();
                    case 2 -> {
                        final String text;
                        if (fileSet.getCheckConfig() != null) {
                            text = CheckConfigurationLabelProvider.INSTANCE
                                .getText(fileSet.getCheckConfig());
                        }
                        else {
                            text = "";
                        }
                        yield text;
                    }
                    default -> element.toString();
                };
            }
            else {
                columnText = element.toString();
            }
            return columnText;
        }

        @Override
        public Image getColumnImage(Object element, int columnIndex) {
            return null;
        }

    }

    /**
     * Sorts CheckConfiguration objects into their display order.
     */
    public static final class FileSetViewerSorter extends ViewerComparator {

        /** The singleton instance. */
        public static final FileSetViewerSorter INSTANCE = new FileSetViewerSorter();

        /**
         * Creates the singleton file set viewer sorter.
         */
        private FileSetViewerSorter() {

        }

        @Override
        public int compare(Viewer viewer, Object e1, Object e2) {
            int result = 0;

            if (e1 instanceof FileSet && e2 instanceof FileSet) {
                final FileSet fileSet1 = (FileSet) e1;
                final FileSet fileSet2 = (FileSet) e2;

                final String name1 = fileSet1.getName();
                final String name2 = fileSet2.getName();

                result = name1.compareTo(name2);
            }

            return result;
        }

    }

}
