import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class SymbolTable {
    List<SymbolTableEntry> classLevelTable;
    List<SymbolTableEntry> methodLevelTable;

    HashMap<VarKind, Integer> indices;

    public SymbolTable() {
        classLevelTable = new ArrayList<>();
        methodLevelTable = new ArrayList<>();
        indices = new HashMap<>();
        indices.put(VarKind.ARGUMENT, 0);
        indices.put(VarKind.FIELD, 0);
        indices.put(VarKind.LOCAL, 0);
        indices.put(VarKind.STATIC, 0);
    }

    public void addEntry(VarKind kind, String type, String name) {
        List<SymbolTableEntry> table = getTable(kind);
        int index = indices.get(kind);
        indices.put(kind, index+1);
        table.add(new SymbolTableEntry(kind, type, name, index));
    }

    public SymbolTableEntry getVariable(String name) throws CompilationException {
        for(SymbolTableEntry entry: methodLevelTable) {
            if(entry.name == name)
                return entry;
        }
        for(SymbolTableEntry entry: classLevelTable) {
            if(entry.name == name)
                return entry;
        }
        throw new CompilationException(String.format("Variable %s not declared", name), 10); //TODO change that
    }

    private List<SymbolTableEntry> getTable(VarKind kind) {
        if (kind == VarKind.FIELD || kind == VarKind.FIELD)
            return classLevelTable;
        else
            return methodLevelTable;
    }
}
