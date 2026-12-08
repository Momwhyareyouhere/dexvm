package android.util;

/** The attributes of one element of a layout file (see BinaryXml). */
public interface AttributeSet {
    int getAttributeCount();
    String getAttributeName(int index);
    String getAttributeValue(int index);
    String getAttributeValue(String namespace, String name);
    int getAttributeNameResource(int index);
}
