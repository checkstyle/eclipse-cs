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

package net.sf.eclipsecs.ui.properties.filter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.SubMonitor;
import org.eclipse.core.runtime.jobs.ISchedulingRule;
import org.eclipse.ui.IEditorReference;
import org.eclipse.ui.IPartListener2;
import org.eclipse.ui.IWorkbenchPartReference;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.part.FileEditorInput;

import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.builder.CheckstyleMarker;
import net.sf.eclipsecs.core.jobs.AbstractCheckJob;
import net.sf.eclipsecs.core.jobs.RunCheckstyleOnFilesJob;
import net.sf.eclipsecs.core.nature.CheckstyleNature;
import net.sf.eclipsecs.core.projectconfig.ProjectConfiguration;
import net.sf.eclipsecs.core.projectconfig.ProjectConfigurationFactory;
import net.sf.eclipsecs.core.projectconfig.filters.AuditFilter;
import net.sf.eclipsecs.core.projectconfig.filters.UnOpenedFilesFilter;
import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * PartListener implementation that listens for opening editor parts and runs Checkstyle on the
 * opened file if the UnOpenedFileFilter is active.
 *
 * @see <a href="https://sourceforge.net/p/eclipse-cs/feature-requests/93/">feature request</a>
 */
public class CheckFileOnOpenPartListener implements IPartListener2 {

    /**
     * Creates a new instance.
     */
    public CheckFileOnOpenPartListener() {
    }

    /**
     * Register multiple parts as opened at once. Used during workspace startup.
     *
     * @param parts
     *            the opened parts
     */
    public void partsOpened(Collection<IWorkbenchPartReference> parts) {

        new PartsOpenedJob(parts).schedule();
    }

    @Override
    public void partOpened(IWorkbenchPartReference partRef) {

        partsOpened(Collections.singleton(partRef));
    }

    @Override
    public void partClosed(IWorkbenchPartReference partRef) {

        final IFile editorFile = getEditorFile(partRef);
        if (editorFile != null) {
            UnOpenedFilesFilter.removeOpenedFile(editorFile);
        }

        // if the UnOpenedFilesFilter is active and the editor closes
        // the markers of the current file need to be removed
        if (editorFile != null && isFileAffected(editorFile)) {
            try {
                editorFile.deleteMarkers(CheckstyleMarker.MARKER_ID, true,
                    IResource.DEPTH_INFINITE);
            }
            catch (CoreException exception) {
                CheckstyleLog.log(exception);
            }
        }
    }

    @Override
    public void partActivated(IWorkbenchPartReference partRef) {
        // NOOP
    }

    @Override
    public void partBroughtToTop(IWorkbenchPartReference partRef) {
        // NOOP
    }

    @Override
    public void partDeactivated(IWorkbenchPartReference partRef) {
        // NOOP
    }

    @Override
    public void partHidden(IWorkbenchPartReference partRef) {
        // NOOP
    }

    @Override
    public void partInputChanged(IWorkbenchPartReference partRef) {
        // NOOP
    }

    @Override
    public void partVisible(IWorkbenchPartReference partRef) {
        // NOOP
    }

    /**
     * Returns the file behind the referenced workbench part.
     *
     * @param partRef
     *            the workbench part in question
     * @return the editors file or {@code null} if the workbench part is no file based editor
     * @throws RuntimeException
     *             an unexpected runtime exception occurred
     */
    private IFile getEditorFile(IWorkbenchPartReference partRef) {
        IFile file = null;
        try {
            if (partRef instanceof final IEditorReference editorRef
                && editorRef.getEditorInput() instanceof final FileEditorInput input) {
                file = input.getFile();
            }
        }
        catch (PartInitException exception) {
            throw new RuntimeException(
                "Failed to get editor input for part " + partRef.getPartName(),
                exception);
        }
        return file;
    }

    /**
     * Checks if the given file is affected by the UnOpenedFilesFilter and needs to be handled on
     * editor open/close.
     *
     * @param file
     *            the file to check
     * @return {@code true} if the file is affected, {@code false} otherwise
     */
    private boolean isFileAffected(IFile file) {
        boolean isFileAffected = false;
        final IProject project = file.getProject();

        try {
            // check if checkstyle is enabled on the project
            if (project.isAccessible() && project.hasNature(CheckstyleNature.NATURE_ID)) {

                final ProjectConfiguration config =
                    ProjectConfigurationFactory.getConfiguration(project);

                // now check if the UnOpenedFilesFilter is active
                boolean unOpenedFilesFilterActive = false;
                boolean filtered = false;
                final List<AuditFilter> filters = config.getFilters();
                for (AuditFilter filter : filters) {
                    if (filter.isEnabled()) {
                        if (filter instanceof UnOpenedFilesFilter) {
                            unOpenedFilesFilterActive = true;
                        }
                        else {
                            filtered = filtered || !filter.accept(file);
                        }
                    }
                }

                isFileAffected = unOpenedFilesFilterActive && !filtered;
            }
        }
        catch (CoreException | CheckstylePluginException exception) {
            CheckstyleLog.log(exception);
        }

        return isFileAffected;
    }

    /**
     * Background job that registers the opened parts and runs checkstyle on the files needing to be
     * checked.
     *
     */
    private class PartsOpenedJob extends AbstractCheckJob {

        /** The collection of opened workbench parts. */
        private Collection<IWorkbenchPartReference> parts;

        /**
         * Creates the job for the given opened parts.
         *
         * @param parts
         *            the opened workbench parts
         */
        PartsOpenedJob(Collection<IWorkbenchPartReference> parts) {
            super(Messages.PartsOpenedJob_title);
            this.parts = parts;
        }

        @Override
        public boolean contains(ISchedulingRule rule) {
            return false;
        }

        @Override
        public IStatus runInWorkspace(IProgressMonitor monitor) throws CoreException {
            final SubMonitor subMonitor = SubMonitor.convert(monitor, parts.size());
            final List<IFile> filesToCheck = new ArrayList<>();

            for (IWorkbenchPartReference partRef : parts) {
                subMonitor.worked(1);
                final IFile editorFile = getEditorFile(partRef);
                if (editorFile != null) {
                    UnOpenedFilesFilter.addOpenedFile(editorFile);
                }

                // check if the opened part is a editor
                // and the editors file need to be checked
                if (editorFile != null && isFileAffected(editorFile)) {
                    filesToCheck.add(editorFile);
                }
            }

            final RunCheckstyleOnFilesJob job = new RunCheckstyleOnFilesJob(filesToCheck);
            job.schedule();

            return Status.OK_STATUS;
        }

    }

}
