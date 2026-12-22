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
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.util.Objects;
import java.util.Optional;

import com.google.common.io.ByteStreams;
import com.puppycrawl.tools.checkstyle.PropertyResolver;
import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.config.CheckstyleConfigurationFile;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Base implementation of {@code IConfigurationType}.
 *
 */
public abstract class AbstractConfigurationType implements ConfigurationType {

    /** The name. */
    private String name;

    /** The internal name. */
    private String internalName;

    /** Flag if creatable. */
    private boolean isCreatable;

    /** Flag if properties are editable. */
    private boolean isEditable;

    /** Flag if configuration file is configurable. */
    private boolean isConfigurable;

    /**
     * Returns the URL of the checkstyle configuration file. Implementors are not expected to open
     * any connection to the URL.
     *
     * @param checkConfiguration
     *            the actual check configuration
     * @return the URL of the checkstyle configuration file
     * @throws IOException
     *             error while resolving the url
     */
    protected abstract URL resolveLocation(CheckConfiguration checkConfiguration)
            throws IOException;

    @Override
    public void initialize(String initName, String initInternalName, String initDefiningPluginId,
        boolean initCreatable, boolean initEditable, boolean initConfigurable) {
        this.name = initName;
        this.internalName = initInternalName;
        this.isCreatable = initCreatable;
        this.isEditable = initEditable;
        this.isConfigurable = initConfigurable;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getInternalName() {
        return internalName;
    }

    @Override
    public boolean isCreatable() {
        return isCreatable;
    }

    @Override
    public boolean isEditable() {
        return isEditable;
    }

    @Override
    public boolean isConfigurable(CheckConfiguration checkConfiguration) {
        return isConfigurable;
    }

    @Override
    public URL getResolvedConfigurationFileUrl(CheckConfiguration checkConfiguration)
            throws CheckstylePluginException {
        URL url = null;

        try {
            url = resolveLocation(checkConfiguration);
        }
        catch (IOException exception) {
            CheckstylePluginException.rethrow(exception);
        }
        return url;
    }

    @Override
    public CheckstyleConfigurationFile getCheckstyleConfiguration(
        CheckConfiguration checkConfiguration)
            throws CheckstylePluginException {

        final CheckstyleConfigurationFile data = new CheckstyleConfigurationFile();

        try {

            // resolve the true configuration file URL
            data.setResolvedConfigFileUrl(resolveLocation(checkConfiguration));

            final URLConnection connection = data.getResolvedConfigFileUrl().openConnection();
            connection.connect();

            // get last modification timestamp
            data.setModificationStamp(connection.getLastModified());

            // get the configuration file data
            final byte[] configurationFileData = getBytesFromUrlConnection(connection);
            data.setCheckConfigFileBytes(configurationFileData);

            // get the properties bundle
            getAdditionPropertiesBundleBytes(data.getResolvedConfigFileUrl())
                .ifPresent(data::setAdditionalPropertyBundleBytes);

            // get the property resolver
            final PropertyResolver resolver = getPropertyResolver(checkConfiguration, data);
            data.setPropertyResolver(resolver);

        }
        catch (IOException | URISyntaxException exception) {
            CheckstylePluginException.rethrow(exception);
        }

        return data;
    }

    /**
     * Retrieves the bytes of an additional properties bundle associated with the Checkstyle
     * configuration.
     *
     * <p>
     * This method attempts to find a {@code .properties} file with the same base name as the
     * provided configuration URL.
     * </p>
     *
     * @param checkConfigUrl
     *            the URL of the Checkstyle configuration file
     * @return an optional containing the bytes of the properties bundle, or empty if it cannot be
     *         loaded
     */
    protected Optional<byte[]> getAdditionPropertiesBundleBytes(URL checkConfigUrl) {
        final String location = checkConfigUrl.toString();

        // Strip file extension
        String propsLocation = null;
        final int lastPointIndex = location.lastIndexOf(".");
        if (lastPointIndex > -1) {
            propsLocation = location.substring(0, lastPointIndex);
        }
        else {
            propsLocation = location;
        }

        propsLocation = propsLocation + ".properties";

        Optional<byte[]> bytes = Optional.empty();
        try {
            final URL propertyFileUrl = URI.create(propsLocation).toURL();
            final URLConnection connection = propertyFileUrl.openConnection();

            bytes = Optional.of(getBytesFromUrlConnection(connection));
        }
        catch (IOException exception) {
            // we won't load the bundle then
            // disabled logging bug #1647602
            // CheckstyleLog.log(ioe);
        }
        return bytes;
    }

    /**
     * Gets the property resolver for this configuration type used to expand property values within
     * the checkstyle configuration.
     *
     * @param config
     *            the actual check configuration
     * @param configFile
     *            the checkstyle configuration file
     * @return the property resolver
     * @throws IOException
     *             error creating the property resolver
     * @throws URISyntaxException
     *             if configuration file URL cannot be resolved
     */
    protected PropertyResolver getPropertyResolver(CheckConfiguration config,
        CheckstyleConfigurationFile configFile)
            throws IOException, URISyntaxException {
        return PropertyResolverFactory.getPropertyResolver(config, configFile);
    }

    /**
     * Reads and returns all bytes from the provided {@code URLConnection}.
     *
     * @param connection
     *            the connection to read from
     * @return the byte array containing the data from the connection
     * @throws IOException
     *             if an I/O error occurs while reading from the connection
     */
    protected byte[] getBytesFromUrlConnection(URLConnection connection) throws IOException {
        try (InputStream in = connection.getInputStream()) {
            return ByteStreams.toByteArray(in);
        }
    }

    @Override
    public void notifyCheckConfigRemoved(CheckConfiguration checkConfiguration)
            throws CheckstylePluginException {
        // standard is that nothing happens
    }

    @Override
    public boolean equals(Object obj) {

        if (obj == null || !(obj instanceof AbstractConfigurationType)) {
            return false;
        }
        if (this == obj) {
            return true;
        }
        final AbstractConfigurationType rhs = (AbstractConfigurationType) obj;
        return isCreatable == rhs.isCreatable && isEditable == rhs.isEditable
            && isConfigurable == rhs.isConfigurable && Objects.equals(name, rhs.name)
            && Objects.equals(internalName, rhs.internalName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, internalName, isCreatable, isEditable, isConfigurable);
    }

}
