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

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.MissingResourceException;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;
import java.util.StringTokenizer;
import java.util.stream.Collectors;

import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.IEclipsePreferences.IPreferenceChangeListener;
import org.eclipse.core.runtime.preferences.IEclipsePreferences.PreferenceChangeEvent;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.CheckboxTableViewer;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.DisposeEvent;
import org.eclipse.swt.events.DisposeListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

import net.sf.eclipsecs.core.config.ConfigProperty;
import net.sf.eclipsecs.core.config.meta.ConfigPropertyMetadata;
import net.sf.eclipsecs.ui.CheckstyleUiPlugin;
import net.sf.eclipsecs.ui.CheckstyleUiPluginPrefs;

/**
 * Configuration widget for selecting multiple values with check boxes.
 */
public final class ConfigPropertyMultiCheckWidget extends AbstractConfigPropertyWidget
    implements IPreferenceChangeListener {

    /** Height of the widget's table in pixels. */
    private static final int WIDGET_HEIGHT = 150;

    /** Resource bundle containing the token translations. */
    private static final ResourceBundle TOKEN_BUNDLE =
        PropertyResourceBundle.getBundle("net.sf.eclipsecs.ui.config.token");

    /** The checkbox table viewer. */
    private CheckboxTableViewer table;

    /** Whether to translate tokens. */
    private boolean translateTokens;

    /** Whether to sort tokens. */
    private boolean sortTokens = true;

    /** The tokens list. */
    private List<String> tokens;

    /**
     * Creates the widget.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property
     */
    private ConfigPropertyMultiCheckWidget(Composite parent, ConfigProperty prop) {
        super(parent, prop);
        tokens = new ArrayList<>(prop.getMetaData().getPropertyEnumeration());
    }

    /**
     * Creates a multi check property widget.
     *
     * @param parent
     *            the parent composite
     * @param prop
     *            the property
     * @return the created widget
     */
    public static ConfigPropertyMultiCheckWidget create(Composite parent, ConfigProperty prop) {
        return new ConfigPropertyMultiCheckWidget(parent, prop);
    }

    @Override
    protected Control getValueWidget(Composite parent) {

        if (table == null) {

            translateTokens =
                CheckstyleUiPluginPrefs.getBoolean(CheckstyleUiPluginPrefs.PREF_TRANSLATE_TOKENS);
            sortTokens =
                CheckstyleUiPluginPrefs.getBoolean(CheckstyleUiPluginPrefs.PREF_SORT_TOKENS);

            final IEclipsePreferences instanceScope =
                InstanceScope.INSTANCE.getNode(CheckstyleUiPlugin.PLUGIN_ID);
            instanceScope.addPreferenceChangeListener(this);

            table = CheckboxTableViewer.newCheckList(parent, SWT.V_SCROLL | SWT.BORDER);
            table.setContentProvider(new ArrayContentProvider());
            table.setLabelProvider(new TokenLabelProvider());

            installSorter(sortTokens);

            table.setInput(tokens);
            table.setCheckedElements(tokenize(getInitValue()).toArray());

            final GridData gridData = new GridData(GridData.FILL_BOTH);
            gridData.heightHint = WIDGET_HEIGHT;
            table.getControl().setLayoutData(gridData);

            // deregister the listener on widget dipose
            table.getControl().addDisposeListener(new DisposeListener() {

                @Override
                public void widgetDisposed(DisposeEvent e) {
                    final IEclipsePreferences prefStore =
                        InstanceScope.INSTANCE.getNode(CheckstyleUiPlugin.PLUGIN_ID);
                    prefStore.removePreferenceChangeListener(ConfigPropertyMultiCheckWidget.this);
                }
            });
        }

        return table.getControl();
    }

    @Override
    public String getValue() {
        return Arrays.stream(table.getCheckedElements()).map(Object::toString)
            .collect(Collectors.joining(", "));
    }

    /**
     * Installs or removes the sorter of the token table.
     *
     * @param sort
     *            true to sort the tokens, false otherwise
     */
    private void installSorter(boolean sort) {
        if (sort) {
            final Collator collator = Collator.getInstance(CheckstyleUiPlugin.getPlatformLocale());
            table.setComparator(new ViewerComparator(collator));
        }
        else {
            table.setComparator(null);
        }
        table.refresh();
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
        final List<String> result = new LinkedList<>();

        if (defaultValue != null) {
            result.addAll(tokenize(defaultValue));
        }

        // clear current checked state
        table.setCheckedElements(new Object[0]);

        table.setCheckedElements(result.toArray());
    }

    /**
     * Splits the given value into comma separated tokens.
     *
     * @param value
     *            the value to tokenize
     * @return the list of tokens
     */
    private static List<String> tokenize(String value) {
        final List<String> result = new LinkedList<>();
        final StringTokenizer tokenizer = new StringTokenizer(value, ",");
        while (tokenizer.hasMoreTokens()) {
            result.add(tokenizer.nextToken().trim());
        }
        return result;
    }

    @Override
    public void preferenceChange(PreferenceChangeEvent event) {
        if (CheckstyleUiPluginPrefs.PREF_TRANSLATE_TOKENS.equals(event.getKey())) {
            translateTokens = Boolean.parseBoolean((String) event.getNewValue());
            table.refresh(true);
        }
        if (CheckstyleUiPluginPrefs.PREF_SORT_TOKENS.equals(event.getKey())) {
            sortTokens = Boolean.parseBoolean((String) event.getNewValue());
            installSorter(sortTokens);
        }
    }

    /**
     * Label provider to translate checkstyle tokens into readable form.
     *
     */
    private final class TokenLabelProvider extends LabelProvider {

        /**
         * Creates a new instance.
         */
        private TokenLabelProvider() {
        }

        @Override
        public String getText(Object element) {
            String translation = null;
            if (translateTokens) {
                try {
                    translation = TOKEN_BUNDLE.getString((String) element);
                }
                catch (MissingResourceException exception) {
                    translation = element.toString();
                }
            }
            else {
                translation = element.toString();
            }
            return translation;
        }

    }

}
