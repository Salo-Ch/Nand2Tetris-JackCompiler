public class Token {
    TokenType type;
    String literal;
    Object value;

    public Token(TokenType type, String literal, Object value) {
        this.type = type;
        this.literal = literal;
        this.value = value;
    }
}
