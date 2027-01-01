///////////////////////////////////////////////////////////////////////////////////////////////
//
// Copyright (C) 2003-2023 the original author or authors.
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

import org.apache.commons.lang3.StringUtils;
import org.eclipse.core.resources.IMarker;
import org.eclipse.help.AbstractContextProvider;
import org.eclipse.help.IContext;
import org.eclipse.help.IHelpResource;
import org.eclipse.ui.IMarkerHelpContextProvider;

import net.sf.eclipsecs.core.builder.CheckstyleMarker;
import net.sf.eclipsecs.core.config.meta.MetadataFactory;

/**
 * Provides context help for checkstyle markers.
 */
public class MarkerHelpContextProvider extends AbstractContextProvider
    implements IMarkerHelpContextProvider {

    /**
     * Package of the regexp checks.
     */
    private static final String REGEXP_PACKAGE = "com.puppycrawl.tools.checkstyle.checks.regexp.";
    /**
     * Suffix of all standard check implementations.
     */
    private static final String CHECK_SUFFIX = "Check";
    /**
     * Common prefix for all Checkstyle marker help contexts. Must be same as plugin id and must end
     * with a dot.
     */
    private static final String PLUGIN_PREFIX = "net.sf.eclipsecs.ui.";

    /**
     * Creates a new instance.
     */
    public MarkerHelpContextProvider() {
    }

    @Override
    public String getHelpContextForMarker(IMarker marker) {
        String helpContext = null;
        final String module = getModule(marker);
        if (module.endsWith(CHECK_SUFFIX)) {
            helpContext = PLUGIN_PREFIX
                + StringUtils.removeEnd(StringUtils.substringAfterLast(module, '.'), CHECK_SUFFIX);
        }
        return helpContext;
    }

    /**
     * Returns the module name stored in the given marker.
     *
     * @param marker
     *            the checkstyle marker
     * @return the module name
     */
    private String getModule(IMarker marker) {
        return marker.getAttribute(CheckstyleMarker.MODULE_NAME, StringUtils.EMPTY);
    }

    @Override
    public boolean hasHelpContextForMarker(IMarker marker) {
        // regex rules don't provide useful help for understanding and fixing an issue
        return CheckstyleMarker.isCheckstyleMarker(marker)
            && !getModule(marker).startsWith(REGEXP_PACKAGE);
    }

    @Override
    public IContext getContext(String id, String locale) {
        final var moduleName = StringUtils.substringAfter(id, PLUGIN_PREFIX);
        return new CheckstyleHelpContext(moduleName);
    }

    @Override
    public String[] getPlugins() {
        return new String[] {
            "net.sf.eclipsecs.ui",
        };
    }

    /**
     * Gets the online help URL for a module.
     *
     * @param moduleName
     *            module name
     * @return online help URL
     */
    public static String getOnlineHelp(String moduleName) {
        String url = null;
        final var metadata = MetadataFactory.getRuleMetadata(moduleName);
        if (metadata != null) {
            var group = metadata.identity().group().getGroupId().toLowerCase();
            // some web pages are different to the packages in Checkstyle
            if ("indentation".equals(group) || StringUtils.isEmpty(group)) {
                group = "misc";
            }
            final var file = moduleName.toLowerCase();
            url = "https://checkstyle.org/checks/" + group + "/" + file + ".html#" + moduleName;
        }
        return url;
    }

    /**
     * Help topic forwarding to the online help.
     */
    private static final class CheckstyleHelpTopic implements IHelpResource {

        /** The module name. */
        private final String moduleName;

        /**
         * Creates a new help topic for the given module.
         *
         * @param moduleName
         *            module name
         */
        private CheckstyleHelpTopic(String moduleName) {
            this.moduleName = moduleName;
        }

        @Override
        public String getLabel() {
            return null;
        }

        @Override
        public String getHref() {
            return getOnlineHelp(moduleName);
        }

    }

    /**
     * Dynamically created help context for a checkstyle marker.
     */
    private static final class CheckstyleHelpContext implements IContext {

        /** The module name. */
        private final String moduleName;

        /**
         * Creates a help context for the given module name.
         *
         * @param moduleName
         *            the module name
         */
        private CheckstyleHelpContext(String moduleName) {
            this.moduleName = moduleName;
        }

        @Override
        public IHelpResource[] getRelatedTopics() {
            final IHelpResource helpResource = new CheckstyleHelpTopic(moduleName);
            return new IHelpResource[] {
                helpResource,
            };
        }

        @Override
        public String getText() {
            // must be null, because the help manager will only show the URL immediately when no
            // text is
            // defined
            return null;
        }

    }

}
