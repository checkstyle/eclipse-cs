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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.AnnotationTypeMemberDeclaration;
import org.eclipse.jdt.core.dom.BodyDeclaration;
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
 * Quickfix implementation that orders modifiers into the suggested order by the JLS.
 *
 */
public class ModifierOrderQuickfix extends AbstractASTResolution {

    /**
     * List containing modifier keywords in the order proposed by Java Language specification,
     * sections 8.1.1, 8.3.1 and 8.4.3.
     */
    private static final List<Object> MODIFIER_ORDER =
        List.of(ModifierKeyword.PUBLIC_KEYWORD, ModifierKeyword.PROTECTED_KEYWORD,
            ModifierKeyword.PRIVATE_KEYWORD, ModifierKeyword.ABSTRACT_KEYWORD,
            ModifierKeyword.STATIC_KEYWORD, ModifierKeyword.FINAL_KEYWORD,
            ModifierKeyword.TRANSIENT_KEYWORD, ModifierKeyword.VOLATILE_KEYWORD,
            ModifierKeyword.SYNCHRONIZED_KEYWORD, ModifierKeyword.NATIVE_KEYWORD,
            ModifierKeyword.STRICTFP_KEYWORD, ModifierKeyword.DEFAULT_KEYWORD);

    /**
     * Creates a new instance.
     */
    public ModifierOrderQuickfix() {
    }

    /**
     * Reorders the given list of {@code Modifier} nodes into their suggested order by the JLS.
     *
     * @param modifiers
     *            the list of modifiers to reorder
     * @return the reordered list of modifiers
     */
    public static List<ASTNode> reOrderModifiers(List<ASTNode> modifiers) {

        final List<ASTNode> copies = new ArrayList<>();
        final Iterator<ASTNode> iter = modifiers.iterator();
        while (iter.hasNext()) {
            final ASTNode mod = iter.next();
            copies.add(ASTNode.copySubtree(mod.getAST(), mod));
        }

        // oder modifiers to correct order
        Collections.sort(copies, new Comparator<ASTNode>() {
            @Override
            public int compare(ASTNode arg0, ASTNode arg1) {
                int comp = 0;
                if (arg0 instanceof final Modifier modifier1
                    && arg1 instanceof final Modifier modifier2) {
                    final int modifierIndex1 = MODIFIER_ORDER.indexOf(modifier1.getKeyword());
                    final int modifierIndex2 = MODIFIER_ORDER.indexOf(modifier2.getKeyword());
                    comp =
                        Integer.valueOf(modifierIndex1).compareTo(Integer.valueOf(modifierIndex2));
                }
                return comp;
            }
        });

        return copies;
    }

    @Override
    protected ASTVisitor handleGetCorrectingASTVisitor(final IRegion lineInfo,
        final int markerStartOffset) {
        return new ModifierOrderQuickfixAstVisitor(markerStartOffset);
    }

    @Override
    public String getDescription() {
        return Messages.ModifierOrderQuickfix_description;
    }

    @Override
    public String getLabel() {
        return Messages.ModifierOrderQuickfix_label;
    }

    @Override
    public Image getImage() {
        return CheckstyleUiPluginImages.CORRECTION_CHANGE.getImage();
    }

    /**
     * AST visitor that reorders the modifiers of the flagged type or method declaration
     * into the suggested order by the JLS.
     *
     */
    private static final class ModifierOrderQuickfixAstVisitor extends ASTVisitor {

        /** The marker start offset. */
        private final int markerStartOffset;

        /**
         * Creates the modifier order quickfix AST visitor.
         *
         * @param markerStartOffset
         *            the start offset of the problem marker
         */
        private ModifierOrderQuickfixAstVisitor(int markerStartOffset) {
            this.markerStartOffset = markerStartOffset;
        }

        @Override
        public boolean visit(TypeDeclaration node) {
            return visitBodyDecl(node);
        }

        @Override
        public boolean visit(MethodDeclaration node) {
            return visitBodyDecl(node);
        }

        @Override
        public boolean visit(FieldDeclaration node) {
            return visitBodyDecl(node);
        }

        @Override
        public boolean visit(AnnotationTypeMemberDeclaration node) {
            return visitBodyDecl(node);
        }

        /**
         * Reorders the modifiers of the given body declaration if the marker lies within them.
         *
         * @param node
         *            the body declaration to process
         * @return whether the visitor should continue visiting child nodes
         */
        @SuppressWarnings("unchecked")
        private boolean visitBodyDecl(BodyDeclaration node) {
            final List<Modifier> modifiers =
                (List<Modifier>) node.modifiers().stream().filter(Modifier.class::isInstance)
                    .map(Modifier.class::cast).collect(Collectors.toList());
            if (modifiers != null && !modifiers.isEmpty()) {
                // find the range from first to last modifier. marker must be in between
                final int minPos =
                    modifiers.stream().mapToInt(Modifier::getStartPosition).min().getAsInt();
                final int maxPos =
                    modifiers.stream().mapToInt(Modifier::getStartPosition).max().getAsInt();

                if (minPos <= markerStartOffset && markerStartOffset <= maxPos) {
                    final List<?> reorderedModifiers = reOrderModifiers(node.modifiers());
                    node.modifiers().clear();
                    node.modifiers().addAll(reorderedModifiers);
                }
            }
            return true;
        }

    }

}
