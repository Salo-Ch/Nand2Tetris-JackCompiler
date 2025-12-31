import java.io.BufferedWriter;

public class CompilationEngine {
    private BufferedWriter writer;

    public CompilationEngine(BufferedWriter writer) {
        this.writer = writer;
        System.out.println(this.writer.toString());
    }
}
