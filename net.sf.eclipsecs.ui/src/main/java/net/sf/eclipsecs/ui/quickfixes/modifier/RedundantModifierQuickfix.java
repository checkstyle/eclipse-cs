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

package net.sf.eclipsecs.ui.quickfixes.modifier;

import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.AnnotationTypeDeclaration;
import org.eclipse.jdt.core.dom.AnnotationTypeMemberDeclaration;
import org.eclipse.jdt.core.dom.FieldDeclaration;
import org.eclipse.jdt.core.dom.MethodDeclaration;
import org.eclipse.jdt.core.dom.Modifier;
import org.eclipse.jdt.core.dom.Modifier.ModifierKeyword;
import org.eclipse.jdt.core.dom.TypeDeclaration;
import org.eclipse.jface.text.IRegion;
import org.eclipse.swt.graphics.Image;

import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.quickfixes.AbstractASTResolution;
import net.sf.eclipsecs.ui.quickfixes.Messages;

/**
 * Quickfix implementation that removes redundant modifiers.
 *
 */
public class RedundantModifierQuickfix extends AbstractASTResolution {

    /** The length of the javadoc comment declaration. */
    private static final int JAVADOC_COMMENT_LENGTH = 6;

    /**
     * Creates a new instance.
     */
    public RedundantModifierQuickfix() {
    }

    @Override
    protected ASTVisitor handleGetCorrectingASTVisitor(final IRegion lineInfo,
        final int markerStartOffset) {
        return new RedundantModifierQuickfixAstVisitor(lineInfo, markerStartOffset);
    }

    @Override
    public String getDescription() {
        return Messages.RedundantModifierQuickfix_description;
    }

    @Override
    public String getLabel() {
        return Messages.RedundantModifierQuickfix_label;
    }

    @Override
    public Image getImage() {
        return CheckstyleUiPluginImages.CORRECTION_REMOVE.getImage();
    }

    /**
     * AST visitor that removes the redundant modifiers from the flagged declaration.
     *
     */
    private final class RedundantModifierQuickfixAstVisitor extends ASTVisitor {

        /** The line info region. */
        private final IRegion lineInfo;
        /** The marker start offset. */
        private final int markerStartOffset;

        /**
         * Creates the AST visitor.
         *
         * @param lineInfo
         *            the line info region
         * @param markerStartOffset
         *            the marker start offset
         */
        private RedundantModifierQuickfixAstVisitor(IRegion lineInfo, int markerStartOffset) {
            this.lineInfo = lineInfo;
            this.markerStartOffset = markerStartOffset;
        }

        @SuppressWarnings("unchecked")
        @Override
        public boolean visit(MethodDeclaration node) {

            if (containsPosition(node, markerStartOffset)) {
                List<ModifierKeyword> redundantKeyWords = Collections.emptyList();

                if (node.getParent() instanceof TypeDeclaration) {
                    final TypeDeclaration type = (TypeDeclaration) node.getParent();
                    if (type.isInterface()) {
                        redundantKeyWords = List.of(ModifierKeyword.PUBLIC_KEYWORD,
                            ModifierKeyword.ABSTRACT_KEYWORD, ModifierKeyword.FINAL_KEYWORD);
                    }
                    else if (Modifier.isFinal(type.getModifiers())) {
                        redundantKeyWords = List.of(ModifierKeyword.FINAL_KEYWORD);
                    }
                }

                deleteRedundantModifiers(node.modifiers(), redundantKeyWords);
            }
            return true;
        }

        @SuppressWarnings("unchecked")
        @Override
        public boolean visit(FieldDeclaration node) {
            // recalculate start position because optional javadoc is mixed
            // into the original start position
            int javadocLength = 0;
            if (node.getJavadoc() != null) {
                javadocLength = node.getJavadoc().getLength() + JAVADOC_COMMENT_LENGTH;
            }
            final int pos = node.getStartPosition() + javadocLength;
            if (containsPosition(lineInfo, pos)) {
                List<ModifierKeyword> redundantKeyWords = Collections.emptyList();

                if (node.getParent() instanceof TypeDeclaration) {
                    final TypeDeclaration type = (TypeDeclaration) node.getParent();
                    if (type.isInterface()) {
                        redundantKeyWords = Arrays.asList(new ModifierKeyword[] {
                            ModifierKeyword.PUBLIC_KEYWORD, ModifierKeyword.ABSTRACT_KEYWORD,
                            ModifierKeyword.FINAL_KEYWORD, ModifierKeyword.STATIC_KEYWORD,
                        });
                    }
                }
                else if (node.getParent() instanceof AnnotationTypeDeclaration) {

                    redundantKeyWords = Arrays.asList(new ModifierKeyword[] {
                        ModifierKeyword.PUBLIC_KEYWORD, ModifierKeyword.ABSTRACT_KEYWORD,
                        ModifierKeyword.FINAL_KEYWORD, ModifierKeyword.STATIC_KEYWORD,
                    });
                }

                deleteRedundantModifiers(node.modifiers(), redundantKeyWords);
            }
            return true;
        }

        @SuppressWarnings("unchecked")
        @Override
        public boolean visit(AnnotationTypeMemberDeclaration node) {

            // recalculate start position because optional javadoc is mixed
            // into the original start position
            int javadocLength = 0;
            if (node.getJavadoc() != null) {
                javadocLength = node.getJavadoc().getLength() + JAVADOC_COMMENT_LENGTH;
            }
            final int pos = node.getStartPosition() + javadocLength;
            if (containsPosition(lineInfo, pos)) {

                if (node.getParent() instanceof AnnotationTypeDeclaration) {

                    final List<ModifierKeyword> redundantKeyWords =
                        Arrays.asList(new ModifierKeyword[] {
                            ModifierKeyword.PUBLIC_KEYWORD, ModifierKeyword.ABSTRACT_KEYWORD,
                            ModifierKeyword.FINAL_KEYWORD, ModifierKeyword.STATIC_KEYWORD,
                        });

                    deleteRedundantModifiers(node.modifiers(), redundantKeyWords);
                }

            }
            return true;
        }

        /**
         * Removes the redundant modifiers from the given modifier list.
         *
         * @param modifiers
         *            the modifier nodes to process
         * @param redundantModifierKeywords
         *            the modifier keywords to remove
         */
        private void deleteRedundantModifiers(List<ASTNode> modifiers,
            List<ModifierKeyword> redundantModifierKeywords) {

            final Iterator<ASTNode> iter = modifiers.iterator();

            while (iter.hasNext()) {
                final ASTNode node = iter.next();

                if (node instanceof Modifier) {
                    final Modifier modifier = (Modifier) node;
                    if (redundantModifierKeywords.contains(modifier.getKeyword())) {
                        iter.remove();
                    }
                }
            }
        }

    }

}
