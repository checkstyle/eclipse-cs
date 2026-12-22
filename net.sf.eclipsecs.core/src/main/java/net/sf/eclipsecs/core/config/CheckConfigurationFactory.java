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

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.dom4j.Document;
import org.dom4j.DocumentException;
import org.dom4j.Element;
import org.dom4j.io.SAXReader;
import org.eclipse.core.runtime.IConfigurationElement;
import org.eclipse.core.runtime.IExtensionRegistry;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.Platform;

import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.config.configtypes.BuiltInConfigurationType;
import net.sf.eclipsecs.core.config.configtypes.ConfigurationType;
import net.sf.eclipsecs.core.config.configtypes.ConfigurationTypes;
import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Used to manage the life cycle of {@code CheckConfiguration} objects.
 */
public final class CheckConfigurationFactory {

    /** Name of the internal file storing the plugin check configurations. */
    protected static final String CHECKSTYLE_CONFIG_FILE = "checkstyle-config.xml";

    /** Name of the actual config file version. */
    private static final String VERSION_5_0_0 = "5.0.0";

    // -@cs[CustomDeclarationOrder] until sevntu.checkstyle/issues/415
    /** The current file version. */
    protected static final String CURRENT_CONFIG_FILE_FORMAT_VERSION = VERSION_5_0_0;

    /** Constant for the extension point id. */
    private static final String CONFIGS_EXTENSION_POINT =
        CheckstylePlugin.PLUGIN_ID + ".configurations";

    /**
     * List of known check configurations. Synchronized because of possible concurrend access.
     */
    private static final List<CheckConfiguration> CONFIGURATIONS =
        Collections.synchronizedList(new ArrayList<CheckConfiguration>());

    /** The default check configuration. */
    private static CheckConfiguration defaultCheckConfig;

    /** The default built-in check configuration. */
    private static CheckConfiguration defaultBuiltInConfig;

    static {
        refresh();
    }

    /**
     * Utility class, not intended to be instantiated.
     */
    private CheckConfigurationFactory() {
    }

    /**
     * Creates a new working set from the existing configurations.
     *
     * @return a new configuration working set
     */
    public static CheckConfigurationWorkingSet newWorkingSet() {
        return new GlobalCheckConfigurationWorkingSet(CONFIGURATIONS,
            getDefaultCheckConfiguration(), defaultBuiltInConfig);
    }

    /**
     * Get an {@code CheckConfiguration} instance by its name.
     *
     * @param name
     *            Name of the requested instance.
     * @return The requested instance or {@code null} if the named instance could not be found.
     */
    public static CheckConfiguration getByName(String name) {
        CheckConfiguration result = null;
        for (CheckConfiguration config : CONFIGURATIONS) {
            if (config.getName().equals(name)) {
                result = config;
                break;
            }
        }
        return result;
    }

    /**
     * Get a list of the currently defined check configurations.
     *
     * @return A list containing all instances.
     */
    public static List<CheckConfiguration> getCheckConfigurations() {
        return Collections.unmodifiableList(CONFIGURATIONS);
    }

    /**
     * Returns the default check configuration if one is set, if none is set the Sun Checks built-in
     * configuration will be returned.
     *
     * @return the default check configuration to use with unconfigured projects
     */
    public static CheckConfiguration getDefaultCheckConfiguration() {
        final CheckConfiguration defaultConfig;
        if (defaultCheckConfig != null) {
            defaultConfig = defaultCheckConfig;
        }
        else if (defaultBuiltInConfig != null) {
            defaultConfig = defaultBuiltInConfig;
        }
        else if (CONFIGURATIONS.isEmpty()) {
            defaultConfig = null;
        }
        else {
            defaultConfig = CONFIGURATIONS.get(0);
        }
        return defaultConfig;
    }

    /**
     * Refreshes the check configurations from the persistent store.
     */
    public static void refresh() {
        try {
            defaultCheckConfig = null;
            defaultBuiltInConfig = null;
            CONFIGURATIONS.clear();
            loadBuiltinConfigurations();
            loadFromPersistence();

        }
        catch (CheckstylePluginException exception) {
            CheckstyleLog.log(exception);
        }
    }

    /**
     * Transfers the internal checkstyle settings and configurations to a new workspace.
     *
     * @param targetWorkspaceRoot
     *            the target workspace root
     * @throws CheckstylePluginException
     *             if the transfer failed
     */
    public static void transferInternalConfiguration(IPath targetWorkspaceRoot)
            throws CheckstylePluginException {

        final IPath targetStateLocation = getTargetStateLocation(targetWorkspaceRoot);

        final File targetLocationFile = targetStateLocation.toFile();

        try {

            targetLocationFile.mkdirs();

            final Path sourcePath =
                CheckstylePlugin.getDefaultPlugin().getStateLocation().toFile().toPath();
            final Path targetPath = targetLocationFile.toPath();

            // copy the entire directory contents
            Files.walkFileTree(sourcePath, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(final Path dir,
                    final BasicFileAttributes attrs)
                        throws IOException {
                    Files.createDirectories(targetPath.resolve(sourcePath.relativize(dir)));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs)
                        throws IOException {
                    Files.copy(file, targetPath.resolve(sourcePath.relativize(file)));
                    return FileVisitResult.CONTINUE;
                }
            });
        }
        catch (IllegalStateException | IOException exception) {
            CheckstylePluginException.rethrow(exception);
        }
    }

    /**
     * Calculates the state location within the given workspace root.
     *
     * @param newWorkspaceRoot
     *            the new workspace root
     * @return the target state location
     */
    private static IPath getTargetStateLocation(IPath newWorkspaceRoot) {
        final IPath currentWorkspaceRoot = Platform.getLocation();
        IPath currentStateLocation = CheckstylePlugin.getDefaultPlugin().getStateLocation();

        IPath targetStateLocation = null;
        if (currentStateLocation != null) {
            final int segmentsToRemove =
                currentStateLocation.matchingFirstSegments(currentWorkspaceRoot);

            // Strip it down to the extension
            currentStateLocation = currentStateLocation.removeFirstSegments(segmentsToRemove);

            // Now add to the target workspace root
            targetStateLocation = newWorkspaceRoot.append(currentStateLocation);
        }
        return targetStateLocation;
    }

    /**
     * Load the check configurations from the persistent state storage.
     *
     * @throws CheckstylePluginException
     *             an unexpected exception occurred
     */
    private static void loadFromPersistence() throws CheckstylePluginException {
        final File configFile = getInternalConfigurationFile();

        //
        // Make sure the files exists, it might not.
        //
        if (configFile.exists()) {
            try (InputStream inStream = new BufferedInputStream(new FileInputStream(configFile))) {
                final SAXReader reader = new SAXReader();
                final Document document = reader.read(inStream);

                final Element root = document.getRootElement();

                final String version = root.attributeValue(XmlTags.VERSION_TAG);
                if (CURRENT_CONFIG_FILE_FORMAT_VERSION.equals(version)) {
                    final String defaultConfigName =
                        root.attributeValue(XmlTags.DEFAULT_CHECK_CONFIG_TAG);

                    CONFIGURATIONS.addAll(getGlobalCheckConfigurations(root));

                    for (CheckConfiguration config : CONFIGURATIONS) {
                        if (config != defaultBuiltInConfig
                            && config.getName().equals(defaultConfigName)) {
                            defaultCheckConfig = config;
                        }
                    }
                }
                else {
                    // the old (pre 4.0.0) configuration files aren't supported
                    // anymore
                    CheckstyleLog.log(null, "eclipse-cs version 3.x type configuration files are "
                        + "not supported anymore.");
                }
            }
            catch (IOException | DocumentException exception) {
                CheckstylePluginException.rethrow(exception, Messages.errorLoadingConfigFile);
            }
        }
    }

    /**
     * Returns the file used to store the check configurations in the state location.
     *
     * @return the internal configuration file
     */
    private static File getInternalConfigurationFile() {
        IPath configPath = CheckstylePlugin.getDefaultPlugin().getStateLocation();
        configPath = configPath.append(CHECKSTYLE_CONFIG_FILE);
        return configPath.toFile();
    }

    /**
     * Loads the built-in check configurations defined in plugin.xml or custom fragments.
     */
    private static void loadBuiltinConfigurations() {

        final IExtensionRegistry pluginRegistry = Platform.getExtensionRegistry();

        final IConfigurationElement[] elements =
            pluginRegistry.getConfigurationElementsFor(CONFIGS_EXTENSION_POINT);

        int currentMaxDefaultWeight = -1;

        CheckConfiguration defaultBuiltInCheckConfig = null;

        for (IConfigurationElement element : elements) {
            final String name = element.getAttribute(XmlTags.NAME_TAG);
            final String description = element.getAttribute(XmlTags.DESCRIPTION_TAG);
            final String location = element.getAttribute(XmlTags.LOCATION_TAG);

            final String defaultWeightAsString = element.getAttribute(XmlTags.DEFAULT_WEIGHT);
            final int defaultWeight;
            if (defaultWeightAsString != null) {
                defaultWeight = Integer.parseInt(defaultWeightAsString);
            }
            else {
                defaultWeight = 0;
            }

            final ConfigurationType configType = ConfigurationTypes.getByInternalName("builtin");

            final Map<String, String> additionalData = new HashMap<>();
            additionalData.put(BuiltInConfigurationType.CONTRIBUTOR_KEY,
                element.getContributor().getName());

            final List<ResolvableProperty> props = new ArrayList<>();
            final IConfigurationElement[] propEls = element.getChildren(XmlTags.PROPERTY_TAG);
            for (IConfigurationElement propEl : propEls) {
                props.add(new ResolvableProperty(propEl.getAttribute(XmlTags.NAME_TAG),
                    propEl.getAttribute(XmlTags.VALUE_TAG)));
            }

            final CheckConfiguration checkConfig = new DefaultCheckConfiguration(name, location,
                description,
                configType, true, props, additionalData);
            CONFIGURATIONS.add(checkConfig);

            if (defaultWeight > currentMaxDefaultWeight) {
                currentMaxDefaultWeight = defaultWeight;
                defaultBuiltInCheckConfig = checkConfig;
            }
        }

        defaultBuiltInConfig = defaultBuiltInCheckConfig;
    }

    /**
     * Gets the check configurations from the configuration file document.
     *
     * @param root
     *            the root element of the plugins central configuration file
     * @return the global check configurations configured therein
     */
    private static List<CheckConfiguration> getGlobalCheckConfigurations(Element root) {

        final List<CheckConfiguration> configs = new ArrayList<>();

        final List<Element> configElements = root.elements(XmlTags.CHECK_CONFIG_TAG);

        for (Element configEl : configElements) {

            final String name = configEl.attributeValue(XmlTags.NAME_TAG);
            final String description = configEl.attributeValue(XmlTags.DESCRIPTION_TAG);
            final String location = configEl.attributeValue(XmlTags.LOCATION_TAG);

            final String type = configEl.attributeValue(XmlTags.TYPE_TAG);
            final ConfigurationType configType = ConfigurationTypes.getByInternalName(type);

            // get resolvable properties
            final List<ResolvableProperty> props = new ArrayList<>();
            final List<Element> propertiesElements = configEl.elements(XmlTags.PROPERTY_TAG);
            for (Element propsEl : propertiesElements) {

                final ResolvableProperty prop =
                    new ResolvableProperty(propsEl.attributeValue(XmlTags.NAME_TAG),
                        propsEl.attributeValue(XmlTags.VALUE_TAG));
                props.add(prop);
            }

            // get additional data
            final Map<String, String> additionalData = new HashMap<>();
            final List<Element> dataElements = configEl.elements(XmlTags.ADDITIONAL_DATA_TAG);
            for (Element dataEl : dataElements) {

                additionalData.put(dataEl.attributeValue(XmlTags.NAME_TAG),
                    dataEl.attributeValue(XmlTags.VALUE_TAG));
            }

            final CheckConfiguration checkConfig = new DefaultCheckConfiguration(name, location,
                description,
                configType, true, props, additionalData);
            configs.add(checkConfig);
        }
        return configs;
    }

}
