package desugar.java.lang;

import com.toasttab.android.signature.MinApi;

import java.util.function.Supplier;

public class DesugarThreadLocal {
    @MinApi(24)
    public static ThreadLocal withInitial(Supplier supplier) {
        throw new RuntimeException();
    }
}
