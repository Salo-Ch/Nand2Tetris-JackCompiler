import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

public class JackAnalyzer {
    public static void main(String[] args) {
        Path path;

        if (args.length == 0)
            path = Paths.get(System.getProperty("user.dir"));
        else
            path = Paths.get(args[0]);

        if (Files.isRegularFile(path)) {
            if (path.getFileName().toString().endsWith(".jack"))
                writeXML(path);
            else
                System.out.println(String.format("File %s not a .jack file", path.getFileName().toString()));
        }
        else if (Files.isDirectory(path)) {
            try (Stream<Path> stream = Files.list(path)) {
                List<Path> files = stream.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".jack")).toList();
                for (Path filePath : files) {
                    writeXML(filePath);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    private static void writeXML(Path path) {
        String outputName = path.getFileName().toString();
        outputName = outputName.substring(0, outputName.length() - 5) + ".xml";
        try (
            BufferedReader reader = Files.newBufferedReader(path);
            //BufferedWriter writer = Files.newBufferedWriter(path.resolveSibling(outputName));
        ) {
            JackTokenizer tokenizer = new JackTokenizer(reader);
            while (tokenizer.advance()) {
                switch (tokenizer.getTokenType()) {
                    case TokenType.KEYWORD:
                        System.out.println(tokenizer.keyword);
                        break;
                    case TokenType.SYMBOL:
                        System.out.println(tokenizer.symbol);
                        break;
                    case TokenType.IDENTIFIER:
                        System.out.println(tokenizer.identifier);
                        break;
                    case TokenType.INT_CONST:
                        System.out.println(tokenizer.intVal);
                        break;
                    case TokenType.STRING_CONST:
                        System.out.println(tokenizer.stringVal);
                        break;
                    default:
                        System.out.println("HUHHH?");
                        break;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}