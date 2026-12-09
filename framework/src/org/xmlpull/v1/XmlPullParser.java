package org.xmlpull.v1;

/** Reads an XML document event by event (start tag, end tag, text ...). */
public interface XmlPullParser {
    int START_DOCUMENT = 0, END_DOCUMENT = 1, START_TAG = 2, END_TAG = 3, TEXT = 4;
    String NO_NAMESPACE = "";

    int next() throws XmlPullParserException, java.io.IOException;
    int nextTag() throws XmlPullParserException, java.io.IOException;
    int getEventType() throws XmlPullParserException;
    String getName();
    String getNamespace();
    String getText();
    int getDepth();
    String getPositionDescription();
    int getAttributeCount();
    String getAttributeName(int index);
    String getAttributeNamespace(int index);
    String getAttributeValue(int index);
    String getAttributeValue(String namespace, String name);
    boolean isEmptyElementTag() throws XmlPullParserException;
    void require(int type, String namespace, String name) throws XmlPullParserException, java.io.IOException;
}
