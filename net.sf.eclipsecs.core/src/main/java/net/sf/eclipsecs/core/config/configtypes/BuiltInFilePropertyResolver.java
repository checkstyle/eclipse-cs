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

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;

import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.URIUtil;

import com.puppycrawl.tools.checkstyle.PropertyResolver;

/**
 * Adds support for additional checkstyle config files (header, suppressions etc.) to be delivered
 * with a builtin configuration.
 *
 */
public class BuiltInFilePropertyResolver implements PropertyResolver {

    /** Constant for the samedir variable. */
    private static final String SAMEDIR_LOC = "samedir";

    /** Constant for the config_loc variable. */
    private static final String CONFIG_LOC = "config_loc";

    /** The built-in config file location. */
    private final String builtInConfigLocation;

    /**
     * Creates the resolver.
     *
     * @param builtInConfigLocation
     *            the bundle based url of the builtin configuration file
     */
    public BuiltInFilePropertyResolver(String builtInConfigLocation) {
        this.builtInConfigLocation = builtInConfigLocation;
    }

    @Override
    public String resolve(String property) {

        String value = null;

        if (builtInConfigLocation != null
            && (SAMEDIR_LOC.equals(property) || CONFIG_LOC.equals(property))) {

            final int lastSlash = builtInConfigLocation.lastIndexOf("/");
            if (lastSlash > -1) {
                value = builtInConfigLocation.substring(0, lastSlash + 1);
            }
        }

        if (value != null) {
            try {
                final URL bundleLocatedUrl = new URL(value);
                final URL fileUrl = FileLocator.toFileURL(bundleLocatedUrl);

                value = URIUtil.toFile(fileUrl.toURI()).getAbsolutePath();
            }
            catch (IOException | URISyntaxException exception) {
                throw new RuntimeException("Failed to convert bundle URL to a file path: " + value,
                    exception);
            }
        }

        return value;
    }

}
