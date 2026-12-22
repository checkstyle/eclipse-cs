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

package net.sf.eclipsecs.core.config.configtypes;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;

import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.URIUtil;

import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Implementation of the configuration type for a internal check configuration, that is located
 * inside the plugin.
 *
 */
public class InternalConfigurationType extends AbstractConfigurationType {

    /**
     * Creates a new instance.
     */
    public InternalConfigurationType() {
    }

    /**
     * Resolves the location inside the plugins workspace state location.
     *
     * @param location
     *            the location
     * @return the resolved location in the workspace
     */
    public static Path resolveLocationInWorkspace(String location) {
        IPath configPath = CheckstylePlugin.getDefaultPlugin().getStateLocation();
        configPath = configPath.append(location);
        return configPath.toPath();
    }

    @Override
    protected URL resolveLocation(CheckConfiguration checkConfiguration) throws IOException {
        return resolveLocationInWorkspace(checkConfiguration.getLocation()).toUri().toURL();
    }

    @Override
    public void notifyCheckConfigRemoved(CheckConfiguration checkConfiguration)
            throws CheckstylePluginException {
        super.notifyCheckConfigRemoved(checkConfiguration);

        // remove the configuration file from the workspace metadata
        final URL configFileUrl = checkConfiguration.getResolvedConfigurationFileUrl();
        if (configFileUrl != null) {

            try {
                final File configFile = URIUtil.toFile(configFileUrl.toURI());

                if (configFile != null) {
                    configFile.delete();
                }
            }
            catch (URISyntaxException exception) {
                CheckstylePluginException.rethrow(exception);
            }
        }
    }

}
