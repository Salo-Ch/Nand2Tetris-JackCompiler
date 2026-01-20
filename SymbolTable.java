import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class SymbolTable {
    private List<SymbolTableEntry> classLevelTable;
    private List<SymbolTableEntry> methodLevelTable;

    private HashMap<VarKind, Integer> indices;

    public SymbolTable() {
        classLevelTable = new ArrayList<>();
        methodLevelTable = new ArrayList<>();
        indices = new HashMap<>();
        indices.put(VarKind.FIELD, 0);
        indices.put(VarKind.STATIC, 0);
        indices.put(VarKind.LOCAL, 0);
        indices.put(VarKind.ARGUMENT, 0);
    }

    public void addEntry(VarKind kind, String type, String name) {
        List<SymbolTableEntry> table;
        if (kind == VarKind.FIELD || kind == VarKind.STATIC)
            table = classLevelTable;
        else
            table = methodLevelTable;

        int index = indices.get(kind);
        indices.put(kind, index+1);
        table.add(new SymbolTableEntry(kind, type, name, index));
        // System.out.println(this.toString());
    }

    public SymbolTableEntry getEntry(String name) throws CompilationException {
        for(SymbolTableEntry entry: methodLevelTable) {
            if(entry.name.equals(name)) {
                // System.out.println(entry.toString());
                return entry;
            }
        }
        for(SymbolTableEntry entry: classLevelTable) {
            if(entry.name.equals(name)) {
                // System.out.println(entry.toString());
                return entry;
            }
        }
        throw new CompilationException(String.format("Variable %s not declared", name));
    }

    public int getFieldCount() {
        int fieldCount = 0;
        for (var entry : classLevelTable) {
            if (entry.kind == VarKind.FIELD)
                fieldCount++;
        }
        return fieldCount;
    }

    public void createMethodTable() {
        indices.put(VarKind.ARGUMENT,0);
        indices.put(VarKind.LOCAL,0);
        methodLevelTable.clear();
    }

    @Override
    public String toString() {
        String s = "Class level table:\n";
        for (SymbolTableEntry entry: classLevelTable) {
            s += "  " + entry.toString() + '\n';
        }
        s += "Method level table:\n";
        for (SymbolTableEntry entry: methodLevelTable) {
            s += "  " + entry.toString() + '\n';
        }
        return s;
    }
}
