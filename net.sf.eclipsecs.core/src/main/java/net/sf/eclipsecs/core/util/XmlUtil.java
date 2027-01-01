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

package net.sf.eclipsecs.core.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import org.dom4j.Document;
import org.dom4j.io.OutputFormat;
import org.dom4j.io.XMLWriter;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Provides utility methods for XML manipulations.
 */
public final class XmlUtil {

    /**
     * Private constructor to prevent instances.
     */
    private XmlUtil() {
    }

    /**
     * Creates a pretty printed representation of the document as a byte array.
     *
     * @param document
     *            the document
     * @return the document as a byte array (UTF-8)
     * @throws IOException
     *             Exception while serializing the document
     */
    public static byte[] toByteArray(Document document) throws IOException {
        final ByteArrayOutputStream byteOut = new ByteArrayOutputStream();

        // Pretty print the document to System.out
        final OutputFormat format = OutputFormat.createPrettyPrint();
        final XMLWriter writer = new XMLWriter(byteOut, format);
        writer.write(document);

        return byteOut.toByteArray();
    }

    /**
     * Entity resolver which handles mapping public DTDs to internal DTD resource.
     *
     */
    public static class InternalDtdEntityResolver implements EntityResolver {

        /** The public-to-internal DTD mapping. */
        private final Map<String, String> public2InternalDtdMap;

        /**
         * Creates the entity resolver using a mapping of public DTD name to internal DTD resource.
         *
         * @param public2InternalDtdMap
         *            the public2internal DTD mapping
         */
        public InternalDtdEntityResolver(Map<String, String> public2InternalDtdMap) {
            this.public2InternalDtdMap = public2InternalDtdMap;
        }

        @Override
        public InputSource resolveEntity(String publicId, String systemId) throws SAXException {
            InputSource inputSource = null;
            if (public2InternalDtdMap.containsKey(publicId)) {
                final String dtdResourceName = public2InternalDtdMap.get(publicId);

                final InputStream dtdInputStream =
                    getClass().getClassLoader().getResourceAsStream(dtdResourceName);
                if (dtdInputStream == null) {
                    // -@cs[IllegalInstantiation] SAXException is in the overridden method signature
                    throw new SAXException("Unable to load internal dtd " + dtdResourceName);
                }
                inputSource = new InputSource(dtdInputStream);
            }
            return inputSource;
        }

    }

}
