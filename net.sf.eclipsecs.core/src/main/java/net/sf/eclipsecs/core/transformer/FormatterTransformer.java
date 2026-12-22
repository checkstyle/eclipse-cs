///////////////////////////////////////////////////////////////////////////////////////////////
//
// Copyright (C) 2003-2023  Lukas Frena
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

package net.sf.eclipsecs.core.transformer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import net.sf.eclipsecs.core.CheckstylePlugin;
import net.sf.eclipsecs.core.util.CheckstylePluginException;

/**
 * The Class for transforming the formatter-settings to Checkstyle-rules. A new checkstyle-xml file
 * gets generated.
 *
 */
public class FormatterTransformer {

    /** All discovered transformer classes. */
    private final Map<String, Class<? extends AbstractFormatterTransformationClass>>
        allTransformers;

    /**
     * Creates a new instance of class CheckstyleTransformer.
     *
     * @throws CheckstylePluginException
     *             if an unexpected internal exception occurred
     */
    public FormatterTransformer() {
        this.allTransformers = discoverTransformers();
    }

    /**
     * Method for starting transforming. Converts all formatter-settings to checkstyle-rules.
     *
     * @param path
     *            The path where the checkstyle-xml file gets generated.
     * @param formatterSettings
     *            The formatter settings to transform.
     * @throws CheckstylePluginException
     *             if an error occurs during transformation
     */
    // CheckstyleFileWriter acts on its own parameters
    public void transformRules(final String path, Map<String, String> formatterSettings)
            throws CheckstylePluginException {
        final CheckstyleSetting checkstyleSetting = new CheckstyleSetting();
        loadTransformationClasses(formatterSettings).stream()
            .map(AbstractFormatterTransformationClass::transformRule)
            .forEach(checkstyleSetting::addSetting);
        new CheckstyleFileWriter(checkstyleSetting, path).writeXmlFile();
    }

    /**
     * Loads all transformationclasses that are needed to recognize the formatter-settings. A
     * instance of every loaded class is stored in the field transformationClasses. Gets called by
     * the constructor.
     *
     * @param formatterSettings
     *            the formatter settings
     * @return the list of transformation classes
     * @throws CheckstylePluginException
     *             an unexpected exception occurred
     */
    private List<AbstractFormatterTransformationClass> loadTransformationClasses(
        Map<String, String> formatterSettings)
            throws CheckstylePluginException {
        final List<AbstractFormatterTransformationClass> targetTransformers = new ArrayList<>();
        for (Map.Entry<String, String> entry : formatterSettings.entrySet()) {
            final String rule = entry.getKey();
            final String value = entry.getValue();

            final Class<? extends AbstractFormatterTransformationClass> transformationClass =
                allTransformers.get(rule);

            if (transformationClass != null) {
                try {
                    final AbstractFormatterTransformationClass transObj =
                        transformationClass.getDeclaredConstructor().newInstance();

                    transObj.setValue(value);

                    targetTransformers.add(transObj);

                }
                catch (final ReflectiveOperationException exception) {
                    CheckstylePluginException.rethrow(exception);
                }
            }
        }
        return targetTransformers;
    }

    /**
     * Discovers the formatter transformation classes.
     *
     * @return the discovered transformations by their formatter key
     */
    private static Map<String, Class<? extends AbstractFormatterTransformationClass>>
        discoverTransformers() {
        final String formatterKeyAnnotation = FormatterKey.class.getName();
        final ClassLoader loader =
            CheckstylePlugin.getDefaultPlugin().getAddonExtensionClassLoader();
        final ClassGraph classGraph = new ClassGraph().enableClassLoaders(loader).enableClassInfo()
            .enableAnnotationInfo();
        try (ScanResult scanResult = classGraph.scan()) {
            return scanResult.getClassesWithAnnotation(formatterKeyAnnotation).stream()
                .collect(Collectors.toUnmodifiableMap(
                    classInfo -> {
                        return "org.eclipse.jdt.core.formatter."
                            + classInfo.getAllAnnotationInfo(formatterKeyAnnotation)
                                .getParameterValues().getValue("value");
                    },
                    classInfo -> loadClass(loader, classInfo)));
        }
    }

    /**
     * Attempts to load the transformation class from the given class info.
     *
     * @param loader class loader from which the class must be loaded
     * @param classInfo additional metadata of the class to load
     * @return The loaded transformation class
     * @throws IllegalArgumentException if the class could not be loaded
     */
    private static Class<? extends AbstractFormatterTransformationClass> loadClass(ClassLoader
        loader, ClassInfo classInfo) {
        final String className = classInfo.getName();
        try {
            final Class<?> clazz = Class.forName(className, false, loader);
            return clazz.asSubclass(AbstractFormatterTransformationClass.class);
        }
        catch (ClassNotFoundException exception) {
            throw new IllegalArgumentException("Could not load class " + className, exception);
        }
    }

}
