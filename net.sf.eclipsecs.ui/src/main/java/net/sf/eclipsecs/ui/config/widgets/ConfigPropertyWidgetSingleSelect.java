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

import java.util.Iterator;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

import net.sf.eclipsecs.core.config.ConfigProperty;
import net.sf.eclipsecs.core.config.meta.ConfigPropertyMetadata;

/**
 * Configuration widget that allows for selecting one value from a set of values.
 */
public final class ConfigPropertyWidgetSingleSelect extends AbstractConfigPropertyWidget {

    /** The combo item. */
    private Combo comboItem;

    /**
     * Creates the widget.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property
     */
    private ConfigPropertyWidgetSingleSelect(Composite parent, ConfigProperty prop) {
        super(parent, prop);
    }

    /**
     * Creates a single select property widget for the given parent and property.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property to edit
     * @return the created single select property widget
     */
    public static ConfigPropertyWidgetSingleSelect create(Composite parent, ConfigProperty prop) {
        return new ConfigPropertyWidgetSingleSelect(parent, prop);
    }

    @Override
    protected Control getValueWidget(Composite parent) {
        if (comboItem == null) {
            //
            // Create a combo box for selecting a value from the enumeration.
            //
            final List<String> valueList =
                getConfigProperty().getMetaData().getPropertyEnumeration();
            final String[] valueLabels = new String[valueList.size()];
            int initialIndex = 0;
            final String initValue = getInitValue();
            final Iterator<String> iter = valueList.iterator();
            for (int index = 0; iter.hasNext(); index++) {
                final String value = iter.next();
                valueLabels[index] = value;
                if (initValue != null && initValue.equals(value)) {
                    initialIndex = index;
                }
            }
            comboItem = new Combo(parent, SWT.NONE | SWT.DROP_DOWN | SWT.READ_ONLY);
            comboItem.setLayoutData(new GridData());
            comboItem.setItems(valueLabels);
            comboItem.select(initialIndex);
        }

        return comboItem;
    }

    @Override
    public String getValue() {
        return comboItem.getItem(comboItem.getSelectionIndex());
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
        if (defaultValue == null) {
            comboItem.select(0);
        }
        else {
            comboItem.select(comboItem.indexOf(defaultValue));
        }
    }

}
