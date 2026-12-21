package desugar.java.util;

import com.toasttab.android.signature.MinApi;

import java.util.Comparator;
import java.util.function.Supplier;

public class DesugarObjects {
    public static boolean deepEquals(Object a, Object b) {
        throw new RuntimeException();
    }

    public static boolean equals(Object a, Object b) {
        throw new RuntimeException();
    }

    public static boolean isNull(Object a) {
        throw new RuntimeException();
    }

    public static boolean nonNull(Object a) {
        throw new RuntimeException();
    }

    public static int checkFromIndexSize(int a, int b, int c) {
        throw new RuntimeException();
    }

    public static int checkFromToIndex(int a, int b, int c) {
        throw new RuntimeException();
    }

    public static int checkIndex(int a, int b) {
        throw new RuntimeException();
    }

    public static int compare(Object a, Object b, Comparator<?> c) {
        throw new RuntimeException();
    }

    public static int hash(Object[] a) {
        throw new RuntimeException();
    }

    public static int hashCode(Object a) {
        throw new RuntimeException();
    }

    public static Object requireNonNull(Object a) {
        throw new RuntimeException();
    }

    public static Object requireNonNull(Object a, String b) {
        throw new RuntimeException();
    }

    public static Object requireNonNullElse(Object a, Object b) {
        throw new RuntimeException();
    }

    public static String toString(Object a) {
        throw new RuntimeException();
    }

    public static String toString(Object a, String b) {
        throw new RuntimeException();
    }

    public static long checkFromIndexSize(long a, long b, long c) {
        throw new RuntimeException();
    }

    public static long checkFromToIndex(long a, long b, long c) {
        throw new RuntimeException();
    }

    public static long checkIndex(long a, long b) {
        throw new RuntimeException();
    }

    public static String toIdentityString(Object a) {
        throw new RuntimeException();
    }

    @MinApi(24)
    public static Object requireNonNullElseGet(Object a, Supplier b) {
        throw new RuntimeException();
    }
}
