package com.neoshell.shell;

/** Something went wrong in the virtual file system. Each shell has its own words for the problem. */
public class FileException extends RuntimeException {

    public enum Problem {
        NOT_FOUND("No such file or directory", "The system cannot find the file specified."),
        NOT_A_FOLDER("Not a directory", "The directory name is invalid."),
        IS_A_FOLDER("Is a directory", "Access is denied. This is a folder."),
        ALREADY_EXISTS("File exists", "A subdirectory or file already exists."),
        NOT_EMPTY("Directory not empty", "The directory is not empty."),
        BAD_NAME("Invalid argument", "The filename, directory name, or volume label syntax is incorrect."),
        SAME_FILE("Source and destination are the same", "The file cannot be copied onto itself."),
        INTO_ITSELF("Cannot put a directory inside itself", "Cannot put a folder inside itself."),
        IN_USE("Resource busy, you are inside this directory",
                "The process cannot access the file because it is being used by another process.");

        private final String unix;
        private final String windows;

        Problem(String unix, String windows) {
            this.unix = unix;
            this.windows = windows;
        }

        public String message(OSType os) {
            return os == OSType.WINDOWS ? windows : unix;
        }
    }

    public final Problem problem;

    public FileException(Problem problem) {
        super(problem.name());
        this.problem = problem;
    }
}
