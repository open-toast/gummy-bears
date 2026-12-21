package desugar.java.util;

import com.toasttab.android.signature.MinApi;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

@MinApi(24)
public class DesugarOptional {
    public void ifPresentOrElse(Consumer action, Runnable emptyAction) {
        throw new RuntimeException();
    }

    public boolean isEmpty() {
        throw new RuntimeException();
    }

    public Optional or(Supplier supplier) {
        throw new RuntimeException();
    }

    public Object orElseThrow() {
        throw new RuntimeException();
    }

    public Stream stream() {
        throw new RuntimeException();
    }
}
