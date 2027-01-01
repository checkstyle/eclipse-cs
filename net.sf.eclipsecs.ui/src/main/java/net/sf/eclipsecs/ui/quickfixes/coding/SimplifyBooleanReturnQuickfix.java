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

package net.sf.eclipsecs.ui.quickfixes.coding;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.Block;
import org.eclipse.jdt.core.dom.BooleanLiteral;
import org.eclipse.jdt.core.dom.Expression;
import org.eclipse.jdt.core.dom.FieldAccess;
import org.eclipse.jdt.core.dom.IfStatement;
import org.eclipse.jdt.core.dom.MethodInvocation;
import org.eclipse.jdt.core.dom.ParenthesizedExpression;
import org.eclipse.jdt.core.dom.PrefixExpression;
import org.eclipse.jdt.core.dom.PrefixExpression.Operator;
import org.eclipse.jdt.core.dom.QualifiedName;
import org.eclipse.jdt.core.dom.ReturnStatement;
import org.eclipse.jdt.core.dom.SimpleName;
import org.eclipse.jdt.core.dom.Statement;
import org.eclipse.jdt.core.dom.SuperFieldAccess;
import org.eclipse.jdt.core.dom.SuperMethodInvocation;
import org.eclipse.jdt.core.dom.ThisExpression;
import org.eclipse.jface.text.IRegion;
import org.eclipse.swt.graphics.Image;

import net.sf.eclipsecs.ui.CheckstyleUiPluginImages;
import net.sf.eclipsecs.ui.quickfixes.AbstractASTResolution;
import net.sf.eclipsecs.ui.quickfixes.Messages;

/**
 * Quickfix implementation which simplifies a boolean if/return statement. It transforms an if
 * statement like
 *
 * {@snippet :
 * if (condition) {
 *     return true;
 * }
 * else {
 *     return false;
 * }
 * }
 * into a return statement like
 * {@snippet :
 * return condition;
 * }
 *
 */
public class SimplifyBooleanReturnQuickfix extends AbstractASTResolution {

    /**
     * If the condition is of one of these expression types, the parentheses are not necessary when
     * negated. I.e the replacement can be written as {@code !condition} instead of
     * {@code !(condition)}.
     */
    private static final Collection<Class<? extends Expression>> OMIT_PARANETHESES_CLASSES =
        Arrays.asList(BooleanLiteral.class, FieldAccess.class, MethodInvocation.class,
            QualifiedName.class, SimpleName.class, ParenthesizedExpression.class,
            SuperFieldAccess.class, SuperMethodInvocation.class, ThisExpression.class);

    /**
     * Creates a new instance.
     */
    public SimplifyBooleanReturnQuickfix() {
    }

    @Override
    protected ASTVisitor handleGetCorrectingASTVisitor(final IRegion lineInfo,
        final int markerStartOffset) {
        return new ASTVisitor() {
            @Override
            public boolean visit(final IfStatement node) {
                if (containsPosition(node, markerStartOffset)) {
                    computeReplacement(node).ifPresent(replacement -> replace(node, replacement));
                }
                return true;
            }
        };
    }

    /**
     * Computes the replacement return statement for the given if statement.
     *
     * @param node
     *            the if statement to simplify
     * @return the replacement statement or an empty optional if the structure is not as expected
     */
    private Optional<ReturnStatement> computeReplacement(final IfStatement node) {
        final Optional<Boolean> isThenStatementTrue =
            isReturnStatementTrue(node.getThenStatement());
        final Optional<ReturnStatement> optionalReplacement;
        if (isThenStatementTrue.isEmpty()) {
            // the AST structure of the if statement is not as expected
            optionalReplacement = Optional.empty();
        }
        else {
            final Expression condition = removeNotFromCondition(node.getExpression());
            final boolean isNotCondition = condition != node.getExpression();

            final ReturnStatement replacement;
            if (isThenStatementTrue.get() ^ isNotCondition) {
                // create replacement: return condition;
                replacement = node.getAST().newReturnStatement();
                replacement.setExpression(copy(condition));

            }
            else {
                // create replacement: return !(condition);
                final AST ast = node.getAST();
                replacement = ast.newReturnStatement();
                final PrefixExpression not = ast.newPrefixExpression();
                not.setOperator(Operator.NOT);
                if (omitParantheses(condition)) {
                    not.setOperand(copy(condition));
                }
                else {
                    final ParenthesizedExpression parentheses = ast.newParenthesizedExpression();
                    parentheses.setExpression(copy(condition));
                    not.setOperand(parentheses);
                }
                replacement.setExpression(not);
            }
            optionalReplacement = Optional.of(replacement);
        }
        return optionalReplacement;
    }

    /**
     * Determines whether the given statement is a return of the boolean literal {@code true}.
     *
     * @param node
     *            the statement to inspect
     * @return whether the statement returns {@code true}, or an empty optional if it does not
     */
    private static Optional<Boolean> isReturnStatementTrue(final Statement node) {
        Optional<Boolean> isReturnStatementTrue = Optional.empty();
        if (node instanceof final ReturnStatement returnStatement) {
            final Expression expression = returnStatement.getExpression();
            if (expression instanceof final BooleanLiteral booleanLiteral) {
                isReturnStatementTrue = Optional.of(booleanLiteral.booleanValue());
            }
        }
        else if (node instanceof final Block block) {
            // the return statement might be wrapped in a block statement
            @SuppressWarnings("unchecked")
            final List<Statement> statements = block.statements();
            if (!statements.isEmpty()) {
                isReturnStatementTrue = isReturnStatementTrue(statements.get(0));
            }
        }
        return isReturnStatementTrue;
    }

    /**
     * Removes a leading 'not' operator from the given condition if present.
     *
     * @param condition
     *            the condition expression
     * @return the condition without a leading 'not', or the same expression otherwise
     */
    private static Expression removeNotFromCondition(final Expression condition) {
        Expression fixedCondition = condition;
        if (condition instanceof final PrefixExpression prefix
            && PrefixExpression.Operator.NOT.equals(prefix.getOperator())) {
            fixedCondition = prefix.getOperand();
        }
        return fixedCondition;
    }

    /**
     * Determines whether parentheses can be omitted when negating the given condition.
     *
     * @param condition
     *            the condition expression
     * @return whether the parentheses are not required for this expression type
     */
    private static boolean omitParantheses(final Expression condition) {
        return OMIT_PARANETHESES_CLASSES.contains(condition.getClass());
    }

    @Override
    public String getDescription() {
        return Messages.SimplifyBooleanReturnQuickfix_description;
    }

    @Override
    public String getLabel() {
        return Messages.SimplifyBooleanReturnQuickfix_label;
    }

    @Override
    public Image getImage() {
        return CheckstyleUiPluginImages.CORRECTION_CHANGE.getImage();
    }

}
