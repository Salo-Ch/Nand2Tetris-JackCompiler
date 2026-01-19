public class CompilationException extends Exception {
    static String currentFile;
    static int currentLine;

    public CompilationException(String message) {
        super(String.format("%s (%s line %d)", message, currentFile, currentLine));
    }
}
