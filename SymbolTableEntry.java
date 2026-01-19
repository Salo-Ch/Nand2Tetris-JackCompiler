public class SymbolTableEntry {
    VarKind kind;
    String type;
    String name;
    int index;

    public SymbolTableEntry(VarKind kind, String type, String name, int index) {
        this.kind = kind;
        this.type = type;
        this.name = name;
        this.index = index;
    }

    @Override
    public String toString() {
        return kind.toString() + " " + type + " " + name + " " + Integer.toString(index);
    }
}
