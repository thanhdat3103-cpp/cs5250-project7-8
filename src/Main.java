import java.io.File;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) {
        if (args.length < 1 || args.length > 2) {
            printUsageAndExit();
        }

        String inputPath = args[0];
        boolean forceBootstrap = false;

        if (args.length == 2) {
            if ("--bootstrap".equals(args[1])) {
                forceBootstrap = true;
            } else {
                printUsageAndExit();
            }
        }

        File input = new File(inputPath);

        try {
            if (input.isFile() && input.getName().endsWith(".vm")) {
                translateSingleFile(input, forceBootstrap);
            } else if (input.isDirectory()) {
                translateDirectory(input, forceBootstrap);
            } else {
                throw new IllegalArgumentException("Input must be a .vm file or a directory.");
            }

            System.out.println("Translation completed successfully.");
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void translateSingleFile(File vmFile, boolean forceBootstrap) throws Exception {
        String outputPath = vmFile.getAbsolutePath().replaceAll("\\.vm$", ".asm");
        CodeWriter codeWriter = new CodeWriter(new File(outputPath));

        if (forceBootstrap) {
            codeWriter.writeInit();
        }

        processFile(vmFile, codeWriter);
        codeWriter.close();
    }

    private static void translateDirectory(File dir, boolean forceBootstrap) throws Exception {
        File[] vmFiles = dir.listFiles((d, name) -> name.endsWith(".vm"));
        if (vmFiles == null || vmFiles.length == 0) {
            throw new IllegalArgumentException("No .vm files found in directory: " + dir.getAbsolutePath());
        }

        Arrays.sort(vmFiles, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        File outputFile = new File(dir, dir.getName() + ".asm");
        CodeWriter codeWriter = new CodeWriter(outputFile);

        boolean hasSysVm = Arrays.stream(vmFiles)
                .anyMatch(f -> f.getName().equalsIgnoreCase("Sys.vm"));

        if (forceBootstrap || hasSysVm) {
            codeWriter.writeInit();
        }

        for (File vmFile : vmFiles) {
            processFile(vmFile, codeWriter);
        }

        codeWriter.close();
    }

    private static void processFile(File vmFile, CodeWriter codeWriter) throws Exception {
        String fileName = vmFile.getName();
        fileName = fileName.substring(0, fileName.lastIndexOf('.'));

        codeWriter.setFileName(fileName);

        Parser parser = new Parser(vmFile);

        while (parser.hasMoreCommands()) {
            parser.advance();

            CommandType type = parser.commandType();
            switch (type) {
                case C_ARITHMETIC:
                    codeWriter.writeArithmetic(parser.arg1());
                    break;

                case C_PUSH:
                case C_POP:
                    codeWriter.writePushPop(type, parser.arg1(), parser.arg2());
                    break;

                case C_LABEL:
                    codeWriter.writeLabel(parser.arg1());
                    break;

                case C_GOTO:
                    codeWriter.writeGoto(parser.arg1());
                    break;

                case C_IF:
                    codeWriter.writeIf(parser.arg1());
                    break;

                case C_FUNCTION:
                    codeWriter.writeFunction(parser.arg1(), parser.arg2());
                    break;

                case C_CALL:
                    codeWriter.writeCall(parser.arg1(), parser.arg2());
                    break;

                case C_RETURN:
                    codeWriter.writeReturn();
                    break;

                default:
                    throw new IllegalStateException("Unexpected command type: " + type);
            }
        }
    }

    private static void printUsageAndExit() {
        System.err.println("Usage:");
        System.err.println("  java Main <input.vm>");
        System.err.println("  java Main <directory>");
        System.err.println("  java Main <input.vm | directory> --bootstrap");
        System.exit(1);
    }
}