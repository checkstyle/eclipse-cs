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

package net.sf.eclipsecs.core.builder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.ISchedulingRule;
import org.eclipse.jdt.core.IJavaModelMarker;
import org.eclipse.osgi.util.NLS;

import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.CheckstylePluginPrefs;
import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.jobs.AuditorJob;
import net.sf.eclipsecs.core.jobs.BuildProjectJob;
import net.sf.eclipsecs.core.nature.CheckstyleNature;
import net.sf.eclipsecs.core.projectconfig.FileSet;
import net.sf.eclipsecs.core.projectconfig.ProjectConfiguration;
import net.sf.eclipsecs.core.projectconfig.ProjectConfigurationFactory;
import net.sf.eclipsecs.core.projectconfig.filters.AuditFilter;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Project builder for Checkstyle plug-in.
 *
 */
public class CheckstyleBuilder extends IncrementalProjectBuilder {

    /** Eclipse extension point ID for the builder. */
    public static final String BUILDER_ID = CheckstylePlugin.PLUGIN_ID + ".CheckstyleBuilder";

    /**
     * Creates a new instance.
     */
    public CheckstyleBuilder() {
    }

    /**
     * Run the Checkstyle builder on all open projects in the workspace.
     *
     * @throws CheckstylePluginException
     *             Error during the build.
     */
    public static void buildAllProjects() throws CheckstylePluginException {
        final IWorkspace workspace = ResourcesPlugin.getWorkspace();
        final IProject[] projects = workspace.getRoot().getProjects();

        buildProjects(Arrays.asList(projects));
    }

    /**
     * Builds all checkstyle enabled projects that are open from the given collection of projects.
     *
     * @param projects
     *            the projects to build
     * @throws CheckstylePluginException
     *             Error during the build
     */
    public static void buildProjects(final Collection<IProject> projects)
            throws CheckstylePluginException {

        // Build only open projects with Checkstyle enabled
        final List<IProject> checkstyleProjects = new ArrayList<>();

        for (IProject project : projects) {

            try {
                if (project.exists() && project.isOpen()
                    && project.hasNature(CheckstyleNature.NATURE_ID)) {
                    checkstyleProjects.add(project);
                }
            }
            catch (CoreException exception) {
                CheckstylePluginException.rethrow(exception);
            }
        }

        // uses the new Jobs API to run the build in the background
        final BuildProjectJob buildJob =
            new BuildProjectJob(checkstyleProjects.toArray(new IProject[checkstyleProjects.size()]),
                IncrementalProjectBuilder.FULL_BUILD);
        buildJob.setRule(ResourcesPlugin.getWorkspace().getRoot());
        buildJob.schedule();
    }

    @Override
    protected final IProject[] build(final int kind, @SuppressWarnings("rawtypes") final Map args,
        final IProgressMonitor monitor)
            throws CoreException {

        // get the associated project for this builder
        final IProject project = getProject();

        // remove project level error markers
        project.deleteMarkers(CheckstyleMarker.MARKER_ID, false, IResource.DEPTH_ZERO);

        if (CheckstyleNature.hasCorrectBuilderOrder(project)) {

            //
            // get the project configuration
            //
            ProjectConfiguration config = null;
            try {
                config = ProjectConfigurationFactory.getConfiguration(project);
            }
            catch (CheckstylePluginException exception) {
                final String message;
                if (exception.getMessage() != null) {
                    message = exception.getMessage();
                }
                else {
                    message = Messages.CheckstyleBuilder_msgErrorUnknown;
                }
                final Status status = new Status(IStatus.ERROR, CheckstylePlugin.PLUGIN_ID,
                    IStatus.ERROR,
                    "Failed to get Checkstyle configuration for project " + project.getName()
                        + ": " + message,
                    exception);
                throw new CoreException(status);
            }

            final Collection<IResource> resources;

            // get the delta of the latest changes
            final IResourceDelta resourceDelta = getDelta(project);

            // find the files for the build
            if (resourceDelta != null) {
                resources = getResources(resourceDelta, config.getFilters());
            }
            else {
                resources = getResources(project, config.getFilters());
            }

            handleBuildSelection(resources, config, monitor, project, kind);

        }
        else {

            // the builder order is wrong. Refuse to check and create a error
            // marker.

            // remove all existing Checkstyle markers
            project.deleteMarkers(CheckstyleMarker.MARKER_ID, false, IResource.DEPTH_INFINITE);

            final Map<String, Object> markerAttributes = new HashMap<>();
            markerAttributes.put(IMarker.PRIORITY, Integer.valueOf(IMarker.PRIORITY_HIGH));
            markerAttributes.put(IMarker.SEVERITY, Integer.valueOf(IMarker.SEVERITY_ERROR));
            markerAttributes.put(IMarker.MESSAGE,
                NLS.bind(Messages.CheckstyleBuilder_msgWrongBuilderOrder, project.getName()));

            // enables own category under Java Problem Type
            // setting for Problems view (RFE 1530366)
            markerAttributes.put("categoryId", CheckstyleMarker.CATEGORY_ID);

            // create a marker for the actual resource
            final IMarker marker = project.createMarker(CheckstyleMarker.MARKER_ID);
            marker.setAttributes(markerAttributes);
        }

        return new IProject[] {
            project,
        };
    }

    @Override
    protected void clean(IProgressMonitor monitor) throws CoreException {
        getProject().deleteMarkers(CheckstyleMarker.MARKER_ID, false, IResource.DEPTH_INFINITE);
    }

    /**
     * Builds the selected resources.
     *
     * @param <T>
     *            the resource type parameter
     * @param resources
     *            the resources to build
     * @param configuration
     *            the project configuration
     * @param monitor
     *            the progress monitor
     * @param project
     *            the built project
     * @param kind
     *            the kind of build
     * @throws CoreException
     *             if the build fails
     */
    public final <T extends IResource> void handleBuildSelection(final Collection<T> resources,
        final ProjectConfiguration configuration, final IProgressMonitor monitor,
        final IProject project, final int kind)
            throws CoreException {
        // on full build remove all previous checkstyle markers
        if (kind == IncrementalProjectBuilder.FULL_BUILD) {
            project.deleteMarkers(CheckstyleMarker.MARKER_ID, false, IResource.DEPTH_INFINITE);
        }

        final boolean backgroundFullBuild =
            CheckstylePluginPrefs.getBoolean(CheckstylePluginPrefs.PREF_BACKGROUND_FULL_BUILD);

        final Map<CheckConfiguration, Auditor> audits =
            resolveAudits(resources, configuration, project);

        try {
            // run all auditors
            for (Auditor audit : audits.values()) {
                if (monitor.isCanceled()) {
                    throw new OperationCanceledException();
                }
                if (!audit.hasFiles()) {
                    continue;
                }
                if (backgroundFullBuild && kind == FULL_BUILD) {
                    final AuditorJob job = new AuditorJob(project, audit);
                    job.schedule();
                }
                else {
                    audit.runAudit(project, monitor);
                }
            }
        }
        catch (CheckstylePluginException exception) {
            final Status status = new Status(IStatus.ERROR, CheckstylePlugin.PLUGIN_ID,
                IStatus.ERROR,
                "Failed to run Checkstyle builder on project " + project.getName(),
                exception);
            throw new CoreException(status);
        }
    }

    /**
     * Build a set of auditors from the file sets of this project configuration. File sets that
     * share the same check configuration merge into one Auditor.
     *
     * @param <T>
     *            the resource type
     * @param resources
     *            the resources to audit
     * @param configuration
     *            the project configuration
     * @param project
     *            the project
     * @return the map of check configurations to auditors
     * @throws CoreException
     *             if an error occurs
     */
    private <T extends IResource> Map<CheckConfiguration, Auditor> resolveAudits(
        Collection<T> resources, ProjectConfiguration configuration, IProject project)
            throws CoreException {
        final List<FileSet> enabledFileSets =
            configuration.getFileSets().stream().filter(FileSet::isEnabled).toList();

        final List<IFile> files = resources.stream().filter(resource -> resource instanceof IFile)
            .map(resource -> (IFile) resource).toList();
        final Map<CheckConfiguration, Auditor> audits = new HashMap<>();
        for (FileSet fileSet : enabledFileSets) {
            final CheckConfiguration checkConfig = fileSet.getCheckConfig();
            if (checkConfig == null) {
                throw new CoreException(new Status(IStatus.ERROR, CheckstylePlugin.PLUGIN_ID,
                    NLS.bind(Messages.errorNoCheckConfig, project.getName())));
            }

            final Auditor audit = audits.computeIfAbsent(checkConfig, Auditor::new);

            // check which files belong to the file set
            final List<IFile> filesInFileset =
                files.stream().filter(fileSet::includesFile).toList();

            for (IFile file : filesInFileset) {
                final boolean hasCompileErrors =
                    IMarker.SEVERITY_ERROR == file.findMaxProblemSeverity(
                        IJavaModelMarker.JAVA_MODEL_PROBLEM_MARKER, true, IResource.DEPTH_ZERO);

                // remove markers on this file
                file.deleteMarkers(CheckstyleMarker.MARKER_ID, false, IResource.DEPTH_ZERO);

                // avoid checkstyle parser errors being shown
                if (hasCompileErrors) {
                    continue;
                }

                audit.addFile(file);

                // remove markers from package to prevent
                // packagehtml messages from accumulatin
                file.getParent().deleteMarkers(CheckstyleMarker.MARKER_ID, false,
                    IResource.DEPTH_ZERO);
            }
        }
        return audits;
    }

    /**
     * Get the files for the build by analyzing the resource delta.
     *
     * @param delta
     *            the delta of changes
     * @param filters
     *            filters to exclude elements from the check
     * @return collection of files to build
     * @throws CoreException
     *             an unexpected error occurred
     */
    private Collection<IResource> getResources(final IResourceDelta delta,
        final List<AuditFilter> filters)
            throws CoreException {

        final List<IResource> resources = new ArrayList<>();

        for (IResourceDelta childDelta : delta.getAffectedChildren()) {
            // check if a resource has changed
            final int deltaKind = childDelta.getKind();
            if (deltaKind == IResourceDelta.ADDED || deltaKind == IResourceDelta.CHANGED) {

                final IResource child = childDelta.getResource();

                // filter resources
                boolean goesThrough = true;
                for (AuditFilter filter : filters) {
                    if (filter.isEnabled() && !filter.accept(child)) {
                        goesThrough = false;
                        break;
                    }
                }

                // the child has made it through the filters
                if (goesThrough) {

                    // add to the resources to check
                    resources.add(child);
                }
                else {
                    child.deleteMarkers(CheckstyleMarker.MARKER_ID, true, IResource.DEPTH_ZERO);
                }

                // recurse over containers
                if (child instanceof IContainer) {
                    resources.addAll(getResources(childDelta, filters));
                }
            }
        }
        return resources;
    }

    /**
     * Get all files to build from a given container.
     *
     * @param container
     *            the container
     * @param filters
     *            filters to exclude elements from the check
     * @return collection of files to build
     * @throws CoreException
     *             an unexpected error occurred
     */
    private Collection<IResource> getResources(final IContainer container,
        final List<AuditFilter> filters)
            throws CoreException {

        final List<IResource> resources = new ArrayList<>();

        // loop over children resources
        for (IResource child : container.members()) {
            // filter resources
            boolean goesThrough = true;
            for (AuditFilter filter : filters) {
                if (filter.isEnabled() && !filter.accept(child)) {
                    goesThrough = false;
                    break;
                }
            }

            // the child has made it through the filters
            if (goesThrough) {

                // add to the resources to check
                resources.add(child);
            }

            // recurse over containers
            if (child instanceof IContainer) {
                resources.addAll(getResources((IContainer) child, filters));
            }
        }
        return resources;
    }

    @Override
    public ISchedulingRule getRule(int kind, Map<String, String> args) {
        return getProject();
    }

}
