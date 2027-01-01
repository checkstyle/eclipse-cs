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

package net.sf.eclipsecs.ui.util;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.DialogSettings;
import org.eclipse.jface.dialogs.IDialogSettings;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ControlEvent;
import org.eclipse.swt.events.ControlListener;
import org.eclipse.swt.events.DisposeEvent;
import org.eclipse.swt.events.DisposeListener;
import org.eclipse.swt.events.MouseAdapter;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.events.MouseTrackListener;
import org.eclipse.swt.events.ShellAdapter;
import org.eclipse.swt.events.ShellEvent;
import org.eclipse.swt.events.VerifyEvent;
import org.eclipse.swt.events.VerifyListener;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

/**
 * Some widely used helper funktionality regarding SWT shortcomings.
 *
 */
public final class SwtUtil {

    /**
     * Hidden default constructor.
     */
    private SwtUtil() {
    }

    /**
     * Adds support to a control which shows the tooltip of the control when the mouse button is
     * pressed on it.
     *
     * @param control
     *            the control
     */
    public static void addTooltipOnPressSupport(Control control) {
        control.addMouseListener(new TooltipOnPressListener());
    }

    /**
     * Adds a verifier to the given text control which allows only digits to be entered.
     *
     * @param text
     *            the text control
     */
    public static void addOnlyDigitInputSupport(Text text) {
        text.addVerifyListener(new OnlyDigitsVerifyListener());
    }

    /**
     * Adds support to resizable dialogs for (re)storing the dialog size.
     *
     * @param dialog
     *            the dialog to add support to
     * @param settings
     *            the dialog settings to store the size in
     * @param dialogKey
     *            the unique key for the dialog
     */
    public static void addResizeSupport(Dialog dialog, IDialogSettings settings, String dialogKey) {

        final Shell shell = dialog.getShell();
        final ShellResizeSupportListener shellSupport =
            new ShellResizeSupportListener(dialog, settings, dialogKey);

        shell.addControlListener(shellSupport);
        shell.addShellListener(shellSupport);
        shell.addDisposeListener(shellSupport);
    }

    /**
     * Listener that adds tooltip-on-press support.
     *
     */
    private static final class TooltipOnPressListener extends MouseAdapter
        implements MouseTrackListener {

        /**
         * Creates a new instance.
         */
        private TooltipOnPressListener() {
        }

        @Override
        public void mouseDown(MouseEvent e) {
            final Control theControl = (Control) e.widget;

            final Display display = theControl.getDisplay();
            final Shell tip = new Shell(theControl.getShell(), SWT.ON_TOP | SWT.TOOL);
            tip.setBackground(display.getSystemColor(SWT.COLOR_INFO_BACKGROUND));
            final FillLayout layout = new FillLayout();
            layout.marginHeight = 1;
            layout.marginWidth = 2;
            tip.setLayout(layout);
            final Label label = new Label(tip, SWT.NONE);
            label.setForeground(display.getSystemColor(SWT.COLOR_INFO_FOREGROUND));
            label.setBackground(display.getSystemColor(SWT.COLOR_INFO_BACKGROUND));

            label.setText(theControl.getToolTipText());
            label.addMouseTrackListener(this);
            final Point size = tip.computeSize(SWT.DEFAULT, SWT.DEFAULT);
            final Rectangle rect = theControl.getBounds();
            final Point point = theControl.getParent().toDisplay(rect.x, rect.y);
            tip.setBounds(point.x, point.y, size.x, size.y);
            tip.setVisible(true);
        }

        @Override
        public void mouseExit(MouseEvent e) {
            // dispose the tooltip shell
            final Label label = (Label) e.widget;
            final Shell shell = label.getShell();
            shell.dispose();
        }

        @Override
        public void mouseEnter(MouseEvent e) {
            // NOOP
        }

        @Override
        public void mouseHover(MouseEvent e) {
            // NOOP
        }

    }

    /**
     * Verifier that allows only digits to be input.
     *
     */
    private static final class OnlyDigitsVerifyListener implements VerifyListener {

        /**
         * Creates a new instance.
         */
        private OnlyDigitsVerifyListener() {
        }

        @Override
        public void verifyText(VerifyEvent e) {

            boolean doit = true;

            // only let digits pass (and del, backspace)
            if (e.character != SWT.DEL && e.character != SWT.BS
                && !Character.isDigit(e.character)) {
                doit = false;
            }

            // check if inserted text is an integer
            if (!doit) {
                try {
                    Integer.parseInt(e.text);
                    doit = true;
                }
                catch (NumberFormatException exception) {
                    doit = false;
                }
            }

            e.doit = doit;
            if (!e.doit) {
                Display.getCurrent().beep();
            }
        }

    }

    /**
     * Listener that adds resize support ((re)storing of size and location information).
     *
     */
    private static final class ShellResizeSupportListener extends ShellAdapter
        implements ControlListener, DisposeListener {

        //
        // constants
        //

        /** Constant for the x location key. */
        private static final String X = "x";

        /** Constant for the y location key. */
        private static final String Y = "y";

        /** Constant for the width key. */
        private static final String WIDTH = "width";

        /** Constant for the height key. */
        private static final String HEIGHT = "height";

        /** Constant for the maximized key. */
        private static final String MAXIMIZED = "maximized";

        /** Constant for the minimized key. */
        private static final String MINIMIZED = "minimized";

        //
        // attributes
        //

        /** The current bounds of the dialog shell. */
        private Rectangle newBounds;

        /** The maximized state of the shell. */
        private boolean maximized;

        /** The minmized state of the shell. */
        private boolean minimized;

        /** The dialog. */
        private Dialog dialog;

        /** The plugins dialog settings instance. */
        private IDialogSettings settings;

        /** The dialogs unique key. */
        private String dialogKey;

        /** Flag that indicates if the dialog was already initally activated. */
        private boolean initialyActivated;

        //
        // constructors
        //

        /**
         * Creates the resize support listener.
         *
         * @param dialog
         *            the dialog whose size and position to track
         * @param settings
         *            the dialog settings instance for the plugin
         * @param dialogKey
         *            the unique key of the dialog
         */
        ShellResizeSupportListener(Dialog dialog, IDialogSettings settings,
            String dialogKey) {
            this.dialog = dialog;
            this.settings = settings;
            this.dialogKey = dialogKey;
        }

        //
        // methods
        //

        @Override
        public void controlMoved(ControlEvent e) {
            controlResized(e);
        }

        @Override
        public void controlResized(ControlEvent e) {
            // update the internal bounds
            final Shell shell = (Shell) e.getSource();
            maximized = shell.getMaximized();
            minimized = shell.getMinimized();

            // only store new bounds if the shell is not minimized or maximized.
            // This way the original size (before minimizing/maximizing will be
            // remembered.
            if (!minimized && !maximized) {
                newBounds = shell.getBounds();
            }
        }

        @Override
        public void shellActivated(ShellEvent event) {
            // do only on initial activation (aka when the dialog is opened)
            if (!initialyActivated) {

                Point initialSize = null;

                // Hack to get the initial size computed for this dialog
                try {
                    final Method getInitialSizeMethod =
                        Window.class.getDeclaredMethod("getInitialSize", (Class<?>) null);
                    getInitialSizeMethod.setAccessible(true);
                    initialSize = (Point) getInitialSizeMethod.invoke(dialog, (Object) null);
                }
                catch (NoSuchMethodException | IllegalAccessException
                    | InvocationTargetException exception) {
                    initialSize = new Point(0, 0);
                }
                final Shell shell = (Shell) event.getSource();

                // this is only supported in Eclipse 3.1 and greater
                // shell.setMinimumSize(initialSize);

                final IDialogSettings bounds = settings.getSection(dialogKey);
                if (bounds != null) {

                    maximized = bounds.getBoolean(MAXIMIZED);
                    minimized = bounds.getBoolean(MINIMIZED);

                    // restore the size from the dialog settings
                    try {
                        newBounds = new Rectangle(bounds.getInt(X), bounds.getInt(Y),
                            bounds.getInt(WIDTH), bounds.getInt(HEIGHT));
                    }
                    catch (NumberFormatException exception) {
                        newBounds = shell.getBounds();
                    }

                    shell.removeControlListener(this);

                    if (newBounds.width < initialSize.x) {
                        newBounds.width = initialSize.x;
                    }
                    if (newBounds.height < initialSize.y) {
                        newBounds.height = initialSize.y;
                    }

                    shell.setBounds(newBounds);

                    if (maximized) {
                        shell.setMaximized(true);
                    }
                    else if (minimized) {
                        shell.setMinimized(true);
                    }
                    shell.addControlListener(this);

                }

                initialyActivated = true;
            }
        }

        @Override
        public void widgetDisposed(DisposeEvent e) {
            // store the dialog size and location to the settings
            IDialogSettings bounds = settings.getSection(dialogKey);
            if (bounds == null) {
                bounds = new DialogSettings(dialogKey);
                settings.addSection(bounds);
            }

            if (newBounds != null) {
                bounds.put(WIDTH, newBounds.width);
                bounds.put(HEIGHT, newBounds.height);
                bounds.put(X, newBounds.x);
                bounds.put(Y, newBounds.y);
            }

            bounds.put(MAXIMIZED, maximized);
            bounds.put(MINIMIZED, minimized);
        }

    }

}
