import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;

public class CompilationEngine {
    private BufferedWriter writer;
    private JackTokenizer tokenizer;
    private SymbolTable symbolTable;

    private String className;
    
    private int indent = 0;
    
    private static final Map<TokenType, String> TYPE_LABELS = Map.of(
        TokenType.KEYWORD, "keyword",
        TokenType.SYMBOL, "symbol",
        TokenType.IDENTIFIER, "identifier",
        TokenType.INT_CONST, "integerConstant",
        TokenType.STRING_CONST, "stringConstant"
    );

    private static final Map<VarKind, String> VAR_TO_SEGMENT = Map.of(
        VarKind.ARGUMENT, "argument",
        VarKind.FIELD, "this",
        VarKind.LOCAL, "local",
        VarKind.STATIC, "static"
    );

    private static final Map<Character, String> OP_TO_VMFUNC = Map.of(
        '+', "add",
        '-', "sub",
        '*', "Math.multiply",
        '/', "Math.divide",
        '&', "and",
        '|', "or",
        '<', "lt",
        '>', "gt",
        '=', "eq"
    );
    
    public CompilationEngine(BufferedWriter writer, JackTokenizer tokenizer) {
        this.writer = writer;
        this.tokenizer = tokenizer;
    }    
    
    public void compileClass(String className) throws IOException, CompilationException {
        this.className = className;
        this.symbolTable = new SymbolTable();
        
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
    }    
    
    private void compileClassVarDec() throws IOException, CompilationException {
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
    }    
    
    private void compileSubroutineDec() throws IOException, CompilationException {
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
        process(Keyword.RETURN);
        if (!tokenIsChar(';')) {
            compileExpression();
        }    
        process(';');
    }    

    private void compileExpression() throws IOException, CompilationException {
        compileTerm();
        while (tokenValue() instanceof Character symbol && OP_TO_VMFUNC.containsKey(symbol)) {
            process(TokenType.SYMBOL);
            compileTerm();
            writeLine(OP_TO_VMFUNC.get(symbol));
        }
    }    

    private void compileTerm() throws IOException, CompilationException {
        if (tokenizer.tokenType == TokenType.INT_CONST) {
            String literal = process(TokenType.INT_CONST).literal;
            writeLine("push constant " + literal);
        }
        else if (tokenizer.tokenType == TokenType.STRING_CONST) {
            process(tokenizer.tokenType);
        }
        else if (tokenValue() instanceof Keyword keyword && (
            keyword == Keyword.TRUE ||    
            keyword == Keyword.FALSE ||
            keyword == Keyword.NULL ||
            keyword == Keyword.THIS
        )) {
            process(tokenizer.tokenType);
            switch (keyword) {
                case Keyword.TRUE:
                    writeLine("push constant 1");
                    writeLine("neg");
                    break;
                case Keyword.FALSE, Keyword.NULL:
                    writeLine("push constant 0");
                case Keyword.THIS:
                    writeLine("push pointer 0");
                default:
                    break;
            }
        }
        else if (tokenIsChar('(')) {
            process('(');
            compileExpression();
            process(')');
        }
        else if (tokenValue() instanceof Character symbol && (
            symbol == '~' || symbol == '-'
        )) {
            process(tokenizer.tokenType);
            if (symbol == '~')
                writeLine("not");
            else
                writeLine("neg");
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
                writeLine("push " + getVarReference(entry));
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

    private String getVarReference(SymbolTableEntry entry) {
        return VAR_TO_SEGMENT.get(entry.kind) + " " + Integer.toString(entry.index);
    }

    private Token process(TokenType type) throws IOException, CompilationException {
        Token token = tokenizer.getToken();
        if (token.type != type) {
            throw new CompilationException(String.format("Expected %s, got %s (%s)", type.toString(), token.literal, token.type));
        }
        tokenizer.advance();
        return token;
    }
    private <T> Token process(T value) throws IOException, CompilationException {
        Token token = tokenizer.getToken();
        if (!token.value.equals(value)) {
            throw new CompilationException(String.format("Expected %s, got %s", value.toString(), token.literal));
        }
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

    private void writeLine(String line) throws IOException {
        writeLine(line, true);
    }
    private void writeLine(String line, boolean indent) throws IOException {
        if (indent)
            writer.write('\t' + line + '\n');
        else
            writer.write(line + '\n');
    }
}
