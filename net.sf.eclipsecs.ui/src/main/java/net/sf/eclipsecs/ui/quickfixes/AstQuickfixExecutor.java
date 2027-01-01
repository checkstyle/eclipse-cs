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

import java.util.Iterator;
import java.util.Optional;
import java.util.function.BiFunction;

import org.eclipse.core.filebuffers.FileBuffers;
import org.eclipse.core.filebuffers.ITextFileBuffer;
import org.eclipse.core.filebuffers.ITextFileBufferManager;
import org.eclipse.core.filebuffers.LocationKind;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.jdt.core.ICompilationUnit;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.ASTVisitor;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.ui.JavaUI;
import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.Position;
import org.eclipse.jface.text.source.Annotation;
import org.eclipse.jface.text.source.IAnnotationModel;
import org.eclipse.text.edits.MalformedTreeException;
import org.eclipse.ui.texteditor.MarkerAnnotation;

import net.sf.eclipsecs.core.util.CheckstyleLog;
import net.sf.eclipsecs.ui.Messages;

/**
 * Executor that applies the correcting AST visitor of a quickfix to the compilation unit
 * of a problem marker and writes the resulting changes back to the document.
 *
 */
public final class AstQuickfixExecutor {

    /**
     * Hidden constructor of the utility class.
     */
    private AstQuickfixExecutor() {

    }

    /**
     * Applies the correcting AST visitor of the quickfix to the compilation unit of the given
     * problem marker and writes the changes back to the document.
     *
     * @param marker
     *            the problem marker to handle
     * @param handleGetCorrectingASTVisitor
     *            function creating the correcting AST visitor for a line and offset
     */
    public static void run(IMarker marker,
        BiFunction<IRegion, Integer, ASTVisitor> handleGetCorrectingASTVisitor) {
        if (marker.getResource() instanceof IFile) {
            final ICompilationUnit compilationUnit = getCompilationUnit(marker);
            if (compilationUnit != null) {
                final ITextFileBufferManager bufferManager = FileBuffers.getTextFileBufferManager();
                final IPath path = compilationUnit.getPath();
                try {
                    JavaUI.openInEditor(compilationUnit);
                    bufferManager.connect(path, LocationKind.IFILE, null);
                    final ITextFileBuffer textFileBuffer =
                        bufferManager.getTextFileBuffer(path, LocationKind.IFILE);
                    final IDocument document = textFileBuffer.getDocument();

                    final Optional<Integer> markerStart = getOffset(textFileBuffer, marker);
                    if (!markerStart.isEmpty()) {
                        final IRegion lineInfo =
                            document.getLineInformationOfOffset(markerStart.get());

                        final ASTParser astParser = ASTParser.newParser(AST.getJLSLatest());
                        astParser.setKind(ASTParser.K_COMPILATION_UNIT);
                        astParser.setSource(compilationUnit);

                        final IProgressMonitor monitor = new NullProgressMonitor();
                        final CompilationUnit ast = (CompilationUnit) astParser.createAST(monitor);
                        ast.recordModifications();
                        ast.accept(
                            handleGetCorrectingASTVisitor.apply(lineInfo, markerStart.get()));
                        // rewrite all recorded changes to the document
                        final var wasDirtyBefore = textFileBuffer.isDirty();
                        ast.rewrite(document, compilationUnit.getJavaProject().getOptions(true))
                            .apply(document);
                        // commit changes to underlying file
                        if (!wasDirtyBefore) {
                            textFileBuffer.commit(monitor, false);
                        }
                    }
                }
                catch (CoreException | MalformedTreeException | BadLocationException exception) {
                    CheckstyleLog.log(exception, Messages.AbstractASTResolution_msgErrorQuickfix);
                }
                finally {
                    if (bufferManager != null) {
                        try {
                            bufferManager.disconnect(path, LocationKind.IFILE, null);
                        }
                        catch (CoreException exception) {
                            CheckstyleLog.log(exception, "Error processing quickfix");
                        }
                    }
                }
            }
        }
    }

    /**
     * Returns the compilation unit that owns the resource of the given marker.
     *
     * @param marker
     *            the problem marker
     * @return the compilation unit or {@code null} if not resolvable
     */
    private static ICompilationUnit getCompilationUnit(IMarker marker) {
        ICompilationUnit compilationUnit = null;
        if (marker.getResource() instanceof final IFile file && file.isAccessible()
            && JavaCore.create(file) instanceof final ICompilationUnit element) {
            compilationUnit = element;
        }
        return compilationUnit;
    }

    /**
     * Returns the character offset of the given marker within the text file buffer.
     *
     * @param textFileBuffer
     *            the text file buffer of the edited file
     * @param marker
     *            the problem marker
     * @return the offset of the marker or an empty optional if not found
     */
    private static Optional<Integer> getOffset(ITextFileBuffer textFileBuffer, IMarker marker) {
        final IAnnotationModel annotationModel = textFileBuffer.getAnnotationModel();
        return getMarkerAnnotation(annotationModel, marker).map(annotationModel::getPosition)
            .map(Position::getOffset);
    }

    /**
     * Finds the marker annotation corresponding to the given problem marker in the annotation
     * model.
     *
     * @param annotationModel
     *            the annotation model to search
     * @param marker
     *            the problem marker
     * @return the marker annotation or an empty optional if not found
     */
    private static Optional<MarkerAnnotation> getMarkerAnnotation(IAnnotationModel annotationModel,
        IMarker marker) {
        Optional<MarkerAnnotation> result = Optional.empty();
        final Iterator<Annotation> iter = annotationModel.getAnnotationIterator();
        while (iter.hasNext()) {
            if (iter.next() instanceof final MarkerAnnotation markerAnnotation) {
                if (markerAnnotation.getMarker().equals(marker)) {
                    result = Optional.of(markerAnnotation);
                    break;
                }
            }
        }
        return result;
    }

}
