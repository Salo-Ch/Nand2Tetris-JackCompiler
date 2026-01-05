import java.io.BufferedWriter;
import java.io.IOException;
import java.util.Map;

public class CompilationEngine {
    private BufferedWriter writer;
    private JackTokenizer tokenizer;

    private int indent = 0;

    private static final Map<TokenType, String> TYPE_LABELS = Map.of(
        TokenType.KEYWORD, "keyword",
        TokenType.SYMBOL, "symbol",
        TokenType.IDENTIFIER, "identifier",
        TokenType.INT_CONST, "integerConstant",
        TokenType.STRING_CONST, "stringConstant"
    );

    public CompilationEngine(BufferedWriter writer, JackTokenizer tokenizer) throws Exception {
        this.writer = writer;
        this.tokenizer = tokenizer;
    }

    public void compileClass() throws IOException, CompilationException {
        writeXMLTag("class", true);
        indent++;
        process("class");
        process(TokenType.IDENTIFIER);
        process("{");
        while (tokenizer.tokenType == TokenType.KEYWORD && (
            tokenizer.keyword == Keyword.FIELD ||
            tokenizer.keyword == Keyword.STATIC
        )) {
            compileClassVarDec();
        }
        while (tokenizer.tokenType == TokenType.KEYWORD && (
            tokenizer.keyword == Keyword.CONSTRUCTOR ||
            tokenizer.keyword == Keyword.FUNCTION ||
            tokenizer.keyword == Keyword.METHOD
        )) {
            compileSubroutineDec();
        }
        process("}");
        indent--;
        writeXMLTag("class", false);
    }

    private void compileClassVarDec() throws IOException, CompilationException {
        writeXMLTag("classVarDec", true);
        indent++;
        process(TokenType.KEYWORD);
        compileType();
        process(TokenType.IDENTIFIER);
        while (tokenizer.tokenType == TokenType.SYMBOL && tokenizer.symbol == ',') {
            process(",");
            process(TokenType.IDENTIFIER);
        }
        process(";");
        indent--;
        writeXMLTag("classVarDec", false);
    }

    private void compileSubroutineDec() throws IOException, CompilationException {
        tokenizer.advance();
    }

    private void compileType() throws IOException, CompilationException {
        if (tokenizer.tokenType == TokenType.KEYWORD) {
            if (
                tokenizer.keyword == Keyword.INT ||
                tokenizer.keyword == Keyword.CHAR ||
                tokenizer.keyword == Keyword.BOOLEAN
            ) {
                process(TokenType.KEYWORD);
            } else {
                throw new CompilationException("Expected int / char / boolean", tokenizer.getCurrentLine());
            }
        }
        else if (tokenizer.tokenType == TokenType.IDENTIFIER) {
            process(TokenType.IDENTIFIER);
        }
        else {
            throw new CompilationException("Expected type", tokenizer.getCurrentLine());
        }
    }

    private void process(TokenType type) throws IOException, CompilationException {
<<<<<<< HEAD
        if (tokenizer.tokenType != type) {
            throw new CompilationException(String.format("Expected %s, got %s (%s)", type.toString(), tokenizer.token, tokenizer.tokenType), tokenizer.getCurrentLine());
        }
=======
        if (tokenizer.tokenType != type)
            throw new CompilationException(String.format("Expected %s", type.toString()), tokenizer.getCurrentLine());
>>>>>>> 5db3d214786ff99d64e448756ccbbc99bb11d232
        writeXMLOneLiner(TYPE_LABELS.get(tokenizer.tokenType), tokenizer.token);
        tokenizer.advance();
    }
    private void process(String str) throws IOException, CompilationException {
<<<<<<< HEAD
        if (!str.equals(tokenizer.token)) {
            throw new CompilationException(String.format("Expected %s, got %s", str, tokenizer.token), tokenizer.getCurrentLine());
        }
        writeXMLOneLiner(TYPE_LABELS.get(tokenizer.tokenType), str);
        tokenizer.advance();
=======
        if (tokenizer.token != str)
            throw new CompilationException(String.format("Expected %s", str), tokenizer.getCurrentLine());
        writeXMLOneLiner(TYPE_LABELS.get(tokenizer.tokenType), str);
>>>>>>> 5db3d214786ff99d64e448756ccbbc99bb11d232
    }

    private void writeIndent() throws IOException {
        for (int i = 0; i < indent; i++) {
            writer.write("    ");
        }
    }

    private void writeXMLTag(String label, boolean open) throws IOException {
        writeIndent();
        writer.write(String.format("<%s%s>\n", (open) ? "" : "/", label));
    }

    private void writeXMLOneLiner(String label, String data) throws IOException {
        writeIndent();
        writer.write(String.format("<%s> %s </%s>\n", label, data, label));
    }
}
