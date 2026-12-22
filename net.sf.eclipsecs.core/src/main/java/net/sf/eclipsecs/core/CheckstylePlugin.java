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

package net.sf.eclipsecs.core;

import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Plugin;
import org.osgi.framework.BundleContext;

import net.sf.eclipsecs.core.util.EclipseLogHandler;
import net.sf.eclipsecs.core.util.ExtensionClassLoader;

/**
 * The main plugin class to be used in the desktop.
 */
public class CheckstylePlugin extends Plugin {

    /** Identifier of the plug-in. */
    public static final String PLUGIN_ID = "net.sf.eclipsecs.core";

    /** Extension point id for Checkstyle addon providers. */
    private static final String ADDON_PROVIDER_EXT_PT_ID = PLUGIN_ID + ".checkstyleAddonProvider";

    /**
     * Platform Locale.
     */
    private static Locale platformLocale;

    /** The shared instance. */
    private static CheckstylePlugin defaultPlugin;

    /** The addon extension class loader. */
    private ClassLoader addonExtensionClassLoader;

    /**
     * The constructor.
     */
    public CheckstylePlugin() {
        defaultPlugin = this;
    }

    @Override
    public void start(BundleContext context) throws Exception {
        super.start(context);

        addonExtensionClassLoader =
            new ExtensionClassLoader(context.getBundle(), ADDON_PROVIDER_EXT_PT_ID);

        final Logger checkstyleErrorLog =
            Logger.getLogger("com.puppycrawl.tools.checkstyle.ExceptionLog");

        checkstyleErrorLog.addHandler(new EclipseLogHandler(this));
        checkstyleErrorLog.setLevel(Level.ALL);
    }

    /**
     * Returns the shared instance.
     *
     * @return The shared plug-in instance.
     */
    public static CheckstylePlugin getDefaultPlugin() {
        return defaultPlugin;
    }

    /**
     * Returns the workspace instance.
     *
     * @return Workspace instance.
     */
    public static IWorkspace getWorkspace() {
        return ResourcesPlugin.getWorkspace();
    }

    /**
     * Helper method to get the current plattform locale.
     *
     * @return the platform locale
     */
    public static Locale getPlatformLocale() {
        if (platformLocale == null) {
            final String language = Platform.getNL();
            final String[] parts = language.split("_");
            if (parts.length > 0) {
                platformLocale = new Locale(parts[0]);
            }
            else {
                platformLocale = Locale.getDefault();
            }
        }
        return platformLocale;
    }

    /**
     * Sets the platform locale.
     *
     * @param locale
     *            the locale to set
     */
    public static void setPlatformLocale(final Locale locale) {
        platformLocale = locale;
    }

    /**
     * Returns the extension classloader.
     *
     * @return the classloader to use when potentially accessing classes from extending plugins.
     */
    public ClassLoader getAddonExtensionClassLoader() {
        return addonExtensionClassLoader;
    }

}
