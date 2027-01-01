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

package net.sf.eclipsecs.ui.quickfixes;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.IObjectActionDelegate;
import org.eclipse.ui.IWorkbenchPart;

/**
 * This action tries to run all quickfixes for markers on a selected compilation unit.
 *
 */
public class FixCheckstyleMarkersAction implements IObjectActionDelegate {

    /** The selection that occurred in the workspace. */
    private ISelection selection;

    /**
     * Creates a new instance.
     */
    public FixCheckstyleMarkersAction() {
    }

    @Override
    public void selectionChanged(IAction action, ISelection currentSelection) {
        this.selection = currentSelection;
    }

    @Override
    public void setActivePart(IAction action, IWorkbenchPart targetPart) {
        // empty
    }

    @Override
    public void run(IAction action) {
        if (selection instanceof final IStructuredSelection structuredSelection
            && structuredSelection.size() == 1) {
            final Object element = structuredSelection.getFirstElement();
            final IFile file = ((IAdaptable) element).getAdapter(IFile.class);
            if (file != null) {
                // call the fixing job
                final Job job = new FixCheckstyleMarkersJob(file);
                job.setUser(true);
                job.schedule();
            }
        }
    }

}
