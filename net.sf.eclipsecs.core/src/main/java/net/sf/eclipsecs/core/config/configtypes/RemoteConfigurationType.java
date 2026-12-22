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
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.eclipse.core.runtime.IPath;
import org.eclipse.equinox.security.storage.EncodingUtils;
import org.eclipse.equinox.security.storage.ISecurePreferences;
import org.eclipse.equinox.security.storage.SecurePreferencesFactory;
import org.eclipse.equinox.security.storage.StorageException;
import org.eclipse.osgi.util.NLS;

import com.google.common.io.ByteStreams;
import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.core.config.CheckstyleConfigurationFile;
import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * Implementation of a check configuration that uses an exteral checkstyle configuration file.
 *
 */
public class RemoteConfigurationType extends AbstractConfigurationType {

    /** Key to access the information if the configuration should be cached. */
    public static final String KEY_CACHE_CONFIG = "cache-file";

    /** Key to access the path of the cached configuration file. */
    public static final String KEY_CACHE_FILE_LOCATION = "cache-file-location";

    /** Key to access the path of the cached property file. */
    public static final String KEY_CACHE_PROPS_FILE_LOCATION = "cache-props-file-location";

    /** Key to access the username. */
    public static final String KEY_USERNAME = "username";

    /** Key to access the password. */
    public static final String KEY_PASSWORD = "password";

    /** Key to access the max redirect networking property. */
    public static final String KEY_MAX_REDIRECTS = "http.maxRedirects";

    /** Connect and read timeout in milliseconds. */
    private static final int TIMEOUT = 10000;

    /** URLs that have failed with HTTP 401. */
    private static final Set<String> FAILED_WITH_401_URLS = new HashSet<>();

    /**
     * Creates a new instance.
     */
    public RemoteConfigurationType() {
    }

    @Override
    public CheckstyleConfigurationFile getCheckstyleConfiguration(
        CheckConfiguration checkConfiguration)
            throws CheckstylePluginException {

        final boolean useCacheFile =
            Boolean.parseBoolean(checkConfiguration.getAdditionalData().get(KEY_CACHE_CONFIG));

        final CheckstyleConfigurationFile data = new CheckstyleConfigurationFile();

        final String currentRedirects = System.getProperty(KEY_MAX_REDIRECTS);

        try {

            // resolve the true configuration file URL
            data.setResolvedConfigFileUrl(resolveLocation(checkConfiguration));

            boolean originalFileSuccess = false;
            byte[] configurationFileData = null;

            try {
                System.setProperty(KEY_MAX_REDIRECTS, "3");

                final URLConnection connection = data.getResolvedConfigFileUrl().openConnection();

                final RemoteConfigAuthenticator auth =
                    RemoteConfigAuthenticator.create(data.getResolvedConfigFileUrl());
                if (auth != null) {
                    connection.setRequestProperty("Authorization", auth.basicAuthHeaderValue);
                }

                // get the configuration file data
                configurationFileData = getBytesFromUrlConnection(connection);

                // get last modification timestamp
                data.setModificationStamp(connection.getLastModified());

                originalFileSuccess = true;
            }
            catch (IOException exception) {
                if (useCacheFile) {
                    configurationFileData = getBytesFromCacheFile(checkConfiguration);
                }
                else {
                    throw exception;
                }
            }

            data.setCheckConfigFileBytes(configurationFileData);

            final Optional<byte[]> additionalPropertiesBytes =
                getPropertiesBundle(originalFileSuccess, useCacheFile, data, checkConfiguration);
            additionalPropertiesBytes.ifPresent(data::setAdditionalPropertyBundleBytes);

            // get the property resolver
            data.setPropertyResolver(getPropertyResolver(checkConfiguration, data));

            // write to cache file
            if (originalFileSuccess && useCacheFile) {
                writeToCacheFile(checkConfiguration, configurationFileData,
                    additionalPropertiesBytes.orElse(null));
            }

        }
        catch (UnknownHostException exception) {
            CheckstylePluginException.rethrow(exception, NLS
                .bind(Messages.RemoteConfigurationType_errorUnknownHost, exception.getMessage()));
        }
        catch (FileNotFoundException exception) {
            CheckstylePluginException.rethrow(exception, NLS
                .bind(Messages.RemoteConfigurationType_errorFileNotFound, exception.getMessage()));
        }
        catch (IOException | URISyntaxException exception) {
            CheckstylePluginException.rethrow(exception);
        }
        finally {
            if (currentRedirects != null) {
                System.setProperty(KEY_MAX_REDIRECTS, currentRedirects);
            }
            else {
                System.getProperties().remove(KEY_MAX_REDIRECTS);
            }
        }

        return data;
    }

    /**
     * Loads the addition properties bundle for the given configuration.
     *
     * @param originalFileSuccess
     *            whether the original file was resolved successfully
     * @param useCacheFile
     *            whether a cached file should be used
     * @param data
     *            the configuration file data
     * @param checkConfiguration
     *            the check configuration
     * @return the bundle bytes if available
     */
    private Optional<byte[]> getPropertiesBundle(boolean originalFileSuccess, boolean useCacheFile,
        CheckstyleConfigurationFile data, CheckConfiguration checkConfiguration) {
        Optional<byte[]> bundle = Optional.empty();
        if (originalFileSuccess) {
            bundle = getAdditionPropertiesBundleBytes(data.getResolvedConfigFileUrl());
        }
        if (useCacheFile) {
            bundle = getBytesFromCacheBundleFile(checkConfiguration);
        }
        return bundle;
    }

    @Override
    protected URL resolveLocation(CheckConfiguration checkConfiguration) throws IOException {
        return new URL(checkConfiguration.getLocation());
    }

    @Override
    public void notifyCheckConfigRemoved(CheckConfiguration checkConfiguration)
            throws CheckstylePluginException {
        super.notifyCheckConfigRemoved(checkConfiguration);

        // remove authentication info
        RemoteConfigAuthenticator
            .removeCachedAuthInfo(checkConfiguration.getResolvedConfigurationFileUrl());

        final boolean useCacheFile =
            Boolean.parseBoolean(checkConfiguration.getAdditionalData().get(KEY_CACHE_CONFIG));

        if (useCacheFile) {
            // remove the cached configuration file from the workspace metadata
            final String cacheFileLocation =
                checkConfiguration.getAdditionalData().get(KEY_CACHE_FILE_LOCATION);

            IPath cacheFilePath = CheckstylePlugin.getDefaultPlugin().getStateLocation();
            cacheFilePath = cacheFilePath.append(cacheFileLocation);
            final File cacheFile = cacheFilePath.toFile();
            cacheFile.delete();
        }
    }

    /**
     * Method to get an input stream to the cached configuration file.
     *
     * @param checkConfig
     *            the check configuration
     * @return the input stream
     * @throws IOException
     *             error getting the stream (file does not exist)
     */
    private byte[] getBytesFromCacheFile(CheckConfiguration checkConfig) throws IOException {
        final String cacheFileLocation =
            checkConfig.getAdditionalData().get(KEY_CACHE_FILE_LOCATION);

        IPath cacheFilePath = CheckstylePlugin.getDefaultPlugin().getStateLocation();
        cacheFilePath = cacheFilePath.append(cacheFileLocation);
        final File cacheFile = cacheFilePath.toFile();

        final URL configUrl = cacheFile.toURI().toURL();
        final URLConnection connection = configUrl.openConnection();

        return getBytesFromUrlConnection(connection);
    }

    /**
     * Method to get an input stream to the cached bundle file.
     *
     * @param checkConfig
     *            the check configuration
     * @return the input stream
     * @throws IOException
     *             error getting the stream (file does not exist)
     */
    private Optional<byte[]> getBytesFromCacheBundleFile(CheckConfiguration checkConfig) {
        Optional<byte[]> bytes = Optional.empty();
        final String cacheFileLocation =
            checkConfig.getAdditionalData().get(KEY_CACHE_PROPS_FILE_LOCATION);

        // bug 1748626
        if (cacheFileLocation != null) {
            try {
                IPath cacheFilePath = CheckstylePlugin.getDefaultPlugin().getStateLocation();
                cacheFilePath = cacheFilePath.append(cacheFileLocation);
                final File cacheFile = cacheFilePath.toFile();

                final URL configUrl = cacheFile.toURI().toURL();
                final URLConnection connection = configUrl.openConnection();

                bytes = Optional.of(getBytesFromUrlConnection(connection));
            }
            catch (IOException exception) {
                // we won't load the bundle then
                // disabled logging bug #1647602
                // CheckstyleLog.log(ioe);
            }
        }
        return bytes;
    }

    /**
     * Writes the configuration bytes into the cache file of the given configuration.
     *
     * @param checkConfig
     *            the check configuration
     * @param configFileBytes
     *            the configuration file bytes
     * @param bundleBytes
     *            the addition properties bundle bytes
     */
    private void writeToCacheFile(CheckConfiguration checkConfig, byte[] configFileBytes,
        byte[] bundleBytes) {

        final String cacheFileLocation =
            checkConfig.getAdditionalData().get(KEY_CACHE_FILE_LOCATION);

        IPath cacheFilePath = CheckstylePlugin.getDefaultPlugin().getStateLocation();
        cacheFilePath = cacheFilePath.append(cacheFileLocation);
        final File cacheFile = cacheFilePath.toFile();

        try {
            Files.write(cacheFile.toPath(), configFileBytes);
        }
        catch (IOException exception) {
            CheckstyleLog.log(exception,
                NLS.bind(Messages.RemoteConfigurationType_msgRemoteCachingFailed,
                    checkConfig.getName(), checkConfig.getLocation()));
        }

        if (bundleBytes != null) {

            final String propsCacheFileLocation =
                checkConfig.getAdditionalData().get(KEY_CACHE_PROPS_FILE_LOCATION);

            IPath propsCacheFilePath = CheckstylePlugin.getDefaultPlugin().getStateLocation();
            propsCacheFilePath = propsCacheFilePath.append(propsCacheFileLocation);
            final File propsCacheFile = propsCacheFilePath.toFile();

            try {
                Files.write(propsCacheFile.toPath(), bundleBytes);
            }
            catch (IOException exception) {
                // ignore this since there simply might be no properties file
            }
        }
    }

    @Override
    protected byte[] getBytesFromUrlConnection(URLConnection connection) throws IOException {
        // set timeouts - bug 2941010
        connection.setConnectTimeout(TIMEOUT);
        connection.setReadTimeout(TIMEOUT);

        if (connection instanceof HttpURLConnection) {

            if (!FAILED_WITH_401_URLS.contains(connection.getURL().toString())) {

                final HttpURLConnection httpConn = (HttpURLConnection) connection;
                httpConn.setInstanceFollowRedirects(true);
                httpConn.connect();
                if (httpConn.getResponseCode() == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    try {
                        RemoteConfigAuthenticator.removeCachedAuthInfo(connection.getURL());
                    }
                    catch (CheckstylePluginException exception) {
                        CheckstyleLog.log(exception);
                    }

                    // add to 401ed URLs
                    FAILED_WITH_401_URLS.add(connection.getURL().toString());
                    throw new IOException(Messages.RemoteConfigurationType_msgUnAuthorized);
                }
            }
            else {
                // don't retry since we just get another 401
                throw new IOException(Messages.RemoteConfigurationType_msgUnAuthorized);
            }
        }

        try (InputStream in = connection.getInputStream()) {
            return ByteStreams.toByteArray(in);
        }
    }

    /**
     * Support for http authentication.
     *
     */
    public static final class RemoteConfigAuthenticator {

        /**
         * Username for HTTP Basic Auth.
         */
        private final String username;
        /**
         * Password for HTTP Basic Auth.
         */
        private final String password;
        /**
         * Basic Auth Header Value.
         */
        private final String basicAuthHeaderValue;

        /**
         * Creates a new RemoteConfigAuthenticator instance.
         *
         * @param username
         *            Username for HTTP Basic Auth
         * @param password
         *            Password for HTTP Basic Auth
         * @param basicAuthHeaderValue
         *            Basic Auth Header Value
         */
        private RemoteConfigAuthenticator(String username, String password,
            String basicAuthHeaderValue) {
            this.username = username;
            this.password = password;
            this.basicAuthHeaderValue = basicAuthHeaderValue;
        }

        /**
         * Returns the stored authentication for the given check configuration URL.
         *
         * @param resolvedCheckConfigurationUrl
         *            the configuration URL
         * @return the authentication object or {@code null} if none is stored
         */
        public static RemoteConfigAuthenticator create(URL resolvedCheckConfigurationUrl) {
            RemoteConfigAuthenticator auth = null;
            try {
                final ISecurePreferences prefs = SecurePreferencesFactory.getDefault()
                    .node(getSecureStoragePath(resolvedCheckConfigurationUrl));

                final String userName = prefs.get(KEY_USERNAME, null);
                final String password = prefs.get(KEY_PASSWORD, null);

                if (userName != null && password != null) {
                    final String unencodedHeader = userName + ":" + password;
                    final String basicAuthHeaderValue =
                        "Basic " + Base64.getEncoder().encodeToString(unencodedHeader.getBytes());
                    auth = new RemoteConfigAuthenticator(userName, password, basicAuthHeaderValue);
                }
            }
            catch (CheckstylePluginException | StorageException exception) {
                CheckstyleLog.log(exception);
            }

            return auth;
        }

        /**
         * Stores the credentials to the key ring.
         *
         * @param resolvedCheckConfigurationUrl
         *            the url
         * @param userName
         *            the user name
         * @param password
         *            the password
         */
        public static void storeCredentials(URL resolvedCheckConfigurationUrl, String userName,
            String password) {

            try {

                // store authorization info to the internal key ring
                final ISecurePreferences prefs = SecurePreferencesFactory.getDefault()
                    .node(getSecureStoragePath(resolvedCheckConfigurationUrl));

                prefs.put(KEY_USERNAME, userName, false);
                prefs.put(KEY_PASSWORD, password, true);

                FAILED_WITH_401_URLS.remove(resolvedCheckConfigurationUrl.toString());
            }
            catch (CheckstylePluginException | StorageException exception) {
                CheckstyleLog.log(exception);
            }
        }

        /**
         * Removes the authentication info from the session cache.
         *
         * @param resolvedCheckConfigurationUrl
         *            the check configuration URL
         * @throws CheckstylePluginException
         *             if the authentication could not be removed
         */
        public static void removeCachedAuthInfo(URL resolvedCheckConfigurationUrl)
                throws CheckstylePluginException {
            FAILED_WITH_401_URLS.remove(resolvedCheckConfigurationUrl.toString());

            final String storagePath = getSecureStoragePath(resolvedCheckConfigurationUrl);

            if (SecurePreferencesFactory.getDefault().nodeExists(storagePath)) {

                final ISecurePreferences prefs = SecurePreferencesFactory.getDefault()
                    .node(getSecureStoragePath(resolvedCheckConfigurationUrl));
                prefs.removeNode();
            }
        }

        /**
         * Converts the given configuration URL into a secure storage path.
         *
         * @param resolvedCheckConfigurationUrl
         *            the resolved configuration URL
         * @return the secure storage path
         * @throws CheckstylePluginException
         *             an unexpected exception occurred
         */
        private static String getSecureStoragePath(URL resolvedCheckConfigurationUrl)
                throws CheckstylePluginException {

            // convert the config url to a hash, because storage paths can only
            // be 128 chars long
            // and config URLs are very likely to be longer
            String urlHash = null;

            try {

                final MessageDigest digest = MessageDigest.getInstance("MD5");
                final byte[] hash =
                    digest.digest(resolvedCheckConfigurationUrl.toExternalForm().getBytes("UTF-8"));
                urlHash = EncodingUtils.encodeBase64(hash);

                urlHash = urlHash.replace('/', '_');
                urlHash = urlHash.replace('\\', '_');
            }
            catch (NoSuchAlgorithmException | UnsupportedEncodingException exception) {
                CheckstylePluginException.rethrow(exception);
            }
            return "eclipse-cs/" + urlHash;
        }

        /**
         * Returns the stored username.
         *
         * @return the username
         */
        public String getUsername() {
            return username;
        }

        /**
         * Returns the stored password.
         *
         * @return the password
         */
        public String getPassword() {
            return password;
        }

    }

}
