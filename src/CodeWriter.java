import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

public class CodeWriter {
    private final BufferedWriter writer;

    private String currentFileName = "";
    private String currentFunction = "";

    private int comparisonCounter = 0;
    private int returnCounter = 0;

    public CodeWriter(File outputFile) throws IOException {
        this.writer = new BufferedWriter(new FileWriter(outputFile));
    }

    public void setFileName(String fileName) {
        this.currentFileName = fileName;
        this.currentFunction = "";
    }

    public void writeInit() throws IOException {
        writeComment("bootstrap");
        writeLine("@256");
        writeLine("D=A");
        writeLine("@SP");
        writeLine("M=D");
        writeCall("Sys.init", 0);
    }

    public void writeArithmetic(String command) throws IOException {
        writeComment(command);

        switch (command) {
            case "add":
                writeBinaryOp("M=M+D");
                break;
            case "sub":
                writeBinaryOp("M=M-D");
                break;
            case "and":
                writeBinaryOp("M=M&D");
                break;
            case "or":
                writeBinaryOp("M=M|D");
                break;
            case "neg":
                writeUnaryOp("M=-M");
                break;
            case "not":
                writeUnaryOp("M=!M");
                break;
            case "eq":
                writeComparison("JEQ");
                break;
            case "gt":
                writeComparison("JGT");
                break;
            case "lt":
                writeComparison("JLT");
                break;
            default:
                throw new IllegalArgumentException("Unknown arithmetic command: " + command);
        }
    }

    public void writePushPop(CommandType commandType, String segment, int index) throws IOException {
        String cmd = (commandType == CommandType.C_PUSH ? "push" : "pop") + " " + segment + " " + index;
        writeComment(cmd);

        if (commandType == CommandType.C_PUSH) {
            writePush(segment, index);
        } else if (commandType == CommandType.C_POP) {
            writePop(segment, index);
        } else {
            throw new IllegalArgumentException("writePushPop only accepts C_PUSH or C_POP");
        }
    }

    public void writeLabel(String label) throws IOException {
        writeComment("label " + label);
        writeLine("(" + scopedLabel(label) + ")");
    }

    public void writeGoto(String label) throws IOException {
        writeComment("goto " + label);
        writeLine("@" + scopedLabel(label));
        writeLine("0;JMP");
    }

    public void writeIf(String label) throws IOException {
        writeComment("if-goto " + label);
        popToD();
        writeLine("@" + scopedLabel(label));
        writeLine("D;JNE");
    }

    public void writeFunction(String functionName, int numLocals) throws IOException {
        writeComment("function " + functionName + " " + numLocals);

        currentFunction = functionName;
        writeLine("(" + functionName + ")");

        for (int i = 0; i < numLocals; i++) {
            writeLine("@0");
            writeLine("D=A");
            pushD();
        }
    }

    public void writeCall(String functionName, int numArgs) throws IOException {
        writeComment("call " + functionName + " " + numArgs);

        String returnLabel = "RET$" + returnCounter++;
        int offset = numArgs + 5;

        // push return-address
        writeLine("@" + returnLabel);
        writeLine("D=A");
        pushD();

        // push LCL
        writeLine("@LCL");
        writeLine("D=M");
        pushD();

        // push ARG
        writeLine("@ARG");
        writeLine("D=M");
        pushD();

        // push THIS
        writeLine("@THIS");
        writeLine("D=M");
        pushD();

        // push THAT
        writeLine("@THAT");
        writeLine("D=M");
        pushD();

        // ARG = SP - numArgs - 5
        writeLine("@SP");
        writeLine("D=M");
        writeLine("@" + offset);
        writeLine("D=D-A");
        writeLine("@ARG");
        writeLine("M=D");

        // LCL = SP
        writeLine("@SP");
        writeLine("D=M");
        writeLine("@LCL");
        writeLine("M=D");

        // goto functionName
        writeLine("@" + functionName);
        writeLine("0;JMP");

        // (return-address)
        writeLine("(" + returnLabel + ")");
    }

    public void writeReturn() throws IOException {
        writeComment("return");

        // FRAME = LCL (R13)
        writeLine("@LCL");
        writeLine("D=M");
        writeLine("@R13");
        writeLine("M=D");

        // RET = *(FRAME - 5) (R14)
        writeLine("@5");
        writeLine("A=D-A");
        writeLine("D=M");
        writeLine("@R14");
        writeLine("M=D");

        // *ARG = pop()
        popToD();
        writeLine("@ARG");
        writeLine("A=M");
        writeLine("M=D");

        // SP = ARG + 1
        writeLine("@ARG");
        writeLine("D=M+1");
        writeLine("@SP");
        writeLine("M=D");

        // THAT = *(FRAME - 1)
        writeLine("@R13");
        writeLine("AM=M-1");
        writeLine("D=M");
        writeLine("@THAT");
        writeLine("M=D");

        // THIS = *(FRAME - 2)
        writeLine("@R13");
        writeLine("AM=M-1");
        writeLine("D=M");
        writeLine("@THIS");
        writeLine("M=D");

        // ARG = *(FRAME - 3)
        writeLine("@R13");
        writeLine("AM=M-1");
        writeLine("D=M");
        writeLine("@ARG");
        writeLine("M=D");

        // LCL = *(FRAME - 4)
        writeLine("@R13");
        writeLine("AM=M-1");
        writeLine("D=M");
        writeLine("@LCL");
        writeLine("M=D");

        // goto RET
        writeLine("@R14");
        writeLine("A=M");
        writeLine("0;JMP");
    }

    public void close() throws IOException {
        writer.close();
    }

    // ----------------- Internal helpers -----------------

    private void writePush(String segment, int index) throws IOException {
        switch (segment) {
            case "constant":
                writeLine("@" + index);
                writeLine("D=A");
                pushD();
                break;

            case "local":
            case "argument":
            case "this":
            case "that":
                writeLine("@" + index);
                writeLine("D=A");
                writeLine("@" + segmentBase(segment));
                writeLine("A=M");
                writeLine("A=D+A");
                writeLine("D=M");
                pushD();
                break;

            case "temp":
                if (index < 0 || index > 7) {
                    throw new IllegalArgumentException("temp index must be 0..7");
                }
                writeLine("@R" + (5 + index));
                writeLine("D=M");
                pushD();
                break;

            case "pointer":
                if (index == 0) {
                    writeLine("@THIS");
                } else if (index == 1) {
                    writeLine("@THAT");
                } else {
                    throw new IllegalArgumentException("pointer index must be 0 or 1");
                }
                writeLine("D=M");
                pushD();
                break;

            case "static":
                writeLine("@" + currentFileName + "." + index);
                writeLine("D=M");
                pushD();
                break;

            default:
                throw new IllegalArgumentException("Unknown push segment: " + segment);
        }
    }

    private void writePop(String segment, int index) throws IOException {
        switch (segment) {
            case "local":
            case "argument":
            case "this":
            case "that":
                writeLine("@" + index);
                writeLine("D=A");
                writeLine("@" + segmentBase(segment));
                writeLine("D=D+M");
                writeLine("@R13");
                writeLine("M=D");

                popToD();

                writeLine("@R13");
                writeLine("A=M");
                writeLine("M=D");
                break;

            case "temp":
                if (index < 0 || index > 7) {
                    throw new IllegalArgumentException("temp index must be 0..7");
                }
                popToD();
                writeLine("@R" + (5 + index));
                writeLine("M=D");
                break;

            case "pointer":
                popToD();
                if (index == 0) {
                    writeLine("@THIS");
                } else if (index == 1) {
                    writeLine("@THAT");
                } else {
                    throw new IllegalArgumentException("pointer index must be 0 or 1");
                }
                writeLine("M=D");
                break;

            case "static":
                popToD();
                writeLine("@" + currentFileName + "." + index);
                writeLine("M=D");
                break;

            case "constant":
                throw new IllegalArgumentException("Cannot pop to constant segment");

            default:
                throw new IllegalArgumentException("Unknown pop segment: " + segment);
        }
    }

    private void writeBinaryOp(String operation) throws IOException {
        writeLine("@SP");
        writeLine("AM=M-1");
        writeLine("D=M");
        writeLine("A=A-1");
        writeLine(operation);
    }

    private void writeUnaryOp(String operation) throws IOException {
        writeLine("@SP");
        writeLine("A=M-1");
        writeLine(operation);
    }

    private void writeComparison(String jumpCommand) throws IOException {
        String trueLabel = "CMP_TRUE$" + comparisonCounter;
        String endLabel = "CMP_END$" + comparisonCounter;
        comparisonCounter++;

        writeLine("@SP");
        writeLine("AM=M-1");
        writeLine("D=M");
        writeLine("A=A-1");
        writeLine("D=M-D");
        writeLine("@" + trueLabel);
        writeLine("D;" + jumpCommand);

        writeLine("@SP");
        writeLine("A=M-1");
        writeLine("M=0");
        writeLine("@" + endLabel);
        writeLine("0;JMP");

        writeLine("(" + trueLabel + ")");
        writeLine("@SP");
        writeLine("A=M-1");
        writeLine("M=-1");

        writeLine("(" + endLabel + ")");
    }

    private void popToD() throws IOException {
        writeLine("@SP");
        writeLine("AM=M-1");
        writeLine("D=M");
    }

    private void pushD() throws IOException {
        writeLine("@SP");
        writeLine("A=M");
        writeLine("M=D");
        writeLine("@SP");
        writeLine("M=M+1");
    }

    private String segmentBase(String segment) {
        switch (segment) {
            case "local":
                return "LCL";
            case "argument":
                return "ARG";
            case "this":
                return "THIS";
            case "that":
                return "THAT";
            default:
                throw new IllegalArgumentException("Unknown segment: " + segment);
        }
    }

    private String scopedLabel(String label) {
        if (currentFunction == null || currentFunction.isEmpty()) {
            return label;
        }
        return currentFunction + "$" + label;
    }

    private void writeComment(String text) throws IOException {
        writer.write("// " + text);
        writer.newLine();
    }

    private void writeLine(String line) throws IOException {
        writer.write(line);
        writer.newLine();
    }
}