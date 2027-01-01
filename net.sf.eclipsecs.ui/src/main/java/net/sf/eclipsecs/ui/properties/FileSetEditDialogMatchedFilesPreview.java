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

import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerFilter;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.ui.model.WorkbenchLabelProvider;

import net.sf.eclipsecs.core.projectconfig.FileSet;
import net.sf.eclipsecs.ui.Messages;

/**
 * Composite showing a preview of the project files matched by the edited file set.
 *
 */
public final class FileSetEditDialogMatchedFilesPreview extends Composite {

    /** The table viewer for matched files. */
    private final TableViewer matchesViewer;
    /** The group containing the match results. */
    private final Group matchGroup;

    /** The project name. */
    private final String projectName;

    /** The total number of project files. */
    private int totalFileCount;

    /**
     * Creates the matched files preview composite.
     *
     * @param parent
     *            the parent composite
     * @param style
     *            the style bits
     * @param viewerFilter
     *            the filter selecting the files matched by the file set
     * @param projectName
     *            the name of the project whose files are previewed
     */
    public FileSetEditDialogMatchedFilesPreview(Composite parent, int style,
        ViewerFilter viewerFilter, String projectName) {
        super(parent, style);
        setLayout(new FillLayout());

        this.projectName = projectName;

        this.matchGroup = new Group(this, SWT.NONE);
        GridLayoutFactory.swtDefaults().applyTo(matchGroup);
        matchGroup.setText(Messages.FileSetEditDialog_msgBuildTestResults);

        this.matchesViewer = new TableViewer(matchGroup);
        matchesViewer.setContentProvider(ArrayContentProvider.getInstance());
        matchesViewer.setLabelProvider(new LabelProvider() {

            private final WorkbenchLabelProvider delegate = new WorkbenchLabelProvider();

            @Override
            public String getText(Object element) {
                String text = "";
                if (element instanceof IFile) {
                    text = ((IFile) element).getProjectRelativePath().toString();
                }
                return text;
            }

            @Override
            public Image getImage(Object element) {
                return delegate.getImage(element);
            }
        });
        matchesViewer.addFilter(viewerFilter);
        matchesViewer.getControl().setLayoutData(new GridData(GridData.FILL_BOTH));
    }

    /**
     * Refreshes the preview and updates the match result summary.
     */
    public void refresh() {
        matchGroup.setText(NLS.bind(Messages.FileSetEditDialog_titleTestResult, new String[] {
            projectName, Integer.toString(matchesViewer.getTable().getItemCount()),
            Integer.toString(totalFileCount),
        }));
    }

    /**
     * Sets the project files to be previewed and records the total file count.
     *
     * @param projectFiles
     *            the project files to display in the preview
     */
    public void setInput(List<IFile> projectFiles) {
        matchesViewer.setInput(projectFiles);
        totalFileCount = projectFiles.size();
    }

    /**
     * Viewer filter accepting only the project files included by the previewed file set.
     *
     */
    public static class FileSetEditDialogMatchedFilesPreviewFilter extends ViewerFilter {

        /** The file set to preview. */
        private final FileSet fileSet;

        /**
         * Creates the preview filter for the given file set.
         *
         * @param fileSet
         *            the file set whose matches are previewed
         */
        public FileSetEditDialogMatchedFilesPreviewFilter(FileSet fileSet) {
            this.fileSet = fileSet;
        }

        @Override
        public boolean select(Viewer viewer, Object parentElement, Object element) {
            return element instanceof final IFile file && fileSet.includesFile(file);
        }

    }

}
