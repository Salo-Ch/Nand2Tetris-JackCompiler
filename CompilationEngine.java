import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;

public class CompilationEngine {
    private BufferedWriter writer;
    private JackTokenizer tokenizer;
    private SymbolTable symbolTable;
    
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
        this.symbolTable = new SymbolTable();
    }    

    public void compileClass() throws IOException, CompilationException {
        writeXMLTag("class", true);
        indent++;
        process(Keyword.CLASS);
        process(TokenType.IDENTIFIER);
        process('{');

        while (tokenValue() instanceof Keyword keyword && (
            keyword == Keyword.FIELD ||
            keyword == Keyword.STATIC
        )) {
            compileClassVarDec();
        }
        while (tokenValue() instanceof Keyword keyword && (
            keyword == Keyword.CONSTRUCTOR ||
            keyword == Keyword.FUNCTION ||
            keyword == Keyword.METHOD
        )) {
            compileSubroutineDec();
        }    
        process('}');
        indent--;
        writeXMLTag("class", false);
    }    
    
    private void compileClassVarDec() throws IOException, CompilationException {
        writeXMLTag("classVarDec", true);
        indent++;
        Token kindToken = process(TokenType.KEYWORD);
        VarKind kind;
        if (kindToken.value == Keyword.FIELD)
            kind = VarKind.FIELD;
        else if (kindToken.value == Keyword.STATIC)
            kind = VarKind.STATIC;
        else
            throw new CompilationException(String.format("%s not valid variable kind (expected field or static)", kindToken.literal));

        Token type = compileType();
        ArrayList<Token> identifiers = new ArrayList<>();
        identifiers.add(process(TokenType.IDENTIFIER));

        while (tokenIsChar(',')) {
            process(',');
            identifiers.add(process(TokenType.IDENTIFIER));
        }
        process(';');

        for (Token token: identifiers) {
            symbolTable.addEntry(kind, type.literal, (String)token.value);
        }

        indent--;
        writeXMLTag("classVarDec", false);
    }    
    
    private void compileSubroutineDec() throws IOException, CompilationException {
        writeXMLTag("subroutineDec", true);
        indent++;

        symbolTable.clearMethodLevelTable();
        
        if (tokenizer.tokenType == TokenType.KEYWORD && (
            tokenValue() == Keyword.CONSTRUCTOR ||
            tokenValue() == Keyword.FUNCTION ||
            tokenValue() == Keyword.METHOD
        )) {
            process(TokenType.KEYWORD);
        } else {
            throw new CompilationException(String.format("Expected constructor / function / method, got %s", tokenizer.getToken().literal));
        }

        try {
            process(Keyword.VOID);
        } catch (CompilationException ce) {
            compileType();
        }
        process(TokenType.IDENTIFIER);
        process('(');
        compileParameterList();
        process(')');
        compileSubroutineBody();
        indent--;
        writeXMLTag("subroutineDec", false);
    }

    private void compileParameterList() throws IOException, CompilationException {
        writeXMLTag("parameterList", true);
        indent++;
        ArrayList<String> types = new ArrayList<>();
        try {
            types.add(compileType().literal);
        } catch (CompilationException ce) {
            indent--;
            writeXMLTag("parameterList", false);
            return;
        }
        //I'm using two lists instead of something like a map
        // to make sure the var order is preserved
        ArrayList<Token> identifiers = new ArrayList<>();
        identifiers.add(process(TokenType.IDENTIFIER));
        while (tokenIsChar(',')) {
            process(',');
            types.add(compileType().literal);
            identifiers.add(process(TokenType.IDENTIFIER));
        }
        for (int i = 0; i < identifiers.size(); i++) {
            symbolTable.addEntry(VarKind.ARGUMENT, types.get(i), (String)identifiers.get(i).value);
        }
        indent--;
        writeXMLTag("parameterList", false);
    }    

    private void compileSubroutineBody() throws IOException, CompilationException {
        writeXMLTag("subroutineBody", true);
        indent++;
        process('{');
        while (tokenValue() == Keyword.VAR) {
            compileVarDec();
        }
        compileStatements();
        process('}');
        indent--;
        writeXMLTag("subroutineBody", false);
    }

    private void compileVarDec() throws IOException, CompilationException {
        writeXMLTag("varDec", true);
        indent++;
        process(Keyword.VAR);
        Token type = compileType();
        ArrayList<Token> identifiers = new ArrayList<>();
        identifiers.add(process(TokenType.IDENTIFIER));
        while (tokenIsChar(',')) {
            process(',');
            identifiers.add(process(TokenType.IDENTIFIER));
        }
        process(';');

        for (Token identifier: identifiers) {
            symbolTable.addEntry(VarKind.LOCAL, type.literal, (String)identifier.value);
        }

        indent--;
        writeXMLTag("varDec", false);
    }

    private void compileStatements() throws IOException, CompilationException {
        writeXMLTag("statements", true);
        indent++;
        while (tokenizer.tokenType == TokenType.KEYWORD) {
            Keyword keyword = (Keyword)tokenValue();
            if (keyword == Keyword.LET)
                compileLet();
            else if (keyword == Keyword.IF)
                compileIf();
            else if (keyword == Keyword.WHILE)
                compileWhile();
            else if (keyword == Keyword.DO)
                compileDo();
            else if (keyword == Keyword.RETURN)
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
        process(Keyword.LET);
        Token identifier = process(TokenType.IDENTIFIER);
        SymbolTableEntry entry = symbolTable.getEntry((String)identifier.value);
        if (tokenIsChar('[')) {
            process('[');
            compileExpression();
            process(']');
        }    
        process('=');
        compileExpression();
        process(';');
        indent--;
        writeXMLTag("letStatement", false);
    }    

    private void compileIf() throws IOException, CompilationException {
        writeXMLTag("ifStatement", true);
        indent++;
        process(Keyword.IF);
        process('(');
        compileExpression();
        process(')');
        process('{');
        compileStatements();
        process('}');
        if (tokenValue() == Keyword.ELSE) {
            process(Keyword.ELSE);
            process('{');
            compileStatements();
            process('}');
        }    
        indent--;
        writeXMLTag("ifStatement", false);
    }    

    private void compileWhile() throws IOException, CompilationException {
        writeXMLTag("whileStatement", true);
        indent++;
        process(Keyword.WHILE);
        process('(');
        compileExpression();
        process(')');
        process('{');
        compileStatements();
        process('}');
        indent--;
        writeXMLTag("whileStatement", false);
    }    

    private void compileDo() throws IOException, CompilationException {
        writeXMLTag("doStatement", true);
        indent++;
        process(Keyword.DO);
        compileSubroutineCall();
        process(';');
        indent--;
        writeXMLTag("doStatement", false);
    }    

    private void compileReturn() throws IOException, CompilationException {
        writeXMLTag("returnStatement", true);
        indent++;
        process(Keyword.RETURN);
        if (!tokenIsChar(';')) {
            compileExpression();
        }    
        process(';');
        indent--;
        writeXMLTag("returnStatement", false);
    }    

    private void compileExpression() throws IOException, CompilationException {
        writeXMLTag("expression", true);
        indent++;
        compileTerm();
        while (tokenValue() instanceof Character symbol && (
            symbol == '+' || symbol == '-' ||
            symbol == '*' || symbol == '/' ||
            symbol == '&' || symbol == '|' ||
            symbol == '<' || symbol == '>' ||
            symbol == '='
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
            tokenValue() instanceof Keyword keyword && ( //Looks inconsistent here, but it's easy shorthand
                keyword == Keyword.TRUE ||    
                keyword == Keyword.FALSE ||
                keyword == Keyword.NULL ||
                keyword == Keyword.THIS
        ))) {
            process(tokenizer.tokenType);
        }
        else if (tokenIsChar('(')) {
            process('(');
            compileExpression();
            process(')');
        }
        else if (tokenValue() instanceof Character symbol && (
            symbol == '~' || symbol == '-'
        )) {
            process(TokenType.SYMBOL);
            compileTerm();
        }
        else if (tokenizer.tokenType == TokenType.IDENTIFIER) {
            boolean isVar;
            SymbolTableEntry entry = null;
            try {
                entry = symbolTable.getEntry((String)tokenValue());
                isVar = true;
            }
            catch (CompilationException ce) {
                isVar = false;
            }
            
            if (isVar) {
                //Do stuff with the entry here
                process(TokenType.IDENTIFIER);
            } else {
                compileSubroutineCall();
            }
            
            if (tokenIsChar('[')) {
                process('[');
                compileExpression();
                process(']');
            }
        }

        indent--;
        writeXMLTag("term", false);
    }

    private int compileExpressionList() throws IOException, CompilationException {
        writeXMLTag("expressionList", true);
        indent++;
        int expCount = 1;
        if (tokenIsChar(')')) {
            indent--;
            writeXMLTag("expressionList", false);
            return 0;
        }
        compileExpression();
        while (tokenIsChar(',')) {
            process(',');
            compileExpression();
            expCount++;
        }
        indent--;
        writeXMLTag("expressionList", false);
        return expCount;
    }
    
    private void compileSubroutineCall() throws IOException, CompilationException {
        Token identifier = process(TokenType.IDENTIFIER);
        SymbolTableEntry entry = null;
        boolean isVar;
        try {
            entry = symbolTable.getEntry((String)identifier.value);
            isVar = true;
        } catch (CompilationException ce) {
            isVar = false;
        }

        if (isVar) {
            //Do stuff with the entry here
        } else {
            //It's a class or subroutine
        }

        if (tokenIsChar('.')) {
            process('.');
            process(TokenType.IDENTIFIER);
        }
        process('(');
        compileExpressionList();
        process(')');
    }

    private Token compileType() throws IOException, CompilationException {
        Token token = tokenizer.getToken();
        if (tokenValue() instanceof Keyword keyword && (
            keyword == Keyword.INT ||
            keyword == Keyword.CHAR ||
            keyword == Keyword.BOOLEAN
        )) {
            process(TokenType.KEYWORD);
        }
        else if (tokenizer.tokenType == TokenType.IDENTIFIER) {
            process(TokenType.IDENTIFIER);
        }
        else {
            throw new CompilationException("Expected type");
        }
        return token;
    }

    private Token process(TokenType type) throws IOException, CompilationException {
        Token token = tokenizer.getToken();
        if (token.type != type) {
            throw new CompilationException(String.format("Expected %s, got %s (%s)", type.toString(), token.literal, token.type));
        }
        writeXMLOneLiner(TYPE_LABELS.get(token.type), token.literal);
        tokenizer.advance();
        return token;
    }
    private <T> Token process(T value) throws IOException, CompilationException {
        Token token = tokenizer.getToken();
        if (!token.value.equals(value)) {
            throw new CompilationException(String.format("Expected %s, got %s", value.toString(), token.literal));
        }
        writeXMLOneLiner(TYPE_LABELS.get(token.type), value.toString());
        tokenizer.advance();
        return token;
    }

    private boolean tokenIsChar(char c) {
        return tokenValue() instanceof Character tc && tc == c;
    }

    private Object tokenValue() {
        return tokenizer.getToken().value;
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
