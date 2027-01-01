///////////////////////////////////////////////////////////////////////////////////////////////
//
// Copyright (C) 2003-2023 the original author or authors.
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

package net.sf.eclipsecs.ui.properties;

import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.CheckboxTableViewer;
import org.eclipse.jface.viewers.ICheckStateProvider;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;

import net.sf.eclipsecs.core.projectconfig.filters.AuditFilter;
import net.sf.eclipsecs.core.util.CheckstylePluginException;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.Messages;
import net.sf.eclipsecs.ui.properties.filter.FilterEditor;
import net.sf.eclipsecs.ui.properties.filter.PluginFilterEditors;

/**
 * Composite of the checkstyle property page allowing to configure the filters of the project
 * configuration.
 *
 */
public class FilterSettings extends Composite {

    /** Height in pixels of the filter list. */
    private static final int FILTER_LIST_HEIGHT = 100;

    /**
     * Creates the filter settings composite.
     *
     * @param parent
     *            the parent composite
     * @param style
     *            the widget style
     * @param project
     *            the project
     * @param filters
     *            the filters to configure
     * @param markDirty
     *            callback to mark the property page as dirty
     */
    public FilterSettings(Composite parent, int style, IProject project, List<AuditFilter> filters,
        Runnable markDirty) {
        super(parent, style);
        setLayout(new FillLayout());

        final Group group = new Group(this, style);

        group.setText(Messages.CheckstylePropertyPage_titleFilterGroup);
        GridLayoutFactory.fillDefaults().numColumns(2).applyTo(group);

        final CheckboxTableViewer filterList = createFilterList(group, project);
        GridDataFactory.fillDefaults().grab(true, true).applyTo(filterList.getTable());

        final Button btnEditFilter = new Button(group, SWT.PUSH);
        GridDataFactory.fillDefaults().align(SWT.FILL, SWT.BEGINNING).applyTo(btnEditFilter);

        // Description
        final Label lblDesc = new Label(group, SWT.LEFT);
        lblDesc.setText(Messages.CheckstylePropertyPage_lblDescription);
        GridDataFactory.fillDefaults().span(2, 1).applyTo(lblDesc);

        final Text txtFilterDescription = new Text(group,
            SWT.LEFT | SWT.WRAP | SWT.MULTI | SWT.READ_ONLY | SWT.BORDER | SWT.VERTICAL);
        GridDataFactory.fillDefaults().span(2, 1).grab(true, true)
            .hint(SWT.DEFAULT, FILTER_LIST_HEIGHT).applyTo(txtFilterDescription);

        filterList.addSelectionChangedListener(event -> {
            if (event.getStructuredSelection()
                .getFirstElement() instanceof final AuditFilter filterDef) {
                txtFilterDescription.setText(filterDef.getDescription());
                // activate edit button
                btnEditFilter.setEnabled(PluginFilterEditors.hasEditor(filterDef));
            }
        });

        btnEditFilter.setText(Messages.CheckstylePropertyPage_btnChangeFilter);
        btnEditFilter.addSelectionListener(SelectionListener.widgetSelectedAdapter(event -> {
            openFilterEditor(filterList.getSelection(), filterList, project);
            markDirty.run();
        }));

        // intialize filter list
        filterList.setInput(filters);

        btnEditFilter.setEnabled(false);
    }

    /**
     * Creates the check list of the filters.
     *
     * @param group
     *            the parent group
     * @param project
     *            the project
     * @return the created filter list
     */
    private CheckboxTableViewer createFilterList(Group group, IProject project) {
        final CheckboxTableViewer filterList = CheckboxTableViewer.newCheckList(group, SWT.BORDER);
        filterList.setLabelProvider(new FilterListLabelProvider());
        filterList.setContentProvider(ArrayContentProvider.getInstance());
        filterList.setCheckStateProvider(new FilterListCheckStateProvider());
        filterList.addDoubleClickListener(
            event -> openFilterEditor(event.getSelection(), filterList, project));
        filterList.addCheckStateListener(event -> {
            if (event.getElement() instanceof final AuditFilter filter) {
                if (filter.isReadonly()) {
                    event.getCheckable().setChecked(event.getElement(), true);
                }
                else {
                    filter.setEnabled(event.getChecked());
                }
            }
        });
        return filterList;
    }

    /**
     * Open the filter editor on a given selection of the list.
     *
     * @param selection
     *            the selection
     * @param filterList
     *            the filter list
     * @param project
     *            the project
     */
    private void openFilterEditor(ISelection selection, CheckboxTableViewer filterList,
        IProject project) {
        if (selection instanceof final IStructuredSelection structuredSelection) {
            if (structuredSelection.getFirstElement() instanceof final AuditFilter filterDef) {
                try {
                    if (PluginFilterEditors.hasEditor(filterDef)) {
                        final FilterEditor editableFilter =
                            PluginFilterEditors.getNewEditor(filterDef);
                        editableFilter.setInputProject(project);
                        editableFilter.setFilterData(filterDef.getFilterData());

                        if (Window.OK == editableFilter.openEditor(getShell())) {
                            filterDef.setFilterData(editableFilter.getFilterData());
                            filterList.refresh();
                        }
                    }
                }
                catch (CheckstylePluginException exception) {
                    CheckstyleUiPlugin.errorDialog(getShell(), exception, true);
                }
            }
        }
    }

    /**
     * Label provider showing the name and the presentable filter data of a filter.
     *
     */
    private static final class FilterListLabelProvider extends LabelProvider {

        /**
         * Creates a new instance.
         */
        private FilterListLabelProvider() {
        }

        @Override
        public String getText(Object element) {
            final StringBuilder buf = new StringBuilder();
            if (element instanceof final AuditFilter filter) {
                buf.append(filter.getName());
                if (filter.getPresentableFilterData() != null) {
                    buf.append(": ").append(filter.getPresentableFilterData());
                }
            }
            else {
                buf.append(super.getText(element));
            }
            return buf.toString();
        }

    }

    /**
     * Check state provider reflecting the enabled state of the filters.
     *
     */
    private static final class FilterListCheckStateProvider implements ICheckStateProvider {

        /**
         * Creates a new instance.
         */
        private FilterListCheckStateProvider() {
        }

        @Override
        public boolean isChecked(Object element) {
            return ((AuditFilter) element).isEnabled();
        }

        @Override
        public boolean isGrayed(Object element) {
            return ((AuditFilter) element).isReadonly();
        }

    }

}
