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

package net.sf.eclipsecs.core.projectconfig.filters;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.team.core.RepositoryProvider;
import org.eclipse.team.core.TeamException;
import org.eclipse.team.core.subscribers.Subscriber;
import org.eclipse.team.core.synchronize.SyncInfo;

import net.sf.eclipsecs.core.util.CheckstyleLog;

/**
 * Filters all files that are in sync with the source repository.
 *
 */
public class FilesInSyncFilter extends AbstractFilter {

    /**
     * Creates a filter that filters files in sync with the source repository.
     */
    public FilesInSyncFilter() {
    }

    /**
     * Copy constructor.
     *
     * @param other
     *            the filter to copy
     */
    public FilesInSyncFilter(FilesInSyncFilter other) {
        super(other);
    }

    @Override
    public AuditFilter copy() {
        return new FilesInSyncFilter(this);
    }

    @Override
    public boolean accept(Object element) {
        boolean accept = true;
        if (element instanceof final IFile file) {
            final IProject project = file.getProject();
            if (RepositoryProvider.isShared(project)) {
                final RepositoryProvider provider = RepositoryProvider.getProvider(project);
                if (provider != null) {
                    final Subscriber subscriber = provider.getSubscriber();
                    if (subscriber != null) {
                        accept = hasChanges(file, subscriber);
                    }
                }
            }
        }
        return accept;
    }

    /**
     * Determines whether the given file has changed according to the subscriber.
     *
     * @param file
     *            the file to check
     * @param subscriber
     *            the repository subscriber
     * @return {@code true} if the file has changes
     */
    private boolean hasChanges(IFile file, Subscriber subscriber) {
        boolean hasChanges = false;
        try {
            subscriber.refresh(new IResource[] {
                file,
            }, IResource.DEPTH_ZERO, new NullProgressMonitor());
            final SyncInfo synchInfo = subscriber.getSyncInfo(file);

            if (synchInfo != null) {
                final int kind = synchInfo.getKind();
                final int flags = SyncInfo.getDirection(kind) & SyncInfo.OUTGOING;
                hasChanges = flags == SyncInfo.OUTGOING;
            }
        }
        catch (TeamException exception) {
            CheckstyleLog.log(exception);
        }
        return hasChanges;
    }

}
