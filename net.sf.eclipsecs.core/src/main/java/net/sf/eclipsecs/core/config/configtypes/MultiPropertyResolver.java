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

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.resources.IProject;

import com.puppycrawl.tools.checkstyle.PropertyResolver;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;

/**
 * This property resolver is able to aggregate a list of child property resolvers, where each child
 * resolver looks for different properties and may have different ways of finding properties. The
 * child resolvers are asked to resolve the properties in the order they are added. This
 * PropertyResolver adds the property chaining feature, to allow properties within properties.
 *
 */
public class MultiPropertyResolver implements PropertyResolver, ContextAware {

    /** The list of PropertyResolvers. */
    private List<PropertyResolver> childResolvers = new ArrayList<>();

    /**
     * Creates a new instance.
     */
    public MultiPropertyResolver() {
    }

    /**
     * Adds a PropertyResolver to this aggregation property resolver.
     *
     * @param resolver
     *            the PropertyResolver to add
     */
    public void addPropertyResolver(PropertyResolver resolver) {
        childResolvers.add(resolver);
    }

    @Override
    public void setProjectContext(IProject project) {

        // propagate context to the childs
        for (PropertyResolver childResolver : childResolvers) {
            if (childResolver instanceof ContextAware) {
                ((ContextAware) childResolver).setProjectContext(project);
            }
        }
    }

    @Override
    public String resolve(String property) {

        String value = null;

        for (PropertyResolver childResolver : childResolvers) {
            value = childResolver.resolve(property);

            if (value != null) {
                break;
            }
        }

        try {

            // property chaining - might recurse internally
            while (PropertyUtil.hasUnresolvedProperties(value)) {
                value = PropertyUtil.replaceProperties(value, this);
            }
        }
        catch (CheckstyleException exception) {
            throw new RuntimeException("Failed to resolve property value: " + value, exception);
        }

        return value;
    }

}
