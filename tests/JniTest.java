// JNI: Java calling C and C calling Java. The C side is tests/JniTest.c; it
// runs natively on the real JVM and as ARM64 code (in arm64emu) on dexvm, and
// both must print the same.
public class JniTest {
    static { System.loadLibrary("JniTest"); }

    // fields the C code reads and writes
    int count = 3;
    float ratio = 1.5f;
    boolean flag;
    byte small = -2;
    char letter = 'q';
    short medium = -300;
    long big = 1L << 40;
    double precise = 0.125;
    String label = "start";
    static String greeting = "hello";
    static int counter = 7;

    JniTest() {}
    JniTest(int count) { this.count = count; }

    // ---- Java → C: arguments and results of every type
    static native int add(int a, int b);
    static native double mix(int a0, double d0, int a1, double d1, int a2, double d2, int a3, double d3,
                             int a4, double d4, int a5, double d5, int a6, double d6, int a7, double d7,
                             int a8, double d8, int a9, double d9);
    static native float half(float f);
    static native boolean invert(boolean b);
    static native byte negByte(byte b);
    static native char nextChar(char c);
    static native short negShort(short s);
    static native long times3(long v);
    static native int twice(int x);          // overloaded: C has the long names
    static native int twice(String s);
    native String greet(String who);         // an instance method
    static native void missing();            // no C code at all

    // ---- C → Java
    static native String callBack(JniTest t);
    static native double sumFloatsV();
    static native int scaleA();
    static native int nonvirtualWho(JniTest t);
    native void touchFields();
    static native JniTest make(int count);
    static native int classInfo(Object o);
    static native int registered(int x);     // bound by RegisterNatives in JNI_OnLoad

    // ---- strings and arrays
    static native int unicode(String s);
    static native String fromChars();
    static native int sumArray(int[] a);
    static native void fillSquares(double[] d);
    static native byte[] bytesOf(int n);
    static native String[] split3(String a, String b, String c);
    static native int outOfBounds(int[] a);

    // ---- exceptions and references
    static native void throwFromNative(String message);
    static native int catchJavaException();
    static native void rethrow();
    static native void keep(Object o);
    static native Object kept();

    // called from C
    String combine(int a, long b, char c, short d, byte e, boolean f, int g, int h, float i, double j, String s) {
        return a + "," + b + "," + c + "," + d + "," + e + "," + f + "," + g + "," + h + "," + i + "," + j + "," + s;
    }
    static double sumFloats(float a, float b, float c, float d, float e, float f, float g, float h, float i, float j) {
        return a + 2 * b + 3 * c + 4 * d + 5 * e + 6 * f + 7 * g + 8 * h + 9 * i + 10 * j;
    }
    static int scale(int a, float b, long c) { return (int) (a * b) + (int) c; }
    static void boom() { throw new RuntimeException("boom"); }
    int who() { return 1; }

    static class Child extends JniTest {
        int who() { return 2; }
    }

    public static void main(String[] args) {
        System.out.println("add = " + add(40, 2));
        System.out.println("mix = " + mix(1, 0.5, 2, 1.5, 3, 2.5, 4, 3.5, 5, 4.5, 6, 5.5, 7, 6.5, 8, 7.5, 9, 8.5, 10, 9.5));
        System.out.println("half = " + half(7f));
        System.out.println("invert = " + invert(true) + " " + invert(false));
        System.out.println("negByte = " + negByte((byte) 5) + " " + negByte((byte) -128));
        System.out.println("nextChar = " + nextChar('a') + " " + (int) nextChar('￿'));
        System.out.println("negShort = " + negShort((short) 300) + " " + negShort((short) -32768));
        System.out.println("times3 = " + times3(1L << 50) + " " + times3(-7));
        System.out.println("twice = " + twice(21) + " " + twice("four"));
        System.out.println("greet = " + new JniTest().greet("dexvm"));
        try {
            missing();
            System.out.println("missing: no error?");
        } catch (UnsatisfiedLinkError e) {
            System.out.println("missing: " + e.getClass().getName());
        }

        JniTest t = new JniTest();
        System.out.println("callBack = " + callBack(t));
        System.out.println("sumFloatsV = " + sumFloatsV());
        System.out.println("scaleA = " + scaleA());
        System.out.println("nonvirtualWho = " + nonvirtualWho(new Child()));
        t.touchFields();
        System.out.println("fields = " + t.count + " " + t.ratio + " " + t.flag + " " + t.small + " " + t.letter + " " +
                t.medium + " " + t.big + " " + t.precise + " " + t.label + " " + greeting + " " + counter);
        System.out.println("make = " + make(99).count);
        System.out.println("classInfo = " + classInfo("text") + " " + classInfo(new Child()));
        System.out.println("registered = " + registered(12));

        System.out.println("unicode = " + unicode("héllo€"));
        System.out.println("fromChars = " + fromChars());
        System.out.println("sumArray = " + sumArray(new int[] {1, 2, 3, 400, -5}));
        double[] squares = new double[5];
        fillSquares(squares);
        System.out.println("fillSquares = " + squares[0] + " " + squares[1] + " " + squares[4]);
        byte[] bytes = bytesOf(8);
        System.out.println("bytesOf = " + bytes.length + " " + bytes[1] + " " + bytes[7]);
        String[] parts = split3("x", "y", "z");
        System.out.println("split3 = " + parts.length + " " + parts[0] + parts[1] + parts[2]);
        try {
            outOfBounds(new int[3]);
            System.out.println("outOfBounds: no error?");
        } catch (ArrayIndexOutOfBoundsException e) {
            System.out.println("outOfBounds: " + e.getClass().getName());
        }

        try {
            throwFromNative("thrown in C");
        } catch (IllegalStateException e) {
            System.out.println("throwFromNative: " + e.getMessage());
        }
        System.out.println("catchJavaException = " + catchJavaException());
        try {
            rethrow();
        } catch (RuntimeException e) {
            System.out.println("rethrow: " + e.getMessage());
        }
        Object o = new JniTest(5);
        keep(o);
        System.out.println("kept = " + (kept() == o));
    }
}
