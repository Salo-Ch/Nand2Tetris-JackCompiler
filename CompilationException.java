public class CompilationException extends Exception {
    public static String currentFile;

    public CompilationException(String message, int line) {
        super(String.format("%s (%s line %d)", message, currentFile, line));
    }
}
