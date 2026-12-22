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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.Path;
import org.eclipse.core.runtime.URIUtil;
import org.eclipse.osgi.util.NLS;
import org.xml.sax.InputSource;

import com.google.common.io.Closeables;
import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.config.configtypes.ConfigurationType;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * This class acts as wrapper around check configurations to add editing aspects. Check
 * configurations by themself are not editable.
 *
 */
public final class CheckConfigurationWorkingCopy extends AbstractCheckConfiguration {

    /** The source check configuration of the working copy. */
    private final CheckConfiguration sourceCheckConfiguration;

    /** The working set this working copy belongs to. */
    private final CheckConfigurationWorkingSet workingSet;

    /** The edited name of the configuration. */
    private String editedName;

    /** The edited location of the configuration. */
    private String editedLocation;

    /** The edited description of the configuration. */
    private String editedDescription;

    /** The list of resolvable properties. */
    private List<ResolvableProperty> properties = new ArrayList<>();

    /** The map of additional data for this configuration. */
    private Map<String, String> additionalData = new HashMap<>();

    /** Flags if the configuration is dirty. */
    private boolean hasConfigChanged;

    /**
     * Copy constructor.
     *
     * @param other
     *            the working copy to copy
     */
    public CheckConfigurationWorkingCopy(CheckConfigurationWorkingCopy other) {
        sourceCheckConfiguration = other.sourceCheckConfiguration;
        workingSet = other.workingSet;
        editedName = other.editedName;
        editedLocation = other.editedLocation;
        editedDescription = other.editedDescription;
        properties = new ArrayList<>();
        for (ResolvableProperty prop : other.properties) {
            properties.add(new ResolvableProperty(prop));
        }
        additionalData = new HashMap<>(other.additionalData);
        hasConfigChanged = other.hasConfigChanged;
    }

    /**
     * Creates a new working copy from an existing check configuration.
     *
     * @param checkConfigToEdit
     *            the existing check configuration
     * @param workingSet
     *            the working set this working copy belongs to
     */
    public CheckConfigurationWorkingCopy(CheckConfiguration checkConfigToEdit,
        CheckConfigurationWorkingSet workingSet) {
        sourceCheckConfiguration = checkConfigToEdit;
        this.workingSet = workingSet;

        additionalData.putAll(checkConfigToEdit.getAdditionalData());

        final List<ResolvableProperty> props = checkConfigToEdit.getResolvableProperties();
        for (ResolvableProperty prop : props) {
            properties.add(new ResolvableProperty(prop));
        }
    }

    /**
     * Creates a working copy for a new check configuration.
     *
     * @param configType
     *            the type of the new configuration
     * @param workingSet
     *            the working set this working copy belongs to
     * @param global
     *            {@code true} if the new configuration is a global configuration
     */
    public CheckConfigurationWorkingCopy(ConfigurationType configType,
        CheckConfigurationWorkingSet workingSet, boolean global) {

        this.workingSet = workingSet;
        sourceCheckConfiguration =
            new DefaultCheckConfiguration(null, null, null, configType, global, null, null);
    }

    /**
     * Returns the source check configuration of this working copy.
     *
     * @return the source check configuration
     */
    public CheckConfiguration getSourceCheckConfiguration() {
        return sourceCheckConfiguration;
    }

    /**
     * Changes the name of the check configuration.
     *
     * @param name
     *            the new name
     * @throws CheckstylePluginException
     *             if name is {@code null} or empty or a name collision with an existing check
     *             configuration exists
     */
    public void setName(String name) throws CheckstylePluginException {

        if (name == null || name.trim().length() == 0) {
            throw new CheckstylePluginException(Messages.errorConfigNameEmpty);
        }

        final String oldName = getName();
        if (!name.equals(oldName)) {

            editedName = name;

            // Check if the new name is in use
            if (workingSet.isNameCollision(this)) {
                editedName = oldName;
                throw new CheckstylePluginException(NLS.bind(Messages.errorConfigNameInUse, name));
            }
        }
    }

    /**
     * Changes the location of the Checkstyle configuration file.
     *
     * @param location
     *            the new location of Checkstyle configuration file
     * @throws CheckstylePluginException
     *             if location is {@code null} or empty or the Checkstyle configuration file
     *             cannot be resolved
     */
    public void setLocation(String location) throws CheckstylePluginException {
        if (location == null || location.trim().length() == 0) {
            throw new CheckstylePluginException(Messages.errorLocationEmpty);
        }

        final String oldLocation = getLocation();
        if (!location.equals(oldLocation)) {

            try {
                editedLocation = location;

                // test if configuration file exists
                getCheckstyleConfiguration();
            }
            catch (CheckstylePluginException exception) {
                editedLocation = oldLocation;
                CheckstylePluginException.rethrow(exception,
                    NLS.bind(Messages.errorResolveConfigLocation,
                        location, exception.getLocalizedMessage()));
            }
        }
    }

    /**
     * Sets a new description for the check configuration.
     *
     * @param description
     *            the new description
     */
    public void setDescription(String description) {
        final String oldDescription = getDescription();
        if (description == null || !description.equals(oldDescription)) {
            editedDescription = description;
        }
    }

    /**
     * Flags if the working copy changed compared to the original check configuration and needs to
     * be saved.
     *
     * @return {@code true} if the working copy has changes over the original check
     *         configuration
     */
    public boolean isDirty() {
        return !this.equals(sourceCheckConfiguration);
    }

    /**
     * Determines if the checkstyle configuration of this working copy changed. This is used to
     * determine if specific projects need to rebuild afterwards.
     *
     * @return {@code true} if the checkstyle configuration changed.
     */
    public boolean hasConfigurationChanged() {
        return hasConfigChanged
            || !(Objects.equals(getLocation(), sourceCheckConfiguration.getLocation())
                && Objects.equals(getResolvableProperties(),
                    sourceCheckConfiguration.getResolvableProperties())
                && Objects.equals(getAdditionalData(),
                    sourceCheckConfiguration.getAdditionalData()));
    }

    /**
     * Reads the Checkstyle configuration file and builds the list of configured modules. Elements
     * are of type {@code net.sf.eclipsecs.core.config.Module}.
     *
     * @return the list of configured modules in this Checkstyle configuration
     * @throws CheckstylePluginException
     *             error when reading the Checkstyle configuration file
     */
    public List<Module> getModules() throws CheckstylePluginException {
        List<Module> result = null;

        InputSource input = null;

        try {
            input = getCheckstyleConfiguration().getCheckConfigFileInputSource();
            result = ConfigurationReader.read(input);
        }
        finally {
            Closeables.closeQuietly(input.getByteStream());
        }

        return result;
    }

    /**
     * Stores the (edited) list of modules to the Checkstyle configuration file.
     *
     * @param modules
     *            the list of modules to store into the Checkstyle configuration file
     * @throws CheckstylePluginException
     *             error storing the Checkstyle configuration
     */
    public void setModules(List<Module> modules) throws CheckstylePluginException {

        try (ByteArrayOutputStream byteOut = new ByteArrayOutputStream()) {

            // First write to a byte array outputstream
            // because otherwise in an error case the original
            // file would be destroyed
            ConfigurationWriter.write(byteOut, modules, this);

            // all went ok, write to the file
            final File configFile = URIUtil.toFile(getResolvedConfigurationFileUrl().toURI());
            Files.write(configFile.toPath(), byteOut.toByteArray());

            // refresh the files if within the workspace
            // Bug 1251194 - Resource out of sync after performing changes to
            // config
            final IPath path = new Path(configFile.toString());
            final IFile[] files =
                CheckstylePlugin.getWorkspace().getRoot().findFilesForLocation(path);
            for (IFile file : files) {
                try {
                    file.refreshLocal(IResource.DEPTH_ZERO, new NullProgressMonitor());
                }
                catch (CoreException exception) {
                    // NOOP - just ignore
                }
            }

            hasConfigChanged = true;

            // throw away the cached Checkstyle configurations
            CheckConfigurationFactory.refresh();
        }
        catch (IOException | URISyntaxException exception) {
            CheckstylePluginException.rethrow(exception);
        }
    }

    @Override
    public String getName() {
        final String name;
        if (editedName != null) {
            name = editedName;
        }
        else {
            name = getSourceCheckConfiguration().getName();
        }
        return name;
    }

    @Override
    public String getDescription() {
        final String description;
        if (editedDescription != null) {
            description = editedDescription;
        }
        else {
            description = getSourceCheckConfiguration().getDescription();
        }
        return description;
    }

    @Override
    public String getLocation() {
        final String location;
        if (editedLocation != null) {
            location = editedLocation;
        }
        else {
            location = getSourceCheckConfiguration().getLocation();
        }
        return location;
    }

    @Override
    public ConfigurationType getType() {
        return getSourceCheckConfiguration().getType();
    }

    @Override
    public Map<String, String> getAdditionalData() {
        return additionalData;
    }

    @Override
    public List<ResolvableProperty> getResolvableProperties() {
        return properties;
    }

    @Override
    public URL getResolvedConfigurationFileUrl() throws CheckstylePluginException {
        return getType().getResolvedConfigurationFileUrl(this);
    }

    @Override
    public CheckstyleConfigurationFile getCheckstyleConfiguration()
            throws CheckstylePluginException {
        return getType().getCheckstyleConfiguration(this);
    }

    @Override
    public boolean isEditable() {
        return getType().isEditable();
    }

    @Override
    public boolean isConfigurable() {
        return getType().isConfigurable(this);
    }

    @Override
    public boolean isGlobal() {
        return sourceCheckConfiguration.isGlobal();
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof CheckConfiguration)) {
            return false;
        }
        if (this == obj) {
            return true;
        }
        final CheckConfiguration rhs = (CheckConfiguration) obj;
        return Objects.equals(getName(), rhs.getName())
            && Objects.equals(getLocation(), rhs.getLocation())
            && Objects.equals(getDescription(), rhs.getDescription())
            && Objects.equals(getType(), rhs.getType()) && isGlobal() == rhs.isGlobal()
            && Objects.equals(getResolvableProperties(), rhs.getResolvableProperties())
            && Objects.equals(getAdditionalData(), rhs.getAdditionalData());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getName(), getLocation(), getDescription(), getType(), isGlobal(),
            getResolvableProperties(), getAdditionalData());
    }

}
