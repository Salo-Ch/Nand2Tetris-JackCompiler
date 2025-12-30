import java.io.File;

public class Main {
    public static void main(String[] args) {
        System.out.println("Hello World!");
        File file = new File(args[0]);
        System.out.println(file.isFile());
        System.out.println(file.isDirectory());
        System.out.println(file.getName());
    }   
}