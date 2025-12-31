public class CompilationException extends Exception {
    public CompilationException(String message, int line) {
        super(String.format("%s (line %d)", message, line));
    }
}
