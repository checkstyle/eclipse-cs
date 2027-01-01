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

package net.sf.eclipsecs.ui.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.viewers.ViewerFilter;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.KeyListener;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.ui.dialogs.FilteredTree;
import org.eclipse.ui.dialogs.PatternFilter;

import net.sf.eclipsecs.core.config.Module;
import net.sf.eclipsecs.core.config.meta.MetadataFactory;
import net.sf.eclipsecs.core.config.meta.RuleGroupMetadata;
import net.sf.eclipsecs.core.config.meta.RuleMetadata;
import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.Messages;

/**
 * Composite providing a filterable tree viewer with all available Checkstyle modules and controls
 * to add selected modules to a configuration.
 *
 */
public final class AvailableModulesViewer extends Composite {

    /** The filtered tree viewer for available modules. */
    private final FilteredTree treeViewer;
    /** The add button for adding modules. */
    private final Button addButton;
    /** The callback for adding new modules. */
    private final Consumer<List<RuleMetadata>> newModule;

    /**
     * Creates the available modules viewer.
     *
     * @param parent
     *            the parent composite
     * @param style
     *            the style of the composite
     * @param labelProvider
     *            the label provider for the tree viewer
     * @param configurable
     *            whether the add button is enabled
     * @param newModule
     *            the callback for adding new modules
     * @param selectionChanged
     *            the callback for selection changes
     */
    public AvailableModulesViewer(Composite parent, int style,
        AvailableModulesViewerLabelProvider labelProvider, boolean configurable,
        Consumer<List<RuleMetadata>> newModule, Consumer<Object> selectionChanged) {
        super(parent, style);
        this.newModule = newModule;

        setLayout(new FillLayout());

        final Group knownModules = new Group(this, SWT.NULL);
        GridLayoutFactory.swtDefaults().applyTo(knownModules);
        knownModules.setText(Messages.CheckConfigurationConfigureDialog_lblAvailableModules);

        this.treeViewer =
            new FilteredTree(knownModules, SWT.MULTI | SWT.H_SCROLL | SWT.V_SCROLL | SWT.BORDER,
                new ModulePatternFilter(), true, true);
        GridDataFactory.create(GridData.FILL_BOTH).applyTo(treeViewer.getViewer().getControl());
        treeViewer.getViewer().setContentProvider(MetaDataContentProvider.INSTANCE);
        treeViewer.getViewer().setLabelProvider(labelProvider);
        treeViewer.getViewer().setComparator(new ViewerComparator());
        treeViewer.getViewer().addSelectionChangedListener(event -> {
            selectionChanged.accept(event.getStructuredSelection().getFirstElement());
        });
        treeViewer.getViewer().addDoubleClickListener(event -> {
            final Object element = ((IStructuredSelection) event.getSelection()).getFirstElement();
            if (element instanceof RuleGroupMetadata) {
                treeViewer.getViewer().setExpandedState(element,
                    !treeViewer.getViewer().getExpandedState(element));
            }
            else if (configurable) {
                newModule((IStructuredSelection) event.getSelection());
            }
        });

        // filter hidden elements
        treeViewer.getViewer().addFilter(AvailableModulesViewerFilter.INSTANCE);

        this.addButton = new Button(knownModules, SWT.PUSH);
        addButton.setText(Messages.CheckConfigurationConfigureDialog_btnAdd);
        GridDataFactory.swtDefaults().align(SWT.END, SWT.CENTER).applyTo(addButton);
        if (configurable) {
            treeViewer.addKeyListener(KeyListener.keyReleasedAdapter(event -> {
                if (event.keyCode == SWT.ARROW_RIGHT || event.character == ' ') {
                    if (treeViewer.getViewer().getStructuredSelection()
                        .getFirstElement() instanceof RuleMetadata) {
                        newModule(treeViewer.getViewer().getStructuredSelection());
                    }
                }
            }));
            addButton.addSelectionListener(SelectionListener.widgetSelectedAdapter(
                event -> newModule(treeViewer.getViewer().getStructuredSelection())));
        }
        else {
            addButton.setEnabled(false);
        }

        treeViewer.getViewer().setInput(MetadataFactory.getRuleGroupMetadata());
    }

    /**
     * Adds all selected modules to the new module callback.
     *
     * @param selection
     *            the structured selection of rule groups or rules
     */
    private void newModule(IStructuredSelection selection) {
        final List<RuleMetadata> rules = new ArrayList<>();
        for (Object element : selection) {
            if (element instanceof final RuleGroupMetadata group) {
                // if group is selected add all modules from this group
                rules.addAll(group.getRuleMetadata());

            }
            else if (element instanceof final RuleMetadata rule) {
                rules.add(rule);
            }
        }
        newModule.accept(rules);
    }

    /**
     * Refreshes the tree viewer.
     */
    public void refresh() {
        treeViewer.getViewer().refresh();
    }

    /**
     * Forces the focus to the tree viewer.
     */
    public void focus() {
        treeViewer.getViewer().getTree().forceFocus();
    }

    /**
     * Sets the selection of the tree viewer.
     *
     * @param selection
     *            the selection to set
     */
    public void setSelection(ISelection selection) {
        treeViewer.getViewer().setSelection(selection);
    }

    /**
     * Selects the first rule group if any groups exist.
     */
    public void selectFirstGroup() {
        final List<RuleGroupMetadata> groups = MetadataFactory.getRuleGroupMetadata();
        if (!groups.isEmpty()) {
            treeViewer.getViewer().setSelection(new StructuredSelection(groups.get(0)), true);
        }
    }

    /**
     * Filter implementation that filters the module tree with respect of a filter text field to
     * input a search word.
     *
     */
    private static final class ModulePatternFilter extends PatternFilter {

        /**
         * Creates the module pattern filter.
         */
        private ModulePatternFilter() {
            setIncludeLeadingWildcard(true);
        }

        @Override
        protected boolean isLeafMatch(Viewer viewer, Object element) {
            return element instanceof final RuleMetadata rule
                && (wordMatches(rule.identity().ruleName())
                    || wordMatches(rule.identity().internalName())
                    || wordMatches(rule.identity().description()));
        }

    }

    /**
     * TreeContentProvider that provides the structure of the rule metadata.
     *
     */
    private static final class MetaDataContentProvider implements ITreeContentProvider {

        /** Singleton instance. */
        private static final MetaDataContentProvider INSTANCE = new MetaDataContentProvider();

        /**
         * Creates the metadata content provider.
         */
        private MetaDataContentProvider() {

        }

        @Override
        public Object[] getElements(Object inputElement) {
            Object[] ruleGroups = null;
            if (inputElement instanceof List) {
                ruleGroups = ((List<?>) inputElement).toArray();
            }
            return ruleGroups;
        }

        @Override
        public Object[] getChildren(Object parentElement) {
            Object[] children = null;
            if (parentElement instanceof List) {
                children = getElements(parentElement);
            }
            else if (parentElement instanceof RuleGroupMetadata) {
                children = ((RuleGroupMetadata) parentElement).getRuleMetadata().toArray();
            }

            return children;
        }

        @Override
        public Object getParent(Object element) {
            Object parent = null;
            if (element instanceof RuleMetadata) {
                parent = ((RuleMetadata) element).identity().group();
            }
            return parent;
        }

        @Override
        public boolean hasChildren(Object element) {
            boolean hasChildren = false;

            if (element instanceof RuleGroupMetadata) {
                hasChildren = ((RuleGroupMetadata) element).getRuleMetadata().size() > 0;
            }
            else if (element instanceof RuleMetadata) {
                hasChildren = false;
            }
            return hasChildren;
        }

        @Override
        public void dispose() {
            // NOOP
        }

        @Override
        public void inputChanged(Viewer viewer, Object oldInput, Object newInput) {
            // NOOP
        }

    }

    /**
     * Label-provider for meta data information.
     *
     */
    public static class AvailableModulesViewerLabelProvider extends LabelProvider {

        /** The list of configured modules. */
        private final List<Module> modules;

        /**
         * Creates the label provider for the available modules.
         *
         * @param modules
         *            the list of configured modules
         */
        public AvailableModulesViewerLabelProvider(List<Module> modules) {
            this.modules = modules;
        }

        @Override
        public String getText(Object element) {
            String text = null;
            if (element instanceof RuleGroupMetadata) {
                text = ((RuleGroupMetadata) element).getGroupName();
            }
            else if (element instanceof RuleMetadata) {
                text = ((RuleMetadata) element).identity().ruleName();
            }
            return text;
        }

        @Override
        public Image getImage(Object element) {
            Image image = null;

            if (element instanceof RuleGroupMetadata) {
                if (isGroupUsed((RuleGroupMetadata) element)) {
                    image = CheckstyleUiPluginImages.MODULEGROUP_TICKED_ICON.getImage();
                }
                else {
                    image = CheckstyleUiPluginImages.MODULEGROUP_ICON.getImage();
                }
            }
            else if (element instanceof RuleMetadata) {

                if (isMetadataUsed((RuleMetadata) element)) {
                    image = CheckstyleUiPluginImages.MODULE_TICKED_ICON.getImage();
                }
                else {
                    image = CheckstyleUiPluginImages.MODULE_ICON.getImage();
                }
            }
            return image;
        }

        /**
         * Determines whether all modules of the group are in use.
         *
         * @param group
         *            the rule group metadata
         * @return {@code true} if all modules of the group are used
         */
        private boolean isGroupUsed(RuleGroupMetadata group) {
            boolean used = true;

            for (RuleMetadata metadata : group.getRuleMetadata()) {

                if (!isMetadataUsed(metadata)) {
                    used = false;
                    break;
                }
            }
            return used;
        }

        /**
         * Determines whether the given rule metadata is used by a configured module.
         *
         * @param metadata
         *            the rule metadata
         * @return {@code true} if a configured module matches the metadata
         */
        private boolean isMetadataUsed(RuleMetadata metadata) {
            boolean used = false;
            if (modules != null) {
                for (Module module : modules) {

                    if (metadata.equals(module.getMetaData())) {
                        used = true;
                        break;
                    }
                }
            }

            return used;
        }

    }

    /**
     * Viewer filter that hides all hidden rule groups and hidden rules from the available modules
     * tree.
     *
     */
    private static final class AvailableModulesViewerFilter extends ViewerFilter {

        /** Singleton instance. */
        private static final AvailableModulesViewerFilter INSTANCE =
            new AvailableModulesViewerFilter();

        /**
         * Creates the available modules viewer filter.
         */
        private AvailableModulesViewerFilter() {

        }

        @Override
        public boolean select(Viewer viewer, Object parentElement, Object element) {
            boolean passes = true;
            if (element instanceof RuleGroupMetadata) {
                passes = !((RuleGroupMetadata) element).isHidden();
            }
            else if (element instanceof RuleMetadata) {
                passes = !((RuleMetadata) element).hidden();
            }
            return passes;
        }

    }

}
