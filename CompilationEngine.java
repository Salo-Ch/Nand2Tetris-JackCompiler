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
        while (tokenizer.token.equals(",")) {
            process(",");
            process(TokenType.IDENTIFIER);
        }    
        process(";");
        indent--;
        writeXMLTag("classVarDec", false);
    }    
    
    private void compileSubroutineDec() throws IOException, CompilationException {
        writeXMLTag("subroutineDec", true);
        indent++;
        process(TokenType.KEYWORD);
        try {
            process("void");
        } catch (CompilationException ce) {
            compileType();
        }
        process(TokenType.IDENTIFIER);
        process("(");
        compileParameterList();
        process(")");
        compileSubroutineBody();
        indent--;
        writeXMLTag("subroutineDec", false);
    }

    private void compileParameterList() throws IOException, CompilationException {
        boolean empty = false;
        writeXMLTag("parameterList", true);
        indent++;
        try {
            compileType();
        } catch (CompilationException ce) {
            empty = true;
        }
        if (!empty) {
            process(TokenType.IDENTIFIER);
            while (tokenizer.token.equals(",")) {
                process(",");
                compileType();
                process(TokenType.IDENTIFIER);
            }
        }
        indent--;
        writeXMLTag("parameterList", false);
    }    

    private void compileSubroutineBody() throws IOException, CompilationException {
        writeXMLTag("subroutineBody", true);
        indent++;
        process("{");
        while (tokenizer.token.equals("var")) {
            compileVarDec();
        }
        compileStatements();
        process("}");
        indent--;
        writeXMLTag("subroutineBody", false);
    }

    private void compileVarDec() throws IOException, CompilationException {
        writeXMLTag("varDec", true);
        indent++;
        process("var");
        compileType();
        process(TokenType.IDENTIFIER);
        while (tokenizer.token.equals(",")) {
            process(",");
            process(TokenType.IDENTIFIER);
        }
        process(";");
        indent--;
        writeXMLTag("varDec", false);
    }

    private void compileStatements() throws IOException, CompilationException {
        writeXMLTag("statements", true);
        indent++;
        while (tokenizer.tokenType == TokenType.KEYWORD) {
            if (tokenizer.keyword == Keyword.LET)
                compileLet();
            else if (tokenizer.keyword == Keyword.IF)
                compileIf();
            else if (tokenizer.keyword == Keyword.WHILE)
                compileWhile();
            else if (tokenizer.keyword == Keyword.DO)
                compileDo();
            else if (tokenizer.keyword == Keyword.RETURN)
                compileReturn();
            else
                break;
        }
        indent--;
        writeXMLTag("statements", false);
    }

    private void compileLet() throws IOException, CompilationException {
        writeXMLTag("letStatement", true);
        indent++;
        process("let");
        process(TokenType.IDENTIFIER);
        if (tokenizer.token.equals("[")) {
            process("[");
            compileExpression();
            process("]");
        }    
        process("=");
        compileExpression();
        process(";");
        indent--;
        writeXMLTag("letStatement", false);
    }    

    private void compileIf() throws IOException, CompilationException {
        writeXMLTag("ifStatement", true);
        indent++;
        process("if");
        process("(");
        compileExpression();
        process(")");
        process("{");
        compileStatements();
        process("}");
        if (tokenizer.token.equals("else")) {
            process("else");
            process("{");
            compileStatements();
            process("}");
        }    
        indent--;
        writeXMLTag("ifStatement", false);
    }    

    private void compileWhile() throws IOException, CompilationException {
        writeXMLTag("whileStatement", true);
        indent++;
        process("while");
        process("(");
        compileExpression();
        process(")");
        process("{");
        compileStatements();
        process("}");
        indent--;
        writeXMLTag("whileStatement", false);
    }    

    private void compileDo() throws IOException, CompilationException {
        writeXMLTag("doStatement", true);
        indent++;
        process("do");
        compileSubroutineCall();
        process(";");
        indent--;
        writeXMLTag("doStatement", false);
    }    

    private void compileReturn() throws IOException, CompilationException {
        writeXMLTag("returnStatement", true);
        indent++;
        process("return");
        if (!tokenizer.token.equals(";")) {
            compileExpression();
        }    
        process(";");
        indent--;
        writeXMLTag("returnStatement", false);
    }    

    private void compileExpression() throws IOException, CompilationException {
        writeXMLTag("expression", true);
        indent++;
        compileTerm();
        while (tokenizer.tokenType == TokenType.SYMBOL && (
            tokenizer.symbol == '+' || tokenizer.symbol == '-' ||
            tokenizer.symbol == '*' || tokenizer.symbol == '/' ||
            tokenizer.symbol == '&' || tokenizer.symbol == '|' ||
            tokenizer.symbol == '<' || tokenizer.symbol == '>' ||
            tokenizer.symbol == '='
        )) {
            process(TokenType.SYMBOL);
            compileTerm();
        }
        indent--;
        writeXMLTag("expression", false);
    }    

    private void compileTerm() throws IOException, CompilationException {
        writeXMLTag("term", true);
        indent++;
        if (
            tokenizer.tokenType == TokenType.INT_CONST ||
            tokenizer.tokenType == TokenType.STRING_CONST || (
            tokenizer.tokenType == TokenType.KEYWORD && (
                tokenizer.keyword == Keyword.TRUE ||    
                tokenizer.keyword == Keyword.FALSE ||
                tokenizer.keyword == Keyword.NULL ||
                tokenizer.keyword == Keyword.THIS
        ))) {
            process(tokenizer.tokenType);
        }
        else if (tokenizer.token.equals("(")) {
            process("(");
            compileExpression();
            process(")");
        }
        else if (tokenizer.tokenType == TokenType.SYMBOL && (
            tokenizer.symbol == '~' || tokenizer.symbol == '-'
        )) {
            process(TokenType.SYMBOL);
            compileTerm();
        }
        else if (tokenizer.tokenType == TokenType.IDENTIFIER) {
            try {
                //This takes care of the first Identifier
                compileSubroutineCall();
            } catch (CompilationException e) {}    
            if (tokenizer.token.equals("[")) {
                process("[");
                compileExpression();
                process("]");
            }
        }

        indent--;
        writeXMLTag("term", false);
    }

    private int compileExpressionList() throws IOException, CompilationException {
        writeXMLTag("expressionList", true);
        indent++;
        int expCount = 1;
        if (tokenizer.token.equals(")")) {
            indent--;
            writeXMLTag("expressionList", false);
            return 0;
        }
        compileExpression();
        while (tokenizer.token.equals(",")) {
            process(",");
            compileExpression();
            expCount++;
        }
        indent--;
        writeXMLTag("expressionList", false);
        return expCount;
    }
    
    private void compileSubroutineCall() throws IOException, CompilationException {
        process(TokenType.IDENTIFIER);
        if (tokenizer.token.equals(".")) {
            process(".");
            process(TokenType.IDENTIFIER);
        }
        process("(");
        compileExpressionList();
        process(")");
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
                throw new CompilationException("Expected type");
            }
        }
        else if (tokenizer.tokenType == TokenType.IDENTIFIER) {
            process(TokenType.IDENTIFIER);
        }
        else {
            throw new CompilationException("Expected type");
        }
    }

<<<<<<< HEAD
    private <T> Token<T> process(TokenType type) throws IOException, CompilationException {
        Token token = tokenizer.getToken();
        if (token.type != type) {
            throw new CompilationException(String.format("Expected %s, got %s (%s)", type.toString(), token.literal, token.type));
=======
    private void process(TokenType type) throws IOException, CompilationException {
        if (tokenizer.tokenType != type) {
            throw new CompilationException(String.format("Expected %s, got %s (%s)", type.toString(), tokenizer.token, tokenizer.tokenType));
>>>>>>> 50c08db (Moved line count to CompilationException class)
        }
        writeXMLOneLiner(TYPE_LABELS.get(token.type), token.literal);
        tokenizer.advance();
        return token;
    }
<<<<<<< HEAD
    private <T> Token<T> process(T val) throws IOException, CompilationException {
        Token token = tokenizer.getToken();
        if (!token.value.equals(val)) {
            throw new CompilationException(String.format("Expected %s, got %s", val.toString(), token.literal));
=======
    private void process(String str) throws IOException, CompilationException {
        if (!str.equals(tokenizer.token)) {
            System.err.println(tokenizer.token);
            throw new CompilationException(String.format("Expected %s, got %s", str, tokenizer.token));
>>>>>>> 50c08db (Moved line count to CompilationException class)
        }
        writeXMLOneLiner(TYPE_LABELS.get(token.type), val.toString());
        tokenizer.advance();
        return token;
    }

    private void writeIndent() throws IOException {
        for (int i = 0; i < indent; i++) {
            writer.write("  ");
        }
    }

    private void writeXMLTag(String label, boolean open) throws IOException {
        writeIndent();
        writer.write(String.format("<%s%s>\n", (open) ? "" : "/", label));
    }

    private void writeXMLOneLiner(String label, String data) throws IOException {
        writeIndent();
        data = data.replace("&", "&amp;");
        data = data.replace("<", "&lt;");
        data = data.replace(">", "&gt;");
        data = data.replace("\"", "&quot;");
        writer.write(String.format("<%s> %s </%s>\n", label, data, label));
    }
}
