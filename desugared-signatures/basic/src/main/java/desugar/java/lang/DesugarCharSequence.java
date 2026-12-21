package desugar.java.lang;

public class DesugarCharSequence {
    public static int compare(CharSequence a, CharSequence b) {
        throw new RuntimeException();
    }
}
