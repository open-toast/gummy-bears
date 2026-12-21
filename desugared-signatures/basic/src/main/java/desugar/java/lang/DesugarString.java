package desugar.java.lang;

public class DesugarString {
    public static String join(CharSequence c, CharSequence[] s) {
        throw new RuntimeException();
    }

    public static String join(CharSequence c, Iterable i) {
        throw new RuntimeException();
    }

    public boolean isBlank() {
        throw new RuntimeException();
    }

    public String repeat(int count) {
        throw new RuntimeException();
    }

    public String strip() {
        throw new RuntimeException();
    }

    public String stripLeading() {
        throw new RuntimeException();
    }

    public String stripTrailing() {
        throw new RuntimeException();
    }
}
