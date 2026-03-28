import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

public class Parser {
    private final List<String> commands = new ArrayList<>();
    private int currentIndex = -1;
    private String currentCommand = null;

    public Parser(File inputFile) throws IOException {
        List<String> lines = Files.readAllLines(inputFile.toPath());

        for (String line : lines) {
            String cleaned = cleanLine(line);
            if (!cleaned.isEmpty()) {
                commands.add(cleaned);
            }
        }
    }

    private String cleanLine(String line) {
        int commentIndex = line.indexOf("//");
        if (commentIndex != -1) {
            line = line.substring(0, commentIndex);
        }
        return line.trim();
    }

    public boolean hasMoreCommands() {
        return currentIndex + 1 < commands.size();
    }

    public void advance() {
        if (!hasMoreCommands()) {
            throw new NoSuchElementException("No more commands.");
        }
        currentIndex++;
        currentCommand = commands.get(currentIndex);
    }

    public CommandType commandType() {
        ensureCurrentCommand();

        String firstToken = currentCommand.split("\\s+")[0];

        switch (firstToken) {
            case "push":
                return CommandType.C_PUSH;
            case "pop":
                return CommandType.C_POP;
            case "label":
                return CommandType.C_LABEL;
            case "goto":
                return CommandType.C_GOTO;
            case "if-goto":
                return CommandType.C_IF;
            case "function":
                return CommandType.C_FUNCTION;
            case "call":
                return CommandType.C_CALL;
            case "return":
                return CommandType.C_RETURN;
            default:
                return CommandType.C_ARITHMETIC;
        }
    }

    public String arg1() {
        ensureCurrentCommand();

        CommandType type = commandType();
        String[] parts = currentCommand.split("\\s+");

        if (type == CommandType.C_RETURN) {
            throw new IllegalStateException("C_RETURN has no arg1.");
        }

        if (type == CommandType.C_ARITHMETIC) {
            return parts[0];
        }

        return parts[1];
    }

    public int arg2() {
        ensureCurrentCommand();

        CommandType type = commandType();
        if (!(type == CommandType.C_PUSH ||
              type == CommandType.C_POP ||
              type == CommandType.C_FUNCTION ||
              type == CommandType.C_CALL)) {
            throw new IllegalStateException("This command has no arg2.");
        }

        String[] parts = currentCommand.split("\\s+");
        return Integer.parseInt(parts[2]);
    }

    private void ensureCurrentCommand() {
        if (currentCommand == null) {
            throw new IllegalStateException("No current command. Call advance() first.");
        }
    }
}