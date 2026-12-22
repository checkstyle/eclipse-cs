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
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

import net.sf.eclipsecs.core.config.ConfigProperty;
import net.sf.eclipsecs.core.config.meta.ConfigPropertyMetadata;

/**
 * Boolean configuration widget.
 */
public final class ConfigPropertyWidgetBoolean extends AbstractConfigPropertyWidget {

    /** The checkbox. */
    private Button checkbox;

    /**
     * Creates the widget.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property
     */
    private ConfigPropertyWidgetBoolean(Composite parent, ConfigProperty prop) {
        super(parent, prop);
    }

    /**
     * Creates a boolean widget for the given property.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property
     * @return the created widget
     */
    public static ConfigPropertyWidgetBoolean create(Composite parent, ConfigProperty prop) {
        return new ConfigPropertyWidgetBoolean(parent, prop);
    }

    @Override
    protected Control getValueWidget(Composite parent) {
        if (checkbox == null) {

            //
            // Create a check box for selecting true or false.
            //

            checkbox = new Button(parent, SWT.CHECK);
            checkbox.setLayoutData(new GridData());

            final String initValue = getInitValue();
            checkbox.setSelection(Boolean.parseBoolean(initValue));

        }
        return checkbox;
    }

    @Override
    public String getValue() {
        return Boolean.toString(checkbox.getSelection());
    }

    @Override
    public void restorePropertyDefault() {
        final ConfigPropertyMetadata metadata = getConfigProperty().getMetaData();
        final String defaultValue;
        if (metadata.getOverrideDefaultValue() != null) {
            defaultValue = metadata.getOverrideDefaultValue();
        }
        else {
            defaultValue = metadata.getDefaultValue();
        }
        checkbox.setSelection(Boolean.parseBoolean(defaultValue));
    }

}
