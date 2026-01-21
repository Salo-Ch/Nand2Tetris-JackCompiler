import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Map;

public class CompilationEngine {
    private BufferedWriter writer;
    private JackTokenizer tokenizer;
    private SymbolTable symbolTable;

    private String className;
    
    private int ifLblCount = -1;
    private int whileLblCount = -1;

    private Deque<Token> tokenDeque;

    private static final Map<VarKind, String> VAR_TO_SEGMENT = Map.of(
        VarKind.ARGUMENT, "argument",
        VarKind.FIELD, "this",
        VarKind.LOCAL, "local",
        VarKind.STATIC, "static"
    );

    private static final Map<Character, String> OP_TO_VMFUNC = Map.of(
        '+', "add",
        '-', "sub",
        '*', "call Math.multiply 2",
        '/', "call Math.divide 2",
        '&', "and",
        '|', "or",
        '<', "lt",
        '>', "gt",
        '=', "eq"
    );
    
    public CompilationEngine(BufferedWriter writer, JackTokenizer tokenizer) {
        this.writer = writer;
        this.tokenizer = tokenizer;
        this.tokenDeque = new ArrayDeque<>();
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
        symbolTable.createMethodTable();
        //Parsing "kind" (METHOD / FUNCTION / CONSTRUCTOR)
        Keyword subrType;
        if (tokenType() == TokenType.KEYWORD && (
            tokenValue() == Keyword.CONSTRUCTOR ||
            tokenValue() == Keyword.FUNCTION ||
            tokenValue() == Keyword.METHOD
        )) {
            subrType = (Keyword)process(TokenType.KEYWORD).value;
        }
        else {
            throw new CompilationException(String.format("Expected constructor / function / method, got %s", peekToken().literal));
        }

        if (subrType == Keyword.METHOD) {
            symbolTable.addEntry(VarKind.ARGUMENT, className, "this");
        }

        //Parsing actual type
        try {
            process(Keyword.VOID);
        } catch (CompilationException ce) {
            compileType();
        }
        //Parsing name and parameters
        String name = (String)process(TokenType.IDENTIFIER).value;
        process('(');
        compileParameterList();
        process(')');
        //Compiling body        
        process('{');

        //Parsing arguments
        int numVars = 0;
        while (tokenValue() == Keyword.VAR) {
            numVars += compileVarDec();
        }

        //Compiling subroutine declaration
        writeLine(String.format("function %s.%s %d", className, name, numVars), false);

        if (subrType == Keyword.CONSTRUCTOR) {
            writeLine("push constant " + Integer.toString(symbolTable.getFieldCount()));
            writeLine("call Memory.alloc 1");
            writeLine("pop pointer 0");
        }
        else if (subrType == Keyword.METHOD) {
            writeLine("push argument 0");
            writeLine("pop pointer 0");
        }

        //Compiling the rest of the subroutine body
        compileStatements();
        process('}');
    }

    private void compileParameterList() throws IOException, CompilationException {
        ArrayList<String> types = new ArrayList<>();
        try {
            types.add(compileType().literal);
        } catch (CompilationException ce) {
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
    }

    private int compileVarDec() throws IOException, CompilationException {
        int varsDeclared = 1;
        process(Keyword.VAR);
        Token type = compileType();
        ArrayList<Token> identifiers = new ArrayList<>();
        identifiers.add(process(TokenType.IDENTIFIER));
        while (tokenIsChar(',')) {
            process(',');
            identifiers.add(process(TokenType.IDENTIFIER));
            varsDeclared++;
        }
        process(';');

        for (Token identifier: identifiers) {
            symbolTable.addEntry(VarKind.LOCAL, type.literal, (String)identifier.value);
        }
        return varsDeclared;
    }

    private void compileStatements() throws IOException, CompilationException {
        while (tokenType() == TokenType.KEYWORD) {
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
    }

    private void compileLet() throws IOException, CompilationException {
        process(Keyword.LET);
        Token identifier = process(TokenType.IDENTIFIER);
        SymbolTableEntry entry = symbolTable.getEntry((String)identifier.value);
        boolean targetIsArray = false;
        if (tokenIsChar('[')) {
            targetIsArray = true;
            process('[');
            compileExpression();
            process(']');
            
            writeLine("push " + getVarReference(entry));
            writeLine("add");
        }    
        process('=');
        compileExpression();
        process(';');

        if (targetIsArray) {
            writeLine("pop temp 0");
            writeLine("pop pointer 1");
            writeLine("push temp 0");
            writeLine("pop that 0");
            return;
        }

        writeLine("pop " + getVarReference(entry));
    }    

    private void compileIf() throws IOException, CompilationException {
        process(Keyword.IF);
        process('(');
        compileExpression();
        process(')');

        int labelIndex = ++ifLblCount;
        writeLine(String.format("if-goto IF_TRUE%d", labelIndex));
        writeLine(String.format("goto IF_FALSE%d", labelIndex));
        writeLine(String.format("label IF_TRUE%d", labelIndex), false);

        process('{');
        compileStatements();
        process('}');
        writeLine(String.format("goto IF_END%d", labelIndex));
        writeLine(String.format("label IF_FALSE%d", labelIndex), false);

        if (tokenValue() == Keyword.ELSE) {
            process(Keyword.ELSE);
            process('{');
            compileStatements();
            process('}');
        }
        writeLine(String.format("label IF_END%d", labelIndex), false);
    }    

    private void compileWhile() throws IOException, CompilationException {
        int labelIndex = ++whileLblCount;
        writeLine(String.format("label WHILE_EXP%s", labelIndex), false);
        process(Keyword.WHILE);
        process('(');
        compileExpression();
        process(')');

        writeLine("not");
        writeLine(String.format("if-goto WHILE_END%s", labelIndex));

        process('{');
        compileStatements();
        process('}');

        writeLine(String.format("goto WHILE_EXP%s", labelIndex));
        writeLine(String.format("label WHILE_END%s", labelIndex), false);
    }    

    private void compileDo() throws IOException, CompilationException {
        process(Keyword.DO);
        compileSubroutineCall();
        process(';');

        writeLine("pop temp 0");
    }    

    private void compileReturn() throws IOException, CompilationException {
        process(Keyword.RETURN);
        if (!tokenIsChar(';'))
            compileExpression();
        else
            writeLine("push constant 0");
        process(';');

        writeLine("return");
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
        if (tokenType() == TokenType.INT_CONST) {
            String literal = process(TokenType.INT_CONST).literal;
            writeLine("push constant " + literal);
        }
        else if (tokenType() == TokenType.STRING_CONST) {
            String value = (String)process(tokenType()).value; // (^_^ )
            int length = value.length();
            writeLine("push constant " + Integer.toString(length));
            writeLine("call String.new 1");
            for (int i = 0; i < length; i++) {
                writeLine("push constant " + Integer.toString((int)value.charAt(i)));
                writeLine("call String.appendChar 2");
            }
        }
        else if (tokenValue() instanceof Keyword keyword && (
            keyword == Keyword.TRUE ||    
            keyword == Keyword.FALSE ||
            keyword == Keyword.NULL ||
            keyword == Keyword.THIS
        )) {
            process(keyword);
            switch (keyword) {
                case Keyword.TRUE:
                    writeLine("push constant 0");
                    writeLine("not");
                    break;
                case Keyword.FALSE, Keyword.NULL:
                    writeLine("push constant 0");
                    break; //Missing this break took away over an hour of my life. Never. Assume. Anything.
                case Keyword.THIS:
                    writeLine("push pointer 0");
                    break;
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
            process(symbol);
            compileTerm();
            if (symbol == '~')
                writeLine("not");
            else
                writeLine("neg");
        }
        else if (tokenType() == TokenType.IDENTIFIER) {
            boolean isVar;
            SymbolTableEntry entry = null;
            try {
                entry = symbolTable.getEntry((String)tokenValue());
                isVar = true;
            }
            catch (CompilationException ce) {
                isVar = false;
            }
            
            //This little section of code is the entire reason why
            //tokens pass through a queue.
            Token identifier = process(TokenType.IDENTIFIER);
            Object nextValue = tokenValue();
            if (valueIsChar(nextValue, '.') || valueIsChar(nextValue, '(')) {
                enqueueToken(identifier);
                compileSubroutineCall();
            }  
            else if (isVar) {
                writeLine("push " + getVarReference(entry));
            }
            
            if (tokenIsChar('[')) {
                process('[');
                compileExpression();
                process(']');
                writeLine("add");

                writeLine("pop pointer 1");
                writeLine("push that 0");
            }
        }
    }

    private int compileExpressionList() throws IOException, CompilationException {
        int expCount = 1;
        if (tokenIsChar(')')) {
            return 0;
        }
        compileExpression();
        while (tokenIsChar(',')) {
            process(',');
            compileExpression();
            expCount++;
        }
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

        String subName;
        int argCount = 1; //If it's method or constructor, it has to pass 'this'
        if (isVar) {
            subName = entry.type;
            writeLine("push " + getVarReference(entry));
        }
        else {
            //It's a class or subroutine
            subName = (String)identifier.value;
        }

        if (tokenIsChar('.')) {
            process('.');
            String id2 = (String)process(TokenType.IDENTIFIER).value;
            subName += '.' + id2;
            //If it passed 2 identifiers and is not a var,
            // it's a class and therefore a function
            if (!isVar)
                argCount--;
        }
        else {
            subName = className + '.' + subName;
            writeLine("push pointer 0");
        }

        process('(');
        argCount += compileExpressionList();
        process(')');

        writeLine("call " + subName + " " + argCount);
    }

    private Token compileType() throws IOException, CompilationException {
        Token token = peekToken();
        if (tokenValue() instanceof Keyword keyword && (
            keyword == Keyword.INT ||
            keyword == Keyword.CHAR ||
            keyword == Keyword.BOOLEAN
        )) {
            process(TokenType.KEYWORD);
        }
        else if (tokenType() == TokenType.IDENTIFIER) {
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
    
    private Token peekToken() {
        Token token = tokenDeque.peek();
        if (token == null) {
            token = tokenizer.getToken();
        }
        return token;
    }

    private Token pollToken() throws IOException, CompilationException {
        Token token = tokenDeque.poll();
        if (token == null) {
            token = tokenizer.getToken();
            tokenizer.advance();
        }
        return token;
    }
    
    private void enqueueToken(Token token) {
        tokenDeque.add(token);
    }

    private Token process(TokenType type) throws IOException, CompilationException {
        Token token = pollToken();
        if (token.type != type) {
            enqueueToken(token);
            throw new CompilationException(String.format("Expected %s, got %s (%s)", type.toString(), token.literal, token.type));
        }
        return token;
    }
    private <T> Token process(T value) throws IOException, CompilationException {
        Token token = pollToken();
        if (!token.value.equals(value)) {
            enqueueToken(token);
            throw new CompilationException(String.format("Expected %s, got %s", value.toString(), token.literal));
        }
        return token;
    }

    private boolean tokenIsChar(char c) {
        return tokenValue() instanceof Character tc && tc == c;
    }

    private boolean valueIsChar(Object value, char c) {
        return value instanceof Character tc && tc == c;
    }

    private TokenType tokenType() {
        return peekToken().type;
    }

    private Object tokenValue() {
        return peekToken().value;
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
