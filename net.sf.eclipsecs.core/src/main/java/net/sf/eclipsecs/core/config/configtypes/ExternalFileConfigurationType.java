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
import java.net.URL;

import com.puppycrawl.tools.checkstyle.PropertyResolver;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;
import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Implementation of a check configuration that uses an exteral checkstyle configuration file.
 *
 */
public class ExternalFileConfigurationType extends AbstractConfigurationType {

    /** Key to access the information if the configuration is protected. */
    public static final String KEY_PROTECT_CONFIG = "protect-config-file";

    /** Property resolver used to add dynamic location support. */
    private static final PropertyResolver DYNAMIC_LOC_RESOLVER;

    static {
        final MultiPropertyResolver resolver = new MultiPropertyResolver();
        resolver.addPropertyResolver(new ClasspathVariableResolver());
        resolver.addPropertyResolver(new SystemPropertyResolver());
        DYNAMIC_LOC_RESOLVER = resolver;
    }

    /**
     * Creates a new instance.
     */
    public ExternalFileConfigurationType() {
    }

    /**
     * Tries to resolve a dynamic location into the real file path.
     *
     * @param location
     *            the probably unresolved location string
     * @return the resolved location
     * @throws CheckstylePluginException
     *             unexpected error while resolving the dynamic properties
     */
    public static String resolveDynamicLocation(String location) throws CheckstylePluginException {

        String newLocation = location;

        try {
            // support dynamic locations for external configurations
            while (PropertyUtil.hasUnresolvedProperties(newLocation)) {
                newLocation = PropertyUtil.replaceProperties(newLocation, DYNAMIC_LOC_RESOLVER);
            }
        }
        catch (CheckstyleException exception) {
            CheckstylePluginException.rethrow(exception);
        }
        return newLocation;
    }

    @Override
    protected URL resolveLocation(CheckConfiguration checkConfiguration) throws IOException {

        String location = checkConfiguration.getLocation();

        // support dynamic locations for external configurations
        try {
            location = resolveDynamicLocation(location);
        }
        catch (CheckstylePluginException exception) {
            CheckstyleLog.log(exception);
            throw new IOException("Failed to resolve location: " + location, exception);
        }

        return new File(location).toURI().toURL();

    }

    @Override
    public boolean isConfigurable(CheckConfiguration checkConfiguration) {

        boolean isConfigurable = true;

        final boolean isProtected =
            Boolean.parseBoolean(checkConfiguration.getAdditionalData().get(KEY_PROTECT_CONFIG));
        isConfigurable = !isProtected;

        if (!isProtected) {

            String location = checkConfiguration.getLocation();

            try {

                // support dynamic locations for external configurations
                location = resolveDynamicLocation(location);
            }
            catch (CheckstylePluginException exception) {
                CheckstyleLog.log(exception);
                isConfigurable = false;
            }

            // The configuration can be changed when the external configuration
            // file
            // can is writable
            isConfigurable = new File(location).canWrite();
        }
        return isConfigurable;
    }

}
