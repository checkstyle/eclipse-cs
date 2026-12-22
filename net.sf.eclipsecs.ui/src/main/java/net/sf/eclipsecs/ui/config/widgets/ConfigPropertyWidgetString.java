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

package net.sf.eclipsecs.ui.config.widgets;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Text;

import net.sf.eclipsecs.core.config.ConfigProperty;
import net.sf.eclipsecs.core.config.XmlTags;
import net.sf.eclipsecs.core.config.meta.ConfigPropertyMetadata;

/**
 * A string property configuration widget.
 */
public class ConfigPropertyWidgetString extends AbstractConfigPropertyWidget {

    /** Plain apostrophe constant. */
    private static final String APOSTROPHE_PLAIN = "'";
    /** Escaped apostrophe constant. */
    private static final String APOSTROPHE_ESCAPED = "''";
    /** The text widget. */
    private Text textWidget;

    /**
     * Creates the widget.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property
     */
    protected ConfigPropertyWidgetString(Composite parent, ConfigProperty prop) {
        super(parent, prop);
    }

    /**
     * Creates a new string property widget.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property
     * @return the created widget
     */
    public static ConfigPropertyWidgetString create(Composite parent, ConfigProperty prop) {
        return new ConfigPropertyWidgetString(parent, prop);
    }

    @Override
    protected Control getValueWidget(Composite parent) {

        if (textWidget == null) {

            //
            // Create a text entry field.
            //
            textWidget = new Text(parent, SWT.SINGLE | SWT.BORDER);
            textWidget.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));

            final String initValue = getInitValue();
            if (initValue != null) {
                textWidget.setText(unescape(initValue));
            }
        }

        return textWidget;
    }

    @Override
    public String getValue() {
        String result = textWidget.getText();
        if (result == null) {
            result = "";
        }
        return escape(result);
    }

    /**
     * Replaces escaped apostrophes with plain apostrophes for message properties.
     *
     * @param text
     *            the text to unescape
     * @return the unescaped text
     */
    private String unescape(String text) {
        String escapedText = text;
        // custom messages use MessageFormat, single quote is escaped as 2 single quotes there
        if (XmlTags.MESSAGE_TAG.equals(getConfigProperty().getName())) {
            escapedText = text.replace(APOSTROPHE_ESCAPED, APOSTROPHE_PLAIN);
        }
        return escapedText;
    }

    /**
     * Replaces plain apostrophes with escaped apostrophes for message properties.
     *
     * @param text
     *            the text to escape
     * @return the escaped text
     */
    private String escape(String text) {
        String escapedText = text;
        if (XmlTags.MESSAGE_TAG.equals(getConfigProperty().getName())) {
            escapedText = text.replace(APOSTROPHE_PLAIN, APOSTROPHE_ESCAPED);
        }
        return escapedText;
    }

    @Override
    public void restorePropertyDefault() {
        final ConfigPropertyMetadata metadata = getConfigProperty().getMetaData();
        String defaultValue = metadata.getDefaultValue();
        if (metadata.getOverrideDefaultValue() != null) {
            defaultValue = metadata.getOverrideDefaultValue();
        }
        if (defaultValue == null) {
            defaultValue = "";
        }
        textWidget.setText(defaultValue);
    }

}
