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

package net.sf.eclipsecs.core.projectconfig.filters;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.Path;

/**
 * Filters resources that lie within excluded packages. This filter is used for the checkstyle audit
 * function of this plugin.
 *
 */
public class PackageFilter extends AbstractFilter {

    /**
     * Marker string in the filter data, if present the subpackes of a filtered package are not
     * recursively excluded, but only the filtered package itself.
     */
    public static final String RECURSE_OFF_MARKER = "<recurse=false>";

    /** The package filter data. */
    private List<String> data = new ArrayList<>();

    /** Whether to exclude sub-packages. */
    private boolean excludeSubPackages = true;

    /**
     * Creates a filter that filters files by package.
     */
    public PackageFilter() {
    }

    /**
     * Copy constructor.
     *
     * @param other
     *            the filter to copy
     */
    public PackageFilter(PackageFilter other) {
        super(other);
        data = new ArrayList<>(other.data);
        excludeSubPackages = other.excludeSubPackages;
    }

    @Override
    public AuditFilter copy() {
        return new PackageFilter(this);
    }

    @Override
    public boolean accept(Object object) {
        boolean accept = true;
        if (object instanceof final IResource resource) {
            final IContainer folder;
            if (resource instanceof IContainer) {
                folder = (IContainer) resource;
            }
            else {
                folder = resource.getParent();
            }

            final IPath projRelativPath = folder.getProjectRelativePath();

            for (String element : data) {

                if (!RECURSE_OFF_MARKER.equals(element)) {
                    final IPath filteredPath = new Path(element);
                    if (excludeSubPackages && filteredPath.isPrefixOf(projRelativPath)
                        || !excludeSubPackages && filteredPath.equals(projRelativPath)) {
                        accept = false;
                        break;
                    }
                }
            }
        }
        return accept;
    }

    @Override
    public void setFilterData(List<String> filterData) {
        data = filterData;

        if (data.contains(RECURSE_OFF_MARKER)) {
            excludeSubPackages = false;
        }
    }

    @Override
    public List<String> getFilterData() {
        return data;
    }

    @Override
    public String getPresentableFilterData() {

        final StringBuilder buf = new StringBuilder();

        final int size;
        if (data != null) {
            size = data.size();
        }
        else {
            size = 0;
        }
        for (int index = 0; index < size; index++) {
            if (index > 0) {
                buf.append(", ");
            }

            buf.append(data.get(index));
        }

        return buf.toString();
    }

    @Override
    public boolean equals(Object o) {

        if (o == null || !(o instanceof PackageFilter)) {
            return false;
        }
        if (this == o) {
            return true;
        }

        final PackageFilter rhs = (PackageFilter) o;
        return super.equals(o) && Objects.equals(data, rhs.data);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), data);
    }

}
