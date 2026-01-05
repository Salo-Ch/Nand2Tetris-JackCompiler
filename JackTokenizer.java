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

    TokenType tokenType;

    String token;
    Keyword keyword;
    char symbol;
    String identifier;
    int intVal;
    String stringVal;

    private int lastChar = -1; //The last character read from the advance function

    private int currentLine = 1;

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
            this.token = firstChar.toString();
            return true;
        }

        if (firstChar != '"')
            token += firstChar;

        while ((ci = reader.read()) != -1) {
            char c = (char)ci;
            if (c == '\n')
                currentLine++;
            if (tokenType == TokenType.STRING_CONST) {
                if (c == '"') {
                    stringVal = token;
                    this.token = token;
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
            //If it's not a valid char nor part of a string, save the token and return
            lastChar = c;
            if (tokenType == TokenType.INT_CONST) {
                try {
                    intVal = Integer.parseInt(token);
                    this.token = token;
                    return true;
                } catch (NumberFormatException e) {
                    throw new CompilationException(String.format("'%s' is not a number", token), currentLine);
                }
            }
            else if (KEYWORDS.containsKey(token)) {
                tokenType = TokenType.KEYWORD;
                keyword = KEYWORDS.get(token);
                this.token = token;
                return true;
            }
            else {
                tokenType = TokenType.IDENTIFIER;
                identifier = token;
                this.token = token;
                return true;
            }
        }
        return false;
    }

    // public TokenType getTokenType() {
    //     return tokenType;
    // }

    public int getCurrentLine() {
        return currentLine;
    }

    /**
     * Returns the first character for the new token
     * @return First character of the new token
     * @throws IOException
     * @throws CompilationException
     */
    private Character getFirstChar() throws IOException, CompilationException {
        int ci;
        char c;

        if (lastChar != -1)
            ci = lastChar;
        else
            ci = reader.read();

        if (ci == (int)'\n')
            currentLine++;
        
        ci = ignoreCommentsAndWhitespace(ci);

        if (ci == (int)'\n')
            currentLine++;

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

    /**
     * Gets the last char read and reads the file until a non-comment/whitespace char is read.
     * @param initialC the last char that was read
     * @return The first char read that isn't either whitespace or comment
     * @throws IOException
     * @throws CompilationException
     */
    private int ignoreCommentsAndWhitespace(int initialC) throws IOException, CompilationException {
        int ci = initialC;
        char c;
        boolean trailingSlash = false;
        boolean trailingAst = false;
        boolean inNormalComment = false;
        boolean inBlockComment = false;
        boolean inAPIBlockComment = false;
        do {
            c = (char)ci;
            if (c == '/') {
                if (trailingSlash)
                    inNormalComment = true;
                else if (trailingAst) {
                    if (inBlockComment || inAPIBlockComment) {
                        inBlockComment = false;
                        inAPIBlockComment = false;
                    }
                    else
                        throw new CompilationException("Unexpected */", currentLine);
                }
                trailingSlash = true;
                continue;
            }
            else if (c == '*') {
                if (trailingSlash)
                    inBlockComment = true;
                if (inBlockComment && trailingAst) {
                    inBlockComment = false;
                    inAPIBlockComment = true;
                }
                trailingAst = true;
                continue;
            }
            else {
                trailingAst = false;
                trailingSlash = false;
            }

            if (Character.isWhitespace(c) || inNormalComment || inBlockComment || inAPIBlockComment) {
                if (c == '\n') {
                    if (inNormalComment)
                        inNormalComment = false;
                    if (inBlockComment)
                        throw new CompilationException("Block comment not closed", currentLine);
                    currentLine++;
                }
                continue;
            }
            else
                return ci;
        } while ((ci = reader.read()) != -1);
        return -1;
    }

    private static boolean isValidChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
            || c == '_' || (c >= '0' && c <= '9');
    }
}
