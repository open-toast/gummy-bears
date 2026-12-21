package desugar.java.util;

import com.toasttab.android.signature.MinApi;

import java.util.function.IntConsumer;
import java.util.stream.IntStream;

@MinApi(24)
public class DesugarOptionalInt {
    public void ifPresentOrElse(IntConsumer action, Runnable emptyAction) {
        throw new RuntimeException();
    }

    public boolean isEmpty() {
        throw new RuntimeException();
    }

    public int orElseThrow() {
        throw new RuntimeException();
    }

    public IntStream stream() {
        throw new RuntimeException();
    }
}
