public class Token<T> {
    TokenType type;
    String literal;
    T value;

    public Token(TokenType type, String literal, T value) {
        this.type = type;
        this.literal = literal;
        this.value = value;
    }
}
