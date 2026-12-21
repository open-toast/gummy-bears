package desugar.java.util.concurrent;

public class DesugarExecutorService {
    public void close() {
        throw new RuntimeException();
    }
}
