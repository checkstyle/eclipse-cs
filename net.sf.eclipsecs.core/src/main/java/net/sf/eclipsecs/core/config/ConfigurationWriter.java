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

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.dom4j.Branch;
import org.dom4j.Document;
import org.dom4j.DocumentHelper;
import org.dom4j.Element;

import com.google.common.base.Strings;
import net.sf.eclipsecs.core.Messages;
import net.sf.eclipsecs.core.config.savefilter.SaveFilters;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.core.util.XmlUtil;

/**
 * Writes the modules of a checkstyle configuration to an output stream.
 *
 */
public final class ConfigurationWriter {

    /** Hidden default constructor. */
    private ConfigurationWriter() {

    }

    /**
     * Writes a new checkstyle configuration to the output stream.
     *
     * @param out
     *            the output stream to write to
     * @param checkConfig
     *            the Check configuration object
     * @throws CheckstylePluginException
     *             error writing the checkstyle configuration
     */
    public static void writeNewConfiguration(OutputStream out, CheckConfiguration checkConfig)
            throws CheckstylePluginException {

        // write an empty list of modules
        // mandatory modules are added automatically
        write(out, new ArrayList<>(), checkConfig);
    }

    /**
     * Writes the modules of the configuration to the output stream.
     *
     * @param out
     *            the ouput stream.
     * @param modules
     *            the modules
     * @param checkConfig
     *            the Check configuration object
     * @throws CheckstylePluginException
     *             error writing the checkstyle configuration
     */
    public static void write(OutputStream out, List<Module> modules,
        CheckConfiguration checkConfig)
            throws CheckstylePluginException {

        try {
            // pass the configured modules through the save filters
            SaveFilters.process(modules);

            final Document doc = DocumentHelper.createDocument();
            doc.addDocType(XmlTags.MODULE_TAG,
                "-//Checkstyle//DTD Checkstyle Configuration 1.3//EN",
                "https://checkstyle.org/dtds/configuration_1_3.dtd");

            final String lineSeperator = System.lineSeparator();

            final String comment = lineSeperator + "    This configuration file was written by "
                + "the eclipse-cs plugin configuration editor" + lineSeperator;
            doc.addComment(comment);

            // write out name and description as comment
            final String descriptionText;
            if (Strings.emptyToNull(checkConfig.getDescription()) != null) {
                descriptionText = lineSeperator + checkConfig.getDescription() + lineSeperator;
            }
            else {
                descriptionText = "none" + lineSeperator;
            }
            final String description = lineSeperator + "    Checkstyle-Configuration: "
                + checkConfig.getName() + lineSeperator + "    Description: " + descriptionText;
            doc.addComment(description);

            // find the root module (Checker)
            // the root module is the only module that has no parent
            final List<Module> rootModules = getChildModules(null, modules);
            if (rootModules.isEmpty()) {
                throw new CheckstylePluginException(Messages.errorNoRootModule);
            }

            if (rootModules.size() > 1) {
                throw new CheckstylePluginException(Messages.errorMoreThanOneRootModule);
            }

            writeModules(rootModules.get(0), doc, null, modules);

            out.write(XmlUtil.toByteArray(doc));
        }
        catch (IOException exception) {
            CheckstylePluginException.rethrow(exception);
        }
    }

    /**
     * Writes the given module and its remaining children into the result tree.
     *
     * @param module
     *            the module to write
     * @param parent
     *            the parent branch in the result tree
     * @param parentSeverity
     *            the severity inherited from the parent module
     * @param remainingModules
     *            the list of modules that still need to be written
     */
    private static void writeModules(Module module, Branch parent, Severity parentSeverity,
        List<Module> remainingModules) {
        final Element moduleEl = writeModule(module, parent);

        Severity severity = parentSeverity;
        if (module.getSeverity() != null && Severity.INHERIT != module.getSeverity()) {
            // set the parent severity for child modules
            severity = module.getSeverity();
        }

        // remove this module from the list of modules to write
        remainingModules.remove(module);

        final List<Module> childs = getChildModules(module, remainingModules);

        // write child modules recursively
        for (Module child : childs) {
            writeModules(child, moduleEl, severity, remainingModules);
        }
    }

    /**
     * Writes a module to the transformer handler.
     *
     * @param module
     *            the module to write
     * @param parent
     *            the parent element
     * @return the written module element
     */
    private static Element writeModule(Module module, Branch parent) {
        // Start the module
        final Element moduleEl = parent.addElement(XmlTags.MODULE_TAG);
        moduleEl.addAttribute(XmlTags.NAME_TAG, module.getMetaData().identity().internalName());

        // Write comment
        if (Strings.emptyToNull(module.getComment()) != null) {

            final Element metaEl = moduleEl.addElement(XmlTags.METADATA_TAG);
            metaEl.addAttribute(XmlTags.NAME_TAG, XmlTags.COMMENT_ID);
            metaEl.addAttribute(XmlTags.VALUE_TAG, module.getComment());
        }

        // Write severity only if it differs from the parents severity
        if (module.getSeverity() != null && Severity.INHERIT != module.getSeverity()) {

            final Element propertyEl = moduleEl.addElement(XmlTags.PROPERTY_TAG);
            propertyEl.addAttribute(XmlTags.NAME_TAG, XmlTags.SEVERITY_TAG);
            propertyEl.addAttribute(XmlTags.VALUE_TAG, module.getSeverity().getXmlValue());
        }

        // write module id
        if (Strings.emptyToNull(module.getId()) != null) {

            final Element propertyEl = moduleEl.addElement(XmlTags.PROPERTY_TAG);
            propertyEl.addAttribute(XmlTags.NAME_TAG, XmlTags.ID_TAG);
            propertyEl.addAttribute(XmlTags.VALUE_TAG, module.getId());
        }

        // write properties of the module
        module.getProperties().stream().filter(property -> property.getValue() != null)
            .filter(property -> !property.getValue().isEmpty()).filter(property -> {
                return !Objects.equals(property.getValue(),
                    property.getMetaData().getDefaultValue());
            })
            .forEach(property -> {
                final Element propertyEl = moduleEl.addElement(XmlTags.PROPERTY_TAG);
                propertyEl.addAttribute(XmlTags.NAME_TAG, property.getMetaData().getName());
                propertyEl.addAttribute(XmlTags.VALUE_TAG, property.getValue());
            });

        // write custom messages
        for (Map.Entry<String, String> entry : module.getCustomMessages().entrySet()) {

            final Element metaEl = moduleEl.addElement(XmlTags.MESSAGE_TAG);
            metaEl.addAttribute(XmlTags.KEY_TAG, entry.getKey());
            metaEl.addAttribute(XmlTags.VALUE_TAG, entry.getValue());
        }

        // write custom metadata
        for (Map.Entry<String, String> entry : module.getCustomMetaData().entrySet()) {

            final Element metaEl = moduleEl.addElement(XmlTags.METADATA_TAG);
            metaEl.addAttribute(XmlTags.NAME_TAG, entry.getKey());
            metaEl.addAttribute(XmlTags.VALUE_TAG, entry.getValue());
        }

        // Write last enabled severity level
        if (module.getLastEnabledSeverity() != null) {

            final Element metaEl = moduleEl.addElement(XmlTags.METADATA_TAG);
            metaEl.addAttribute(XmlTags.NAME_TAG, XmlTags.LAST_ENABLED_SEVERITY_ID);
            metaEl.addAttribute(XmlTags.VALUE_TAG, module.getLastEnabledSeverity().getXmlValue());
        }

        return moduleEl;
    }

    /**
     * Returns a list of child modules outgoing from a module.
     *
     * @param module
     *            the parent module
     * @param remainingModules
     *            the list of modules that are yet not written
     * @return the list of child modules
     */
    private static List<Module> getChildModules(Module module, List<Module> remainingModules) {
        final List<Module> childModules = new ArrayList<>();

        final String parentInternalName;
        if (module != null) {
            parentInternalName = module.getMetaData().identity().internalName();
        }
        else {
            parentInternalName = null;
        }

        for (Module tmp : remainingModules) {
            final String childParent = tmp.getMetaData().identity().parent();

            // only the checker module has no parent
            if (parentInternalName == null && "Root".equals(childParent)) {
                childModules.add(tmp);
            }
            else if (childParent.equals(parentInternalName)) {
                childModules.add(tmp);
            }
        }

        return childModules;
    }

}
