import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class JackTokenizer {
    private final List<Character> SYMBOLS = new ArrayList<>(
        Arrays.asList(
            '{', '}', '(', ')', '[', ']', '.', ',', ';', '+',
            '-', '*', '/', '&', '|', '&', '<', '>', '=', '~'
    ));
    private static final Map<String, Keyword> KEYWORDS = Map.ofEntries(
        Map.entry("class", Keyword.CLASS),
        Map.entry("constructor", Keyword.CONSTRUCTOR),
        Map.entry("function", Keyword.FUNCTION),
        Map.entry("method", Keyword.METHOD),
        Map.entry("field", Keyword.FIELD),
        Map.entry("static", Keyword.STATIC),
        Map.entry("var", Keyword.VAR),
        Map.entry("int", Keyword.INT),
        Map.entry("char", Keyword.CHAR),
        Map.entry("boolean", Keyword.BOOLEAN),
        Map.entry("void", Keyword.VOID),
        Map.entry("true", Keyword.TRUE),
        Map.entry("false", Keyword.FALSE),
        Map.entry("null", Keyword.NULL),
        Map.entry("this", Keyword.THIS),
        Map.entry("let", Keyword.LET),
        Map.entry("do", Keyword.DO),
        Map.entry("if", Keyword.IF),
        Map.entry("else", Keyword.ELSE),
        Map.entry("while", Keyword.WHILE),
        Map.entry("return", Keyword.RETURN)
    );

    private BufferedReader reader;

    private TokenType tokenType;

    public Keyword keyword;
    public char symbol;
    public String identifier;
    public int intVal;
    public String stringVal;

    private int lastChar = -1; //The last character read from the advance function

    private int currentLine = 0;

    public JackTokenizer(BufferedReader reader) {
        this.reader = reader;
        
    }

    public boolean advance() throws IOException, CompilationException {
        int ci;
        String token = "";

        Character firstChar = getFirstChar();
        if (firstChar == null && tokenType == null)
            return false;

        if (tokenType == TokenType.SYMBOL) {
            symbol = firstChar;
            //System.out.println(symbol);
            return true;
        }
        if (firstChar != '"')
            token += firstChar;

        while ((ci = reader.read()) != -1) {
            char c = (char)ci;

            if (tokenType == TokenType.STRING_CONST) {
                if (c == '"') {
                    stringVal = token;
                    //System.out.println(stringVal);
                    return true;
                }
                else {
                    token += c;
                    continue;
                }
            }
            if (isValidChar(c)) {
                token += c;
                continue;
            }
            lastChar = c;
            if (tokenType == TokenType.INT_CONST) {
                try {
                    intVal = Integer.parseInt(token);
                    //System.out.println(intVal);
                    return true;
                } catch (NumberFormatException e) {
                    throw new CompilationException(String.format("'%s' is not a number", token), currentLine - 1);
                }
            }
            else if (KEYWORDS.containsKey(token)) {
                tokenType = TokenType.KEYWORD;
                keyword = KEYWORDS.get(token);
                //System.out.println(token);
                return true;
            }
            else {
                tokenType = TokenType.IDENTIFIER;
                identifier = token;
                //System.out.println(identifier);
                return true;
            }
        }
        return false;
    }

    public TokenType getTokenType() {
        return tokenType;
    }

    private Character getFirstChar() throws IOException, CompilationException {
        int ci;
        char c;

        if (lastChar != -1)
            ci = lastChar;
        else
            ci = reader.read();

        while (ci != -1) {
            c = (char)ci;
            if (Character.isWhitespace(c)) {
                if (c == '\n')
                    currentLine++;
                ci = reader.read();
                continue;
            }
            if (c == '/') {
                if ((char)reader.read() == '/') {
                    while ((ci = reader.read()) != -1) {
                        if ((char)ci == '\n') {
                            currentLine++;
                            break;
                        }
                    }
                    continue;
                }
            }
            break;
        }
        
        lastChar = -1;
        if (ci == -1) {
            tokenType = null;
            return null;
        }
        c = (char)ci;
        
        if (c == '"')
            tokenType = TokenType.STRING_CONST;
        else if (SYMBOLS.contains(c))
            tokenType = TokenType.SYMBOL;
        else if (c >= '0' && c <= '9')
            tokenType = TokenType.INT_CONST;
        else if (isValidChar(c))
            tokenType = null;
        else
            throw new CompilationException("Invalid character: " + c, currentLine);
        return c;
    }

    private static boolean isValidChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
            || c == '_' || (c >= '0' && c <= '9');
    }
}
