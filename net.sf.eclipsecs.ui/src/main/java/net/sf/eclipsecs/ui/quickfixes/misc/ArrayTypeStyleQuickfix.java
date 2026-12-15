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

package net.sf.eclipsecs.ui.quickfixes.misc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.ArrayType;
import org.eclipse.jdt.core.dom.Dimension;
import org.eclipse.jdt.core.dom.FieldDeclaration;
import org.eclipse.jdt.core.dom.SingleVariableDeclaration;
import org.eclipse.jdt.core.dom.Type;
import org.eclipse.jdt.core.dom.VariableDeclaration;
import org.eclipse.jdt.core.dom.VariableDeclarationStatement;
import org.eclipse.jface.text.IRegion;
import org.eclipse.swt.graphics.Image;

import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.quickfixes.AbstractASTResolution;
import net.sf.eclipsecs.ui.quickfixes.Messages;

/**
 * Quickfix implementation which moves the array declaration (C-style to Java-style and reverse).
 *
 */
public class ArrayTypeStyleQuickfix extends AbstractASTResolution {

    /**
     * Creates a new instance.
     */
    public ArrayTypeStyleQuickfix() {
    }

    @Override
    protected ASTVisitor handleGetCorrectingASTVisitor(final IRegion lineInfo,
        final int markerStartOffset) {
        return new ArrayTypeStyleQuickfixAstVisitor(markerStartOffset);
    }

    @Override
    public String getDescription() {
        return Messages.ArrayTypeStyleQuickfix_description;
    }

    @Override
    public String getLabel() {
        return Messages.ArrayTypeStyleQuickfix_label;
    }

    @Override
    public Image getImage() {
        return CheckstyleUiPluginImages.CORRECTION_CHANGE.getImage();
    }

    /**
     * AST visitor that moves the array brackets of the flagged declaration to the
     * Java style.
     *
     */
    private final class ArrayTypeStyleQuickfixAstVisitor extends ASTVisitor {
        /** The marker start offset. */
        private final int markerStartOffset;

        /**
         * Creates the AST visitor.
         *
         * @param markerStartOffset
         *            the marker start offset
         */
        private ArrayTypeStyleQuickfixAstVisitor(int markerStartOffset) {
            this.markerStartOffset = markerStartOffset;
        }

        @Override
        public boolean visit(VariableDeclarationStatement node) {
            if (containsPosition(node, markerStartOffset)) {
                convertArrayDeclarations(node.getType(), node.fragments(), node::setType);
            }
            return true;
        }

        @Override
        public boolean visit(SingleVariableDeclaration node) {
            if (containsPosition(node, markerStartOffset)) {
                convertArrayDeclarations(
                    node.getType(), Collections.singletonList(node), node::setType);
            }
            return true;
        }

        @Override
        public boolean visit(FieldDeclaration node) {
            if (containsPosition(node, markerStartOffset)) {
                convertArrayDeclarations(node.getType(), node.fragments(), node::setType);
            }
            return true;
        }

        /**
         * Converts array declarations between C-style extra dimensions on declarators and
         * Java-style dimensions on the declaration type.
         *
         * @param currentType
         *            the current declaration type
         * @param fragments
         *            the variable declarations to update
         * @param typeSetter
         *            consumer updating the parent declaration type
         */
        private void convertArrayDeclarations(Type currentType, List<?> fragments,
            Consumer<Type> typeSetter) {
            if (isCstyle(fragments)) {
                final Type newType;
                if (currentType.getAST().apiLevel() >= AST.JLS8) {
                    newType = moveExtraDimensionsToType(currentType, fragments);
                }
                else {
                    newType = moveLegacyExtraDimensionsToType(currentType, fragments);
                }
                typeSetter.accept(newType);
            }
            else if (isJavaStyle(currentType)) {
                final ArrayType arrayType = (ArrayType) currentType;
                if (currentType.getAST().apiLevel() >= AST.JLS8) {
                    moveTypeDimensionsToFragments(arrayType, fragments);
                }
                else {
                    moveLegacyTypeDimensionsToFragments(arrayType, fragments);
                }
                final Type elementType =
                    (Type) ASTNode.copySubtree(currentType.getAST(), arrayType.getElementType());
                typeSetter.accept(elementType);
            }
        }

        /**
         * Moves JLS8+ extra {@link Dimension} nodes (including annotations) from declarator
         * fragments to the array type.
         *
         * @param currentType
         *            the current declaration type
         * @param fragments
         *            the declarator fragments
         * @return the resulting Java-style array type
         */
        @SuppressWarnings("unchecked")
        private ArrayType moveExtraDimensionsToType(Type currentType, List<?> fragments) {
            final AST ast = currentType.getAST();
            List<Dimension> extraDims = Collections.emptyList();
            for (Object fragment : fragments) {
                final VariableDeclaration decl = (VariableDeclaration) fragment;
                final List<Dimension> declDims = decl.extraDimensions();
                if (declDims.size() > extraDims.size()) {
                    extraDims = copyDimensions(ast, declDims);
                }
                declDims.clear();
            }

            final ArrayType arrayType;
            if (currentType instanceof ArrayType existingArray) {
                final Type elementType =
                    (Type) ASTNode.copySubtree(ast, existingArray.getElementType());
                arrayType = ast.newArrayType(elementType, 0);
                arrayType.dimensions().addAll(extraDims);
                arrayType.dimensions().addAll(
                    copyDimensions(ast, existingArray.dimensions()));
            }
            else {
                final Type elementType = (Type) ASTNode.copySubtree(ast, currentType);
                arrayType = ast.newArrayType(elementType, 0);
                arrayType.dimensions().addAll(extraDims);
            }
            return arrayType;
        }

        /**
         * Copies JLS8+ {@link Dimension} nodes into fresh AST nodes preserving annotations so
         * AST rewriting formats leading whitespace cleanly before dimension annotations.
         *
         * @param ast
         *            the target AST
         * @param dimensions
         *            the dimensions to copy
         * @return list of fresh copied dimension nodes
         */
        @SuppressWarnings("unchecked")
        private List<Dimension> copyDimensions(AST ast, List<Dimension> dimensions) {
            final List<Dimension> copies = new ArrayList<>(dimensions.size());
            for (Dimension dim : dimensions) {
                final Dimension copy = ast.newDimension();
                if (!dim.annotations().isEmpty()) {
                    copy.annotations().addAll(ASTNode.copySubtrees(ast, dim.annotations()));
                }
                copies.add(copy);
            }
            return copies;
        }

        /**
         * Moves JLS8+ array type {@link Dimension} nodes (including annotations) to each
         * declarator fragment.
         *
         * @param arrayType
         *            the Java-style array type
         * @param fragments
         *            the declarator fragments to receive extra dimensions
         */
        @SuppressWarnings("unchecked")
        private void moveTypeDimensionsToFragments(ArrayType arrayType, List<?> fragments) {
            final AST ast = arrayType.getAST();
            final List<Dimension> typeDims = arrayType.dimensions();
            for (Object fragment : fragments) {
                final VariableDeclaration decl = (VariableDeclaration) fragment;
                decl.extraDimensions().addAll(ASTNode.copySubtrees(ast, typeDims));
            }
        }

        /**
         * Moves legacy JLS2-JLS4 extra dimension counts from declarator fragments to a new
         * {@link ArrayType}.
         *
         * @param currentType
         *            the current declaration type
         * @param fragments
         *            the declarator fragments
         * @return the resulting array type
         */
        private ArrayType moveLegacyExtraDimensionsToType(Type currentType, List<?> fragments) {
            int dimensions = 0;
            for (Object fragment : fragments) {
                final VariableDeclaration decl = (VariableDeclaration) fragment;
                final int declDims = getLegacyExtraDimensions(decl);
                if (declDims > dimensions) {
                    dimensions = declDims;
                }
                setLegacyExtraDimensions(decl, 0);
            }
            final Type copiedType =
                (Type) ASTNode.copySubtree(currentType.getAST(), currentType);
            return currentType.getAST().newArrayType(copiedType, dimensions);
        }

        /**
         * Moves legacy JLS2-JLS4 dimension count from an {@link ArrayType} to each declarator
         * fragment.
         *
         * @param arrayType
         *            the Java-style array type
         * @param fragments
         *            the declarator fragments
         */
        private void moveLegacyTypeDimensionsToFragments(ArrayType arrayType, List<?> fragments) {
            final int dimensions = getLegacyArrayDimensions(arrayType);
            for (Object fragment : fragments) {
                final VariableDeclaration decl = (VariableDeclaration) fragment;
                setLegacyExtraDimensions(decl, dimensions);
            }
        }

        /**
         * Checks whether the given type is of Java array style.
         *
         * @param type
         *            the type to check
         * @return true if the type is an array type
         */
        private boolean isJavaStyle(Type type) {
            return type instanceof ArrayType;
        }

        /**
         * Checks whether the given variable declaration uses C-style array brackets.
         *
         * @param decl
         *            the variable declaration to check
         * @return true if the declaration uses C-style array brackets
         */
        private boolean isCstyle(VariableDeclaration decl) {
            final boolean result;
            if (decl.getAST().apiLevel() >= AST.JLS8) {
                result = !decl.extraDimensions().isEmpty();
            }
            else {
                result = getLegacyExtraDimensions(decl) > 0;
            }
            return result;
        }

        /**
         * Checks whether any of the given variable declarations uses C-style array
         * brackets.
         *
         * @param fragments
         *            the variable declarations to check
         * @return true if any declaration uses C-style array brackets
         */
        private boolean isCstyle(List<?> fragments) {
            boolean isCstyle = false;
            final Iterator<?> iter = fragments.iterator();
            while (iter.hasNext()) {
                final VariableDeclaration decl = (VariableDeclaration) iter.next();
                if (isCstyle(decl)) {
                    isCstyle = true;
                    break;
                }
            }
            return isCstyle;
        }

        /**
         * Reads the legacy JLS2-JLS4 extra dimension count of a declaration.
         *
         * @param decl
         *            the variable declaration
         * @return the extra dimension count
         */
        @SuppressWarnings("deprecation")
        private int getLegacyExtraDimensions(VariableDeclaration decl) {
            return decl.getExtraDimensions();
        }

        /**
         * Sets the legacy JLS2-JLS4 extra dimension count of a declaration.
         *
         * @param decl
         *            the variable declaration
         * @param dimensions
         *            the extra dimension count
         */
        @SuppressWarnings("deprecation")
        private void setLegacyExtraDimensions(VariableDeclaration decl, int dimensions) {
            decl.setExtraDimensions(dimensions);
        }

        /**
         * Reads the legacy JLS2-JLS4 dimension count of an array type.
         *
         * @param arrayType
         *            the array type
         * @return the array dimension count
         */
        @SuppressWarnings("deprecation")
        private int getLegacyArrayDimensions(ArrayType arrayType) {
            return arrayType.getDimensions();
        }
    }

}
