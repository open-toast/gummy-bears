package desugar.java.util;

import com.toasttab.android.signature.MinApi;

import java.util.function.LongConsumer;
import java.util.stream.LongStream;

@MinApi(24)
public class DesugarOptionalLong {
    public void ifPresentOrElse(LongConsumer action, Runnable emptyAction) {
        throw new RuntimeException();
    }

    public boolean isEmpty() {
        throw new RuntimeException();
    }

    public long orElseThrow() {
        throw new RuntimeException();
    }

    public LongStream stream() {
        throw new RuntimeException();
    }
}
