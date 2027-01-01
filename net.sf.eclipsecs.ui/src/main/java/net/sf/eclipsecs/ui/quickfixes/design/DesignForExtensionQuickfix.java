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

package net.sf.eclipsecs.ui.quickfixes.design;

import java.util.List;

import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.MethodDeclaration;
import org.eclipse.jdt.core.dom.Modifier;
import org.eclipse.jdt.core.dom.Modifier.ModifierKeyword;
import org.eclipse.jface.text.IRegion;
import org.eclipse.swt.graphics.Image;

import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.quickfixes.AbstractASTResolution;
import net.sf.eclipsecs.ui.quickfixes.Messages;
import net.sf.eclipsecs.ui.quickfixes.modifier.ModifierOrderQuickfix;

/**
 * Quickfix implementation which adds the final modifiers a method declaration.
 *
 */
public class DesignForExtensionQuickfix extends AbstractASTResolution {

    /** The length of the javadoc comment declaration. */
    private static final int JAVADOC_COMMENT_LENGTH = 6;

    /**
     * Creates a new instance.
     */
    public DesignForExtensionQuickfix() {
    }

    @Override
    protected ASTVisitor handleGetCorrectingASTVisitor(final IRegion lineInfo,
        final int markerStartOffset) {
        return new DesignForExtensionQuickfixAstVisitor(lineInfo);
    }

    @Override
    public String getDescription() {
        return Messages.DesignForExtensionQuickfix_description;
    }

    @Override
    public String getLabel() {
        return Messages.DesignForExtensionQuickfix_label;
    }

    @Override
    public Image getImage() {
        return CheckstyleUiPluginImages.CORRECTION_ADD.getImage();
    }

    /**
     * AST visitor that adds the final modifier to the flagged method declaration.
     *
     */
    private final class DesignForExtensionQuickfixAstVisitor extends ASTVisitor {

        /** The line info region. */
        private final IRegion lineInfo;

        /**
         * Creates the AST visitor for the given line info region.
         *
         * @param lineInfo
         *            the line info region of the correction
         */
        private DesignForExtensionQuickfixAstVisitor(IRegion lineInfo) {
            this.lineInfo = lineInfo;
        }

        @SuppressWarnings("unchecked")
        @Override
        public boolean visit(MethodDeclaration node) {
            // recalculate start position because optional javadoc is mixed
            // into the original start position
            int javadocLength = 0;
            if (node.getJavadoc() != null) {
                javadocLength = node.getJavadoc().getLength() + JAVADOC_COMMENT_LENGTH;
            }
            final int pos = node.getStartPosition() + javadocLength;
            if (containsPosition(lineInfo, pos) && !Modifier.isFinal(node.getModifiers())) {
                final Modifier finalModifier =
                    node.getAST().newModifier(ModifierKeyword.FINAL_KEYWORD);
                node.modifiers().add(finalModifier);
                // reorder modifiers into their correct order
                final List<ASTNode> reorderedModifiers =
                    ModifierOrderQuickfix.reOrderModifiers(node.modifiers());
                node.modifiers().clear();
                node.modifiers().addAll(reorderedModifiers);
            }
            return true;
        }

    }

}
