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

package net.sf.eclipsecs.ui.config;

import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.swt.graphics.Image;

import net.sf.eclipsecs.core.config.CheckConfiguration;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.config.configtypes.ConfigurationTypesUi;

/**
 * Provides the labels for the audit configuration list display.
 */
public class CheckConfigurationLabelProvider extends LabelProvider {

    /** Singleton instance. */
    public static final CheckConfigurationLabelProvider INSTANCE =
        new CheckConfigurationLabelProvider();

    /**
     * Creates the label provider singleton.
     */
    protected CheckConfigurationLabelProvider() {

    }

    @Override
    public String getText(Object element) {
        final String text;
        if (element instanceof final CheckConfiguration checkConfig) {
            final String suffix;
            if (checkConfig.isGlobal()) {
                suffix = Messages.CheckConfigurationLabelProvider_suffixGlobal;
            }
            else {
                suffix = Messages.CheckConfigurationLabelProvider_suffixLocal;
            }
            text = checkConfig.getName() + " " + suffix;
        }
        else {
            text = super.getText(element);
        }
        return text;
    }

    @Override
    public Image getImage(Object element) {
        Image image = null;
        if (element instanceof final CheckConfiguration checkConfig) {
            image = ConfigurationTypesUi.getConfigurationTypeImage(checkConfig.getType());
        }
        return image;
    }

}
