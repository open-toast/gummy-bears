package desugar.java.util.function;

import com.toasttab.android.signature.MinApi;

import java.util.function.Predicate;

@MinApi(24)
public class DesugarPredicate {
    public static Predicate not(Predicate target) {
        throw new RuntimeException();
    }
}
