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

package net.sf.eclipsecs.ui.quickfixes.misc;

import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.Region;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import net.sf.eclipsecs.ui.quickfixes.AbstractQuickfixTestCase;

class ArrayTypeStyleTest extends AbstractQuickfixTestCase {

    /**
     * Creates a new instance.
     */
    ArrayTypeStyleTest() {
    }

    @Test
    void arrayTypeStyleField() throws Exception {
        testQuickfix("ArrayTypeStyleInputField.xml", new ArrayTypeStyleQuickfix());
    }

    @Test
    void arrayTypeStyleMethodParam() throws Exception {
        testQuickfix("ArrayTypeStyleInputMethodParam.xml", new ArrayTypeStyleQuickfix());
    }

    @Test
    void arrayTypeStyleVariable() throws Exception {
        testQuickfix("ArrayTypeStyleInputVariable.xml", new ArrayTypeStyleQuickfix());
    }

    @Test
    void arrayTypeStyleLegacyJls4() throws Exception {
        final String cStyleInput = "public class A {\n    private int i[] = new int[1];\n}\n";
        final String javaStyleResult = "public class A {\n    private int[] i = new int[1];\n}\n";
        Assertions.assertEquals(javaStyleResult,
            applyJls4Quickfix(cStyleInput, cStyleInput.indexOf("i[]")));

        final String javaStyleInput = "public class A {\n    private int[] i = new int[1];\n}\n";
        final String cStyleResult = "public class A {\n    private int i [] = new int[1];\n}\n";
        Assertions.assertEquals(cStyleResult,
            applyJls4Quickfix(javaStyleInput, javaStyleInput.indexOf("[]")));
    }

    /**
     * Executes {@link ArrayTypeStyleQuickfix} against a JLS4 AST to verify legacy API fallback.
     *
     * @param source
     *            Java source snippet
     * @param offset
     *            marker offset inside the declaration
     * @return rewritten Java source
     * @throws Exception
     *             if applying text edits fails
     */
    @SuppressWarnings("deprecation")
    private static String applyJls4Quickfix(String source, int offset) throws Exception {
        final ASTParser parser = ASTParser.newParser(AST.JLS4);
        parser.setSource(source.toCharArray());
        final CompilationUnit unit = (CompilationUnit) parser.createAST(null);
        unit.recordModifications();
        final Jls4ArrayTypeStyleQuickfix quickfix = new Jls4ArrayTypeStyleQuickfix();
        final ASTVisitor visitor = quickfix.createVisitor(new Region(offset, 0), offset);
        unit.accept(visitor);
        final Document document = new Document(source);
        unit.rewrite(document, null).apply(document);
        return document.get();
    }

    /**
     * Subclass exposing {@link ArrayTypeStyleQuickfix#handleGetCorrectingASTVisitor} for testing.
     */
    private static final class Jls4ArrayTypeStyleQuickfix extends ArrayTypeStyleQuickfix {

        /**
         * Creates a new instance.
         */
        private Jls4ArrayTypeStyleQuickfix() {
        }

        /**
         * Creates a quickfix visitor for the supplied offset.
         *
         * @param lineInfo
         *            affected line region
         * @param markerStartOffset
         *            marker start offset
         * @return AST visitor performing the quickfix
         */
        public ASTVisitor createVisitor(IRegion lineInfo, int markerStartOffset) {
            return handleGetCorrectingASTVisitor(lineInfo, markerStartOffset);
        }
    }

}
