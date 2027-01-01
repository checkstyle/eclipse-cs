///////////////////////////////////////////////////////////////////////////////////////////////
//
// Copyright (C) 2003-2023  Lukas Frena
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
import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.WorkspaceJob;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.SubMonitor;
import org.xml.sax.InputSource;

import com.google.common.io.Closeables;
import com.puppycrawl.tools.checkstyle.ConfigurationLoader;
import com.puppycrawl.tools.checkstyle.ConfigurationLoader.IgnoredModulesOptions;
import com.puppycrawl.tools.checkstyle.PropertyResolver;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;
import com.puppycrawl.tools.checkstyle.api.Configuration;
import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.config.CheckstyleConfigurationFile;
import net.sf.eclipsecs.core.config.configtypes.ContextAware;
import net.sf.eclipsecs.core.projectconfig.FileSet;
import net.sf.eclipsecs.core.projectconfig.ProjectConfiguration;
import net.sf.eclipsecs.core.projectconfig.ProjectConfigurationFactory;
import net.sf.eclipsecs.core.transformer.CheckstyleTransformer;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Job which starts transforming the checkstyle-rules to eclipse-formatter-settings.
 *
 *
 */
public class TransformCheckstyleRulesJob extends WorkspaceJob {

    /** Selected project in workspace. */
    private IProject project;

    /**
     * Job for transforming checkstyle to formatter-rules.
     *
     * @param project
     *            The current selected project in the workspace.
     */
    public TransformCheckstyleRulesJob(final IProject project) {
        super(Messages.TransformCheckstyleRulesJob_name);

        this.project = project;
    }

    @Override
    public IStatus runInWorkspace(final IProgressMonitor monitor) throws CoreException {
        final SubMonitor subMonitor = SubMonitor.convert(monitor);
        subMonitor.setWorkRemaining(IProgressMonitor.UNKNOWN);
        final IStatus status;
        try {
            final ProjectConfiguration conf =
                ProjectConfigurationFactory.getConfiguration(project);

            final List<Configuration> rules = new ArrayList<>();

            // collect rules from all configured filesets
            for (FileSet fileSet : conf.getFileSets()) {

                final CheckConfiguration checkConfig = fileSet.getCheckConfig();

                final CheckstyleConfigurationFile configFile =
                    checkConfig.getCheckstyleConfiguration();

                final PropertyResolver resolver = configFile.getPropertyResolver();

                // set the project context if the property resolver needs the
                // context
                if (resolver instanceof ContextAware) {
                    ((ContextAware) resolver).setProjectContext(project);
                }

                InputSource input = null;
                try {
                    input = configFile.getCheckConfigFileInputSource();

                    final Configuration configuration = ConfigurationLoader.loadConfiguration(input,
                        resolver, IgnoredModulesOptions.OMIT);

                    // flatten the nested configuration tree into a list
                    recurseConfiguration(configuration, rules);
                }
                finally {
                    Closeables.closeQuietly(input.getByteStream());
                }
            }

            if (rules.isEmpty()) {
                status = Status.CANCEL_STATUS;
            }
            else {
                final CheckstyleTransformer transformer =
                    new CheckstyleTransformer(project, rules);
                transformer.transformRules();
                status = Status.OK_STATUS;
            }
        }
        catch (CheckstyleException | CheckstylePluginException exception) {
            throw new CoreException(new Status(IStatus.ERROR, CheckstylePlugin.PLUGIN_ID,
                IStatus.ERROR,
                "Failed to transform Checkstyle rules for project " + project.getName(),
                exception));
        }
        return status;
    }

    /**
     * Adds the given module and all its children to the flat list.
     *
     * @param module
     *            the module to visit
     * @param flatModules
     *            the list collecting the modules
     */
    private static void recurseConfiguration(Configuration module,
        List<Configuration> flatModules) {

        flatModules.add(module);

        final Configuration[] childs = module.getChildren();
        if (childs != null && childs.length > 0) {

            for (Configuration child : childs) {
                recurseConfiguration(child, flatModules);
            }
        }
    }

    @Override
    public boolean belongsTo(Object family) {
        return AbstractCheckJob.CHECKSTYLE_JOB_FAMILY.equals(family) || super.belongsTo(family);
    }

}
