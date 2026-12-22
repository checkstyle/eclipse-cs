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

package net.sf.eclipsecs.ui.quickfixes;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.apache.commons.lang3.StringUtils;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.formatter.DefaultCodeFormatterConstants;
import org.eclipse.jface.text.IRegion;
import org.eclipse.text.edits.TextEdit;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public abstract class AbstractQuickfixTestCase {

    protected final void testQuickfix(final String testDataXml,
        final AbstractASTResolution quickfix)
            throws Exception {
        try (InputStream stream = getClass().getResourceAsStream(testDataXml)) {
            assertThat(stream).withFailMessage(() -> {
                return "Cannot find resource " + testDataXml
                    + " in package " + getClass().getPackage().getName();
            }).isNotNull();
            testQuickfix(stream, quickfix);
        }
    }

    private void testQuickfix(InputStream testdataStream, AbstractASTResolution quickfix)
            throws Exception {
        final QuickfixTestData[] testdata = getTestData(testdataStream);

        for (QuickfixTestData testDataItem : testdata) {

            final org.eclipse.jface.text.Document doc =
                new org.eclipse.jface.text.Document(testDataItem.input);
            final ASTParser parser = ASTParser.newParser(AST.getJLSLatest());
            parser.setSource(doc.get().toCharArray());
            final CompilationUnit compUnit =
                (CompilationUnit) parser.createAST(new NullProgressMonitor());
            compUnit.recordModifications();
            final IRegion region = doc.getLineInformation(testDataItem.line);

            final int markerStartOffset = region.getOffset() + testDataItem.position;

            compUnit.accept(quickfix.handleGetCorrectingASTVisitor(region, markerStartOffset));

            final Map<String, String> options = new HashMap<>();
            options.put(DefaultCodeFormatterConstants.FORMATTER_TAB_CHAR, JavaCore.SPACE);
            options.put(DefaultCodeFormatterConstants.FORMATTER_TAB_SIZE, "4");
            options.put(
                DefaultCodeFormatterConstants.FORMATTER_INDENT_SWITCHSTATEMENTS_COMPARE_TO_CASES,
                "true");
            options.put(
                DefaultCodeFormatterConstants.FORMATTER_INDENT_SWITCHSTATEMENTS_COMPARE_TO_SWITCH,
                "true");

            final TextEdit edit = compUnit.rewrite(doc, options);
            edit.apply(doc);

            final String trailingSpaceRemoved =
                doc.get().lines().map(String::stripTrailing).collect(Collectors.joining("\n"));
            assertThat(trailingSpaceRemoved).isEqualTo(testDataItem.result);
        }

    }

    private QuickfixTestData[] getTestData(InputStream testDataStream) throws Exception {

        final List<QuickfixTestData> testdata = new ArrayList<>();

        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();

        final DocumentBuilder docBuilder = factory.newDocumentBuilder();
        final Document doc = docBuilder.parse(testDataStream);

        final NodeList nl = doc.getElementsByTagName("testcase");
        for (int index = 0, size = nl.getLength(); index < size; index++) {
            final Element testCase = (Element) nl.item(index);
            final Element input = (Element) testCase.getElementsByTagName("input").item(0);

            final int position;
            if (StringUtils.isNotBlank(input.getAttribute("position"))) {
                position = Integer.parseInt(input.getAttribute("position"));
            }
            else {
                position = 0;
            }

            final Element result = (Element) testCase.getElementsByTagName("result").item(0);

            testdata.add(new QuickfixTestData(input.getFirstChild().getNodeValue().trim(),
                result.getFirstChild().getNodeValue().trim(),
                Integer.parseInt(input.getAttribute("fix-line")), position));
        }
        return testdata.toArray(new QuickfixTestData[testdata.size()]);
    }

    private record QuickfixTestData(String input, String result, int line, int position) {

    }

}
