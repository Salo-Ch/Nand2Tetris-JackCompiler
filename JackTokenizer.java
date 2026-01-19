import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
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
    private Token token;

    // String token;
    // Keyword keyword;
    // char symbol;
    // String identifier;
    // int intVal;
    // String stringVal;

    private Deque<Character> chars;

    private int currentLine = 1;

    public JackTokenizer(BufferedReader reader) {
        this.reader = reader;
        chars = new ArrayDeque<Character>();
    }

    public boolean advance() throws IOException, CompilationException {
        Character c;
        String token = "";

        Character firstChar = parseFirstChar();
        if (firstChar == null && tokenType == null)
            return false;

        if (tokenType == TokenType.SYMBOL) {
            this.token = new Token<Character>(tokenType, firstChar.toString(), firstChar);
            return true;
        }

        if (firstChar != '"')
            token += firstChar;

        while ((c = getNextChar()) != null) {
            if (c == '\n')
                currentLine++;
            if (tokenType == TokenType.STRING_CONST) {
                if (c == '"') {
                    this.token = new Token<String>(tokenType, token, token);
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
            chars.addFirst(c);
            if (tokenType == TokenType.INT_CONST) {
                try {
                    int intVal = Integer.parseInt(token);
                    this.token = new Token<Integer>(tokenType, token, intVal);
                    return true;
                } catch (NumberFormatException e) {
                    throw new CompilationException(String.format("'%s' is not a number", token), currentLine);
                }
            }
            else if (KEYWORDS.containsKey(token)) {
                tokenType = TokenType.KEYWORD;
                Keyword keyword = KEYWORDS.get(token);
                this.token = new Token<Keyword>(tokenType, token, keyword);
                return true;
            }
            else {
                tokenType = TokenType.IDENTIFIER;
                this.token = new Token<String>(tokenType, token, token);
                return true;
            }
        }
        return false;
    }

    public Token getToken() {
        return token;
    }

    private void increaseLine() {
        CompilationException.currentLine = ++currentLine;
    }

    /**
     * Returns the first character for the new token
     * @return First character of the new token
     * @throws IOException
     * @throws CompilationException
     */
    private Character parseFirstChar() throws IOException, CompilationException {
        Character c;
        
        ignoreCommentsAndWhitespace();

        c = getNextChar();
        if (c == null) {
            tokenType = null;
            return null;
        }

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
     * @throws IOException
     * @throws CompilationException
     */
    private void ignoreCommentsAndWhitespace() throws IOException, CompilationException {
        Character c = getNextChar();
        boolean trailingSlash = false;
        boolean trailingAst = false;
        boolean inNormalComment = false;
        boolean inBlockComment = false;
        boolean inAPIBlockComment = false;
        do {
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
                } else
                    trailingSlash = true;
                trailingAst = false;
                continue;
            }
            else if (c == '*') {
                if (trailingSlash)
                    inBlockComment = true;
                if (inBlockComment && trailingAst) {
                    inBlockComment = false;
                    inAPIBlockComment = true;
                }
                trailingSlash = false;
                trailingAst = true;
                continue;
            }
            else {
                if (!inNormalComment && !inBlockComment && !inAPIBlockComment) {
                    if (trailingSlash)
                        chars.addLast('/');
                    if (trailingAst)
                        chars.addLast('*');
                }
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
            else {
                chars.addFirst(c);
                return;
            }
        } while ((c = getNextChar()) != null);
    }

    private Character getNextChar() throws IOException {
        Character c = chars.pollLast();
        if (c != null)
            return c;

        int ci = reader.read();
        if (ci == -1)
            return null;

        return (char)ci;
    }

    private static boolean isValidChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
            || c == '_' || (c >= '0' && c <= '9');
    }
}
