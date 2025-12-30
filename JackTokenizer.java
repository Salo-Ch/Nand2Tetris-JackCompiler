import java.util.stream.Stream;

public class JackTokenizer {
    private Stream<String> lines;

    public JackTokenizer(Stream<String> lines) {
        this.lines = lines;
    }
}
