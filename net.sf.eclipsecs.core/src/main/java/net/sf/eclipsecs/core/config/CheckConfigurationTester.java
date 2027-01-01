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

package net.sf.eclipsecs.core.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.xml.sax.InputSource;

import com.google.common.io.Closeables;
import com.puppycrawl.tools.checkstyle.ConfigurationLoader;
import com.puppycrawl.tools.checkstyle.ConfigurationLoader.IgnoredModulesOptions;
import com.puppycrawl.tools.checkstyle.PropertyResolver;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;
import net.sf.eclipsecs.core.config.configtypes.MultiPropertyResolver;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * This class is used to test check configurations for obvious problems such as:
 * <ul>
 * <li>Checkstyle configuration file cannot be found</li>
 * <li>Checkstyle configuration file contains unresolved properties</li>
 * </ul>
 * .
 *
 */
public final class CheckConfigurationTester {

    /**
     * Utility class, not intended to be instantiated.
     */
    private CheckConfigurationTester() {

    }

    /**
     * Tests a configuration if there are unresolved properties.
     *
     * @param checkConfiguration
     *            the check configuration to test
     * @return the list of unresolved properties as ResolvableProperty values.
     * @throws CheckstylePluginException
     *             most likely the configuration file could not be found
     */
    public static List<ResolvableProperty> getUnresolvedProperties(
        CheckConfiguration checkConfiguration)
            throws CheckstylePluginException {

        final CheckstyleConfigurationFile configFile =
            checkConfiguration.getCheckstyleConfiguration();

        PropertyResolver resolver = configFile.getPropertyResolver();

        final MissingPropertyCollector collector = new MissingPropertyCollector();

        if (resolver instanceof MultiPropertyResolver) {
            ((MultiPropertyResolver) resolver).addPropertyResolver(collector);
        }
        else {
            final MultiPropertyResolver multiResolver = new MultiPropertyResolver();
            multiResolver.addPropertyResolver(resolver);
            multiResolver.addPropertyResolver(collector);
            resolver = multiResolver;
        }

        InputSource input = null;
        try {
            input = configFile.getCheckConfigFileInputSource();
            ConfigurationLoader.loadConfiguration(input, resolver, IgnoredModulesOptions.EXECUTE);
        }
        catch (CheckstyleException exception) {
            CheckstylePluginException.rethrow(exception);
        }
        finally {
            Closeables.closeQuietly(input.getByteStream());
        }

        return collector.getUnresolvedProperties();
    }

    /**
     * A property resolver that itself does not resolve properties but collects properties that are
     * not being resolved by a given other property resolver. This is used to find unresolved
     * properties after all other property reolvers have been asked.
     *
     */
    private static final class MissingPropertyCollector implements PropertyResolver {

        /**
         * Properties that will be ignored, because they can always be resolved when the
         * configuration is used in the context of a project.
         */
        private static final List<String> IGNORE_PROPS = Arrays.asList("basedir",
            "project_loc");

        /** The list of unresolved properties. */
        private List<ResolvableProperty> unresolvedProperties = new ArrayList<>();

        /**
         * Creates a new instance.
         */
        private MissingPropertyCollector() {
        }

        @Override
        public String resolve(String aName) {

            if (!IGNORE_PROPS.contains(aName)) {
                final ResolvableProperty prop = new ResolvableProperty(aName, null);

                // rule out duplicates
                if (!unresolvedProperties.contains(prop)) {
                    unresolvedProperties.add(prop);
                }
            }
            // return warning to prevent hiccups with properties used in module
            // severity. Bad hack, I know :-(
            return "warning";
        }

        /**
         * The list of unresolved properties containing ResolvableProperty items.
         *
         * @return the list of unresolved properties.
         */
        public List<ResolvableProperty> getUnresolvedProperties() {
            return unresolvedProperties;
        }

    }

}
