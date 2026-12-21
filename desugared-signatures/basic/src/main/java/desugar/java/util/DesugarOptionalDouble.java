package desugar.java.util;

import com.toasttab.android.signature.MinApi;

import java.util.function.DoubleConsumer;
import java.util.stream.DoubleStream;

@MinApi(24)
public class DesugarOptionalDouble {
    public void ifPresentOrElse(DoubleConsumer action, Runnable emptyAction) {
        throw new RuntimeException();
    }

    public boolean isEmpty() {
        throw new RuntimeException();
    }

    public double orElseThrow() {
        throw new RuntimeException();
    }

    public DoubleStream stream() {
        throw new RuntimeException();
    }
}
