// Arithmetic, control flow, strings, arrays, objects, exceptions.
// Floats are printed as raw bits too, so any rounding difference shows.
import java.util.ArrayList;
import java.util.List;

public class Basics {
    interface Shape { float area(); }

    static abstract class Base implements Shape {
        final String name;
        static int made;
        Base(String name) { this.name = name; made++; }
        public String toString() { return name + "(" + area() + ")"; }
    }

    static class Square extends Base {
        final float side;
        Square(float s) { super("square"); side = s; }
        public float area() { return side * side; }
    }

    static class Circle extends Base {
        final double r;
        Circle(double r) { super("circle"); this.r = r; }
        public float area() { return (float) (Math.PI * r * r); }
    }

    static final int[] PRIMES = {2, 3, 5, 7, 11, 13};
    static long counter = 1L << 40;

    static int fib(int n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }

    static String kind(int x) {
        switch (x) {
            case 1: return "one";
            case 2: return "two";
            case 3: return "three";
            case 100: return "hundred";
            case -7: return "minus seven";
            default: return "other";
        }
    }

    static String word(String s) {
        switch (s.length()) {
            case 0: return "empty";
            case 1: return "short";
            default: return "long";
        }
    }

    public static void main(String[] args) {
        // ints and longs
        int a = 7, b = -3;
        System.out.println(a / b);
        System.out.println(a % b);
        System.out.println(Integer.MIN_VALUE / -1);
        System.out.println(a << 30);
        System.out.println(b >> 1);
        System.out.println(b >>> 28);
        System.out.println(counter * 3 + 7);
        System.out.println(Long.MIN_VALUE / -1L);
        System.out.println((counter >>> 3) ^ 0x55L);
        System.out.println((byte) 300 + " " + (short) 70000 + " " + (int) (char) -1);
        System.out.println(fib(20));

        // floats and doubles
        float f = 1.0f / 3.0f;
        double d = Math.sqrt(2.0);
        System.out.println(f);
        System.out.println(Integer.toHexString(Float.floatToIntBits(f)));
        System.out.println(d);
        System.out.println(Long.toHexString(Double.doubleToLongBits(d)));
        System.out.println((int) Float.NaN + " " + (int) 1e20f + " " + (long) -1e30);
        System.out.println(0.1 + 0.2);
        System.out.println(100.0f + " " + 1e7f + " " + 0.001 + " " + 1.0E-4 + " " + 123456.78f);
        System.out.println(5.5f % 2.0f);
        System.out.println(Math.min(-0.0f, 0.0f) + " " + Math.max(Float.NaN, 1f));
        System.out.println(Math.round(2.5f) + " " + Math.round(-2.5) + " " + Math.round(-2.6f));
        System.out.println(Float.compare(0.0f, -0.0f) + " " + (0.0f == -0.0f));
        System.out.println(1.0 / 0 + " " + -1.0 / 0 + " " + 0.0 / 0);

        // control flow
        StringBuilder sb = new StringBuilder();
        for (int x : new int[] {1, 2, 3, 100, -7, 42}) sb.append(kind(x)).append(',');
        System.out.println(sb);
        System.out.println(word("") + word("a") + word("abc"));
        int sum = 0;
        for (int p : PRIMES) sum += p;
        System.out.println("sum of primes " + sum);

        // arrays
        int[][] grid = new int[3][4];
        grid[1][2] = 5;
        System.out.println(grid.length + " " + grid[0].length + " " + grid[1][2]);
        char[] cs = "hello".toCharArray();
        cs[0] = 'J';
        System.out.println(new String(cs));
        byte[] bytes = {(byte) 200, 100};
        System.out.println(bytes[0] + bytes[1]);
        long[] longs = new long[2];
        longs[1] = -5;
        System.out.println(longs[0] + longs[1]);
        boolean[] flags = new boolean[3];
        flags[2] = true;
        System.out.println(flags[1] + " " + flags[2]);
        int[] copy = new int[6];
        System.arraycopy(PRIMES, 1, copy, 0, 4);
        System.out.println(copy[0] + " " + copy[3] + " " + copy[4]);

        // objects, interfaces, virtual calls
        List<Shape> shapes = new ArrayList<>();
        shapes.add(new Square(3));
        shapes.add(new Circle(1));
        for (Shape s : shapes) System.out.println(s);
        System.out.println(Base.made + " " + (shapes.get(0) instanceof Square) + " " + (shapes.get(1) instanceof Square));
        Object o = shapes.get(1);
        System.out.println(((Base) o).name + " " + o.getClass().getSimpleName());

        // strings
        String s = "Hello, " + "Dalvik";
        System.out.println(s + " " + s.length() + " " + s.charAt(7) + " " + s.indexOf("Dal") + " " + s.substring(7));
        System.out.println(s.equals("Hello, Dalvik") + " " + s.hashCode() + " " + "".isEmpty());
        System.out.println("a".compareTo("b") + " " + s.startsWith("Hell") + " " + s.endsWith("x"));
        System.out.println(String.valueOf(3.5f) + String.valueOf('x') + String.valueOf(true) + 12L);
        System.out.println(Integer.parseInt("-1234") + " " + Boolean.parseBoolean("TRUE"));
        String uni = "é中😀";
        System.out.println(uni.length() + " " + uni);

        // exceptions
        try {
            System.out.println(a / (b + 3));
        } catch (ArithmeticException e) {
            System.out.println("caught " + e.getClass().getName());
        }
        try {
            int[] small = new int[2];
            small[5] = 1;
        } catch (ArrayIndexOutOfBoundsException e) {
            System.out.println("caught index");
        }
        try {
            Object x = "text";
            Integer i = (Integer) x;
            System.out.println(i);
        } catch (ClassCastException e) {
            System.out.println("caught cast");
        }
        try {
            String n = null;
            n.length();
        } catch (NullPointerException e) {
            System.out.println("caught null");
        }
        try {
            throw new IllegalStateException("mine");
        } catch (RuntimeException e) {
            System.out.println("caught " + e);
        } finally {
            System.out.println("finally");
        }
        try {
            Integer.parseInt("x1");
        } catch (NumberFormatException e) {
            System.out.println(e.getMessage());
        }
        System.out.println("done");
    }
}
