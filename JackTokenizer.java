import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class JackTokenizer {
    private final List<Character> symbols = new ArrayList<>(
        Arrays.asList(
            '{', '}', '(', ')', '[', ']', '.', ',', ';', '+',
            '-', '*', '/', '&', '|', '&', '<', '>', '=', '~'
    ));

    private BufferedReader reader;

    private TokenType tokenType;

    private char symbol;
    private int intVal;
    private String stringVal;

    private int lastChar = -1; //The last character read from the advance function

    private int currentLine = 0;

    public JackTokenizer(BufferedReader reader) {
        this.reader = reader;
        
    }

    public boolean advance() throws IOException, CompilationException {
        int ci;
        String token = "";

        Character firstChar = getFirstChar();
        if (firstChar != null) {
            if (tokenType == TokenType.SYMBOL) {
                symbol = firstChar;
                return true;
            }
            token += firstChar;
        }

        while ((ci = reader.read()) != -1) {
            char c = (char)ci;

            if (Character.isWhitespace(c)) {
                if (c == '\n')
                    currentLine++;

                if (tokenType == TokenType.INT_CONST) {
                    try {
                        intVal = Integer.parseInt(token);
                        return true;
                    } catch (NumberFormatException e) {
                        throw new CompilationException(String.format("'%s' is not a number", token), currentLine - 1);
                    }
                }
                else if (tokenType == null) { //This means it's either Keyword, Identifier, or invalid

                }

            }

            if (tokenType == TokenType.STRING_CONST) {
                if (c == '"') {
                    stringVal = token;
                    return true;
                }
                else {
                    token += c;
                }
            }
        }
        return false;
    }

    private Character getFirstChar() throws IOException {
        int ci;
        char c;

        if (lastChar != -1)
            ci = lastChar;
        else {
            while ((ci = reader.read()) != -1) {
                if (Character.isWhitespace((char)ci)) {
                    if ((char)ci == '\n')
                        currentLine++;
                    continue;
                }
                break;
            }
        }

        lastChar = -1;
        
        if (ci == -1) {
            tokenType = null;
            return null;
        }
        else
            c = (char)ci;
        
        if (c == '"') {
            tokenType = TokenType.STRING_CONST;
            return null;
        }
        else if (ci >= (int)'0' && ci <= (int)'9') {
            tokenType = TokenType.INT_CONST;
        }
        else if (symbols.contains(c)) {
            tokenType = TokenType.SYMBOL;
        }
        else
            tokenType = null;
        
        return c;
    }
}
