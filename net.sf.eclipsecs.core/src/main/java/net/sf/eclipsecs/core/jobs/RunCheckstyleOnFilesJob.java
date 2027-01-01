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

package net.sf.eclipsecs.core.jobs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.ISchedulingRule;

import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.builder.CheckstyleBuilder;
import net.sf.eclipsecs.core.projectconfig.ProjectConfiguration;
import net.sf.eclipsecs.core.projectconfig.ProjectConfigurationFactory;
import net.sf.eclipsecs.core.projectconfig.filters.AuditFilter;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Job that invokes Checkstyle on a list of workspace files.
 *
 */
public class RunCheckstyleOnFilesJob extends AbstractCheckJob {

    /** The files to check. */
    private List<IFile> filesToCheck;

    /**
     * Creates the job for a list of {@code IFile} objects.
     *
     * @param files
     *            the files to check
     */
    public RunCheckstyleOnFilesJob(final List<IFile> files) {
        super(Messages.RunCheckstyleOnFilesJob_title);
        filesToCheck = new ArrayList<>(files);

        setRule(this);
    }

    /**
     * Creates the job for a single file.
     *
     * @param file
     *            the file to check
     */
    public RunCheckstyleOnFilesJob(final IFile file) {
        this(Collections.singletonList(file));
    }

    @Override
    public boolean contains(ISchedulingRule arg0) {
        return arg0 instanceof RunCheckstyleOnFilesJob;
    }

    @Override
    public final IStatus runInWorkspace(final IProgressMonitor monitor) throws CoreException {

        try {

            final Map<IProject, List<IFile>> projectFilesMap =
                getFilesSortedToProject(filesToCheck);

            for (Map.Entry<IProject, List<IFile>> entry : projectFilesMap.entrySet()) {

                final IProject project = entry.getKey();
                final List<IFile> files = entry.getValue();

                final ProjectConfiguration checkConfig =
                    ProjectConfigurationFactory.getConfiguration(project);

                filter(files, checkConfig);

                final CheckstyleBuilder builder = new CheckstyleBuilder();
                builder.handleBuildSelection(files, checkConfig, monitor, project,
                    IncrementalProjectBuilder.INCREMENTAL_BUILD);
            }
        }
        catch (CheckstylePluginException exception) {
            final Status status = new Status(IStatus.ERROR, CheckstylePlugin.PLUGIN_ID,
                IStatus.ERROR,
                "Failed to run Checkstyle on " + filesToCheck.size() + " selected files",
                exception);
            throw new CoreException(status);
        }
        return Status.OK_STATUS;
    }

    /**
     * Groups the given files by their project.
     *
     * @param filesToCheck
     *            the files to check
     * @return the files grouped by project
     */
    private static Map<IProject, List<IFile>>
        getFilesSortedToProject(final List<IFile> filesToCheck) {

        final Map<IProject, List<IFile>> projectFilesMap = new HashMap<>();

        for (IFile file : filesToCheck) {
            final IProject project = file.getProject();

            List<IFile> projectFiles = projectFilesMap.get(project);
            if (projectFiles == null) {

                projectFiles = new ArrayList<>();
                projectFilesMap.put(project, projectFiles);
            }
            projectFiles.add(file);
        }

        return projectFilesMap;
    }

    /**
     * Removes files that are filtered by the given project configuration.
     *
     * @param files
     *            the files to filter
     * @param projectConfig
     *            the project configuration providing the filters
     */
    private static void filter(final List<IFile> files, final ProjectConfiguration projectConfig) {

        final List<AuditFilter> filters = projectConfig.getFilters();
        for (AuditFilter filter : filters) {

            final Iterator<IFile> filesIt = files.iterator();
            while (filesIt.hasNext()) {

                final IFile file = filesIt.next();

                if (filter.isEnabled() && !filter.accept(file)) {
                    filesIt.remove();
                }
            }
        }
    }

}
