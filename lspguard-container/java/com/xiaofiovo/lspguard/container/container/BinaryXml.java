package com.xiaofiovo.lspguard.container.container;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal Android binary XML (AXML) reader. Used to read AndroidManifest.xml from an APK
 * without installing it. Only the chunks needed by a manifest are handled.
 */
public final class BinaryXml {

    public static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_REFERENCE = 0x01;
    private static final int TYPE_INT_DEC = 0x10;
    private static final int TYPE_INT_HEX = 0x11;
    private static final int TYPE_INT_BOOLEAN = 0x12;

    public static final class Attr {
        public String namespace;
        public String name;
        public int type;
        public int data;
        public String rawValue;
        public String stringValue;

        public String asString() {
            if (stringValue != null) {
                return stringValue;
            }
            if (rawValue != null) {
                return rawValue;
            }
            if (type == TYPE_REFERENCE) {
                return String.format("@0x%08x", data);
            }
            return null;
        }

        public int asInt(int fallback) {
            if (type == TYPE_INT_DEC || type == TYPE_INT_HEX || type == TYPE_INT_BOOLEAN) {
                return data;
            }
            String value = asString();
            if (value != null) {
                try {
                    return Integer.parseInt(value.trim());
                } catch (Throwable ignored) {
                }
            }
            return fallback;
        }

        public boolean asBoolean(boolean fallback) {
            if (type == TYPE_INT_BOOLEAN) {
                return data != 0;
            }
            String value = asString();
            if ("true".equalsIgnoreCase(value)) {
                return true;
            }
            if ("false".equalsIgnoreCase(value)) {
                return false;
            }
            return fallback;
        }
    }

    public static final class Element {
        public String namespace;
        public String name;
        public Element parent;
        public final List<Attr> attrs = new ArrayList<Attr>();
        public final List<Element> children = new ArrayList<Element>();

        public Attr attr(String attrName) {
            for (Attr attr : attrs) {
                if (attrName.equals(attr.name)) {
                    return attr;
                }
            }
            return null;
        }

        public String attrString(String attrName) {
            Attr attr = attr(attrName);
            return attr == null ? null : attr.asString();
        }

        public int attrInt(String attrName, int fallback) {
            Attr attr = attr(attrName);
            return attr == null ? fallback : attr.asInt(fallback);
        }

        public boolean attrBoolean(String attrName, boolean fallback) {
            Attr attr = attr(attrName);
            return attr == null ? fallback : attr.asBoolean(fallback);
        }

        public Element child(String childName) {
            for (Element child : children) {
                if (childName.equals(child.name)) {
                    return child;
                }
            }
            return null;
        }

        public List<Element> children(String childName) {
            List<Element> result = new ArrayList<Element>();
            for (Element child : children) {
                if (childName.equals(child.name)) {
                    result.add(child);
                }
            }
            return result;
        }
    }

    private BinaryXml() {
    }

    public static Element parse(byte[] data) throws Exception {
        if (data == null || data.length < 8) {
            throw new IllegalArgumentException("empty axml");
        }
        int type = u16(data, 0);
        int headerSize = u16(data, 2);
        int size = u32(data, 4);
        if (type != 0x0003) {
            throw new IllegalArgumentException("not a binary xml: 0x" + Integer.toHexString(type));
        }
        if (size <= 0 || size > data.length) {
            size = data.length;
        }
        String[] strings = null;
        Element root = null;
        Element current = null;
        int offset = headerSize;
        while (offset + 8 <= size) {
            int chunkType = u16(data, offset);
            int chunkHeader = u16(data, offset + 2);
            int chunkSize = u32(data, offset + 4);
            if (chunkSize < 8 || offset + chunkSize > size) {
                break;
            }
            if (chunkType == 0x0001) {
                strings = readStringPool(data, offset, chunkHeader, chunkSize);
            } else if (chunkType == 0x0102) {
                if (strings == null) {
                    throw new IllegalArgumentException("string pool missing");
                }
                Element element = readStartElement(data, offset, chunkHeader, strings);
                if (current == null) {
                    root = element;
                } else {
                    element.parent = current;
                    current.children.add(element);
                }
                current = element;
            } else if (chunkType == 0x0103) {
                if (current != null) {
                    current = current.parent;
                }
            }
            offset += chunkSize;
        }
        if (root == null) {
            throw new IllegalArgumentException("no root element");
        }
        return root;
    }

    private static Element readStartElement(byte[] data, int offset, int headerSize,
                                            String[] strings) {
        int ext = offset + headerSize;
        Element element = new Element();
        int nsIndex = u32(data, ext);
        int nameIndex = u32(data, ext + 4);
        element.namespace = stringAt(strings, nsIndex);
        element.name = stringAt(strings, nameIndex);

        int attributeStart = u16(data, ext + 8);
        int attributeSize = u16(data, ext + 10);
        int attributeCount = u16(data, ext + 12);
        if (attributeSize <= 0) {
            attributeSize = 20;
        }
        int attrOffset = ext + attributeStart;
        for (int i = 0; i < attributeCount; i++) {
            int base = attrOffset + i * attributeSize;
            if (base + 20 > data.length) {
                break;
            }
            Attr attr = new Attr();
            attr.namespace = stringAt(strings, u32(data, base));
            attr.name = stringAt(strings, u32(data, base + 4));
            int rawIndex = u32(data, base + 8);
            if (rawIndex != -1 && rawIndex != 0xFFFFFFFF) {
                attr.rawValue = stringAt(strings, rawIndex);
            }
            attr.type = data[base + 15] & 0xFF;
            attr.data = u32(data, base + 16);
            if (attr.type == TYPE_STRING) {
                attr.stringValue = stringAt(strings, attr.data);
            }
            element.attrs.add(attr);
        }
        return element;
    }

    private static String[] readStringPool(byte[] data, int offset, int headerSize,
                                           int chunkSize) {
        int stringCount = u32(data, offset + 8);
        int flags = u32(data, offset + 16);
        int stringsStart = u32(data, offset + 20);
        boolean utf8 = (flags & 0x00000100) != 0;
        String[] strings = new String[stringCount];
        int offsetsBase = offset + headerSize;
        int stringsBase = offset + stringsStart;
        int limit = offset + chunkSize;
        for (int i = 0; i < stringCount; i++) {
            int indexOffset = offsetsBase + i * 4;
            if (indexOffset + 4 > limit) {
                break;
            }
            int stringOffset = u32(data, indexOffset);
            int position = stringsBase + stringOffset;
            if (position < 0 || position >= limit) {
                strings[i] = "";
                continue;
            }
            try {
                if (utf8) {
                    int[] first = decodeUtf8Length(data, position);
                    position += first[1];
                    int[] second = decodeUtf8Length(data, position);
                    position += second[1];
                    int byteLength = second[0];
                    if (position + byteLength > limit) {
                        byteLength = Math.max(0, limit - position);
                    }
                    strings[i] = new String(data, position, byteLength, StandardCharsets.UTF_8);
                } else {
                    int length = u16(data, position);
                    position += 2;
                    if ((length & 0x8000) != 0) {
                        length = ((length & 0x7FFF) << 16) | u16(data, position);
                        position += 2;
                    }
                    if (position + length * 2 > limit) {
                        length = Math.max(0, (limit - position) / 2);
                    }
                    strings[i] = new String(data, position, length * 2,
                        StandardCharsets.UTF_16LE);
                }
            } catch (Throwable t) {
                strings[i] = "";
            }
        }
        return strings;
    }

    private static int[] decodeUtf8Length(byte[] data, int position) {
        int first = data[position] & 0xFF;
        if ((first & 0x80) != 0) {
            int second = data[position + 1] & 0xFF;
            return new int[]{((first & 0x7F) << 8) | second, 2};
        }
        return new int[]{first, 1};
    }

    private static String stringAt(String[] strings, int index) {
        if (strings == null || index < 0 || index >= strings.length) {
            return null;
        }
        return strings[index];
    }

    private static int u16(byte[] data, int offset) {
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }

    private static int u32(byte[] data, int offset) {
        return (data[offset] & 0xFF)
            | ((data[offset + 1] & 0xFF) << 8)
            | ((data[offset + 2] & 0xFF) << 16)
            | ((data[offset + 3] & 0xFF) << 24);
    }
}
