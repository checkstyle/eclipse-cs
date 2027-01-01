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

package net.sf.eclipsecs.ui.actions;

import java.util.Collection;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.WorkspaceJob;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.IObjectActionDelegate;
import org.eclipse.ui.IWorkbenchPart;

import net.sf.eclipsecs.core.jobs.ConfigureDeconfigureNatureJob;
import net.sf.eclipsecs.core.nature.CheckstyleNature;
import net.sf.eclipsecs.ui.Messages;

/**
 * Action to diable Checkstyle on one ore more projects.
 *
 */
public class DeactivateProjectsAction implements IObjectActionDelegate {

    /** The selected projects to deactivate Checkstyle on. */
    private Collection<IProject> selectedProjects;

    /**
     * Creates a new instance.
     */
    public DeactivateProjectsAction() {
    }

    @Override
    public void setActivePart(IAction action, IWorkbenchPart targetPart) {
    }

    @Override
    @SuppressWarnings("unchecked")
    public void selectionChanged(IAction action, ISelection selection) {

        if (selection instanceof IStructuredSelection) {
            final IStructuredSelection sel = (IStructuredSelection) selection;
            selectedProjects = sel.toList();
        }
    }

    @Override
    public void run(IAction action) {
        final BulkCheckstyleActivateJob job = new BulkCheckstyleActivateJob(selectedProjects);
        job.schedule();
    }

    /**
     * Activates Checkstyle on a collection of projects.
     *
     */
    private static class BulkCheckstyleActivateJob extends WorkspaceJob {

        /** The projects to deactivate Checkstyle on. */
        private Collection<IProject> projectsToDeactivate;

        /**
         * Creates the job that deactivates Checkstyle on the given projects.
         *
         * @param projectsToDeactivate
         *            the projects to deactivate Checkstyle on
         */
        BulkCheckstyleActivateJob(Collection<IProject> projectsToDeactivate) {
            super(Messages.DeactivateProjectsPrintAction_msgDeactivateSelectedProjects);
            this.projectsToDeactivate = projectsToDeactivate;
        }

        @Override
        public IStatus runInWorkspace(IProgressMonitor monitor) throws CoreException {

            for (IProject configurationTarget : projectsToDeactivate) {

                if (configurationTarget.isOpen()
                    && configurationTarget.hasNature(CheckstyleNature.NATURE_ID)) {

                    final ConfigureDeconfigureNatureJob job = new ConfigureDeconfigureNatureJob(
                        configurationTarget, CheckstyleNature.NATURE_ID);
                    job.schedule();
                }
            }

            return Status.OK_STATUS;
        }

    }

}
