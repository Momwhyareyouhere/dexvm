package android.util;

import org.xmlpull.v1.XmlPullParser;

/** XML helpers. */
public class Xml {
    /** The attributes of the parser's current element: our binary XML parser is one. */
    public static AttributeSet asAttributeSet(XmlPullParser parser) {
        if (parser instanceof AttributeSet) return (AttributeSet) parser;
        throw new UnsupportedOperationException("asAttributeSet on a text XML parser");
    }
}
