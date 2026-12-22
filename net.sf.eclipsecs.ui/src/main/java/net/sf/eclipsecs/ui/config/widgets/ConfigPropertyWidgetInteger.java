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
import net.sf.eclipsecs.core.config.meta.ConfigPropertyMetadata;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.util.SwtUtil;

/**
 * A string property configuration widget.
 */
public final class ConfigPropertyWidgetInteger extends AbstractConfigPropertyWidget {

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
    private ConfigPropertyWidgetInteger(Composite parent, ConfigProperty prop) {
        super(parent, prop);
    }

    /**
     * Creates a new integer property widget for the given property.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the configuration property
     * @return the newly-created widget
     */
    public static ConfigPropertyWidgetInteger create(Composite parent, ConfigProperty prop) {
        return new ConfigPropertyWidgetInteger(parent, prop);
    }

    @Override
    protected Control getValueWidget(Composite parent) {

        if (textWidget == null) {

            //
            // Create a text entry field.
            //
            textWidget = new Text(parent, SWT.SINGLE | SWT.BORDER);
            textWidget.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
            SwtUtil.addOnlyDigitInputSupport(textWidget);

            final String initValue = getInitValue();
            if (initValue != null) {
                textWidget.setText(initValue);
            }
        }

        return textWidget;
    }

    @Override
    public String getValue() {
        String result = textWidget.getText();
        if (result == null) {
            result = new String();
        }
        return result;
    }

    @Override
    public void restorePropertyDefault() {
        final ConfigPropertyMetadata metadata = getConfigProperty().getMetaData();
        String defaultValue = metadata.getDefaultValue();
        if (metadata.getOverrideDefaultValue() != null) {
            defaultValue = metadata.getOverrideDefaultValue();
        }
        if (defaultValue == null) {
            defaultValue = new String();
        }
        textWidget.setText(defaultValue);
    }

    @Override
    public void validate() throws CheckstylePluginException {
        try {
            //
            // Parse the value to see if an exception gets thrown.
            //
            Integer.parseInt(textWidget.getText());
        }
        catch (NumberFormatException exception) {
            CheckstylePluginException.rethrow(exception, exception.getLocalizedMessage());
        }
    }

}
