package com.neoshell.shell;

import com.neoshell.shell.FileException.Problem;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/** A tree of folders and files that lives only in memory. Nothing here touches the real disk. */
public class VirtualFileSystem {

    public static final class Node {
        private String name;
        private Node parent;
        private String content = "";
        private LocalDateTime modified = LocalDateTime.now();
        private final Map<String, Node> children; // null for files

        private Node(String name, Map<String, Node> children) {
            this.name = name;
            this.children = children;
        }

        public String name() {
            return name;
        }

        public boolean isFolder() {
            return children != null;
        }

        public Collection<Node> children() {
            return children.values();
        }

        public LocalDateTime modified() {
            return modified;
        }

        public int size() {
            return content.getBytes(StandardCharsets.UTF_8).length;
        }
    }

    /** Where a new file or folder will go. */
    private record Place(Node folder, String name) {}

    private final OSType os;
    private final Node root;
    private final Node home;
    private Node current;

    public VirtualFileSystem(OSType os) {
        this.os = os;
        root = newFolder("");

        switch (os) {
            case WINDOWS -> {
                addFolder(root, "Program Files");
                Node system = addFolder(addFolder(root, "Windows"), "System32");
                addFile(system, "notepad.exe", "");
                home = addFolder(addFolder(root, "Users"), "Student");
            }
            case MAC -> {
                addFolder(root, "Applications");
                addSystemFiles();
                home = addFolder(addFolder(root, "Users"), "student");
            }
            default -> {
                addSystemFiles();
                home = addFolder(addFolder(root, "home"), "student");
            }
        }

        addFolder(home, "Desktop");
        addFolder(home, "Documents");
        addFolder(home, "Downloads");
        addFile(home, "notes.txt", "Remember to study OS concepts!\n");
        addFile(home, "readme.txt", "Welcome to NeoShell!\nThis is a safe terminal simulator.\n");
        current = home;
    }

    private void addSystemFiles() {
        Node etc = addFolder(root, "etc");
        addFile(etc, "hosts", "127.0.0.1   localhost\n");
        addFile(etc, "version", "NeoShell OS 1.0\n");
    }

    // Finding things

    public Node current() {
        return current;
    }

    /** Finds a file or folder from a relative or full path. */
    public Node find(String path) {
        String clean = normalize(path);
        Node node = clean.startsWith("/") ? root : current;

        for (String part : clean.split("/")) {
            if (part.isEmpty() || part.equals(".")) continue;
            if (!node.isFolder()) throw new FileException(Problem.NOT_A_FOLDER);
            if (part.equals("..")) {
                node = node.parent == null ? node : node.parent;
                continue;
            }
            node = node.children.get(part);
            if (node == null) throw new FileException(Problem.NOT_FOUND);
        }
        return node;
    }

    public Node findFolder(String path) {
        Node node = find(path);
        if (!node.isFolder()) throw new FileException(Problem.NOT_A_FOLDER);
        return node;
    }

    public boolean exists(String path) {
        try {
            find(path);
            return true;
        } catch (FileException e) {
            return false;
        }
    }

    // Changing things

    public void changeFolder(String path) {
        current = findFolder(path);
    }

    public void makeFolder(String path) {
        if (exists(path)) throw new FileException(Problem.ALREADY_EXISTS);
        Place place = placeFor(path);
        addFolder(place.folder, place.name);
    }

    /** Also makes the missing folders on the way, like mkdir -p. */
    public void makeFolders(String path) {
        String clean = normalize(path);
        String done = clean.startsWith("/") ? "/" : "";
        for (String part : clean.split("/")) {
            if (part.isEmpty()) continue;
            done += part + "/";
            if (!exists(done)) makeFolder(done);
            else findFolder(done);
        }
    }

    public String read(String path) {
        return readable(path).content;
    }

    public void write(String path, String content) {
        Node file = fileAt(path);
        file.content = content;
        file.modified = LocalDateTime.now();
    }

    public void append(String path, String content) {
        write(path, fileAt(path).content + content);
    }

    /** Makes an empty file, or only updates the time if it is already there. */
    public void touch(String path) {
        if (exists(path)) find(path).modified = LocalDateTime.now();
        else fileAt(path);
    }

    public void remove(String path) {
        Node node = find(path);
        if (isInside(current, node)) throw new FileException(Problem.IN_USE);
        node.parent.children.remove(node.name);
    }

    public void copy(String from, String to) {
        Node source = find(from);
        Place place = destination(source, to);
        copyInto(source, place.folder, place.name);
    }

    public void move(String from, String to) {
        Node source = find(from);
        if (isInside(current, source)) throw new FileException(Problem.IN_USE);
        // On Windows and macOS, "mv notes.txt Notes.txt" only changes the letters.
        boolean onlyLetters = exists(to) && find(to) == source && !source.name.equals(lastPart(to));
        Place place = onlyLetters ? new Place(source.parent, lastPart(to)) : destination(source, to);

        source.parent.children.remove(source.name);
        source.name = place.name;
        attach(place.folder, source);
    }

    // Paths

    public String currentPath() {
        return pathOf(current);
    }

    public String homePath() {
        return pathOf(home);
    }

    /** The full path, written the way the chosen system writes it. */
    public String pathOf(Node node) {
        StringBuilder path = new StringBuilder();
        for (Node n = node; n.parent != null; n = n.parent) path.insert(0, separator() + n.name);
        String text = path.isEmpty() ? separator() : path.toString();
        return os == OSType.WINDOWS ? "C:" + text : text;
    }

    public String separator() {
        return os == OSType.WINDOWS ? "\\" : "/";
    }

    // Helpers

    private String normalize(String path) {
        if (os != OSType.WINDOWS) return path;
        String clean = path.replace('\\', '/');
        return clean.regionMatches(true, 0, "C:", 0, 2) ? clean.substring(2) : clean;
    }

    private String lastPart(String path) {
        String clean = normalize(path).replaceAll("/+$", "");
        return clean.substring(clean.lastIndexOf('/') + 1);
    }

    private Place placeFor(String path) {
        String clean = normalize(path).replaceAll("/+$", "");
        String name = lastPart(path);
        boolean badName = name.isEmpty() || os == OSType.WINDOWS && name.matches(".*[<>:\"|?*].*");
        if (badName) throw new FileException(Problem.BAD_NAME);

        String folder = clean.substring(0, clean.length() - name.length());
        return new Place(folder.isEmpty() ? current : findFolder(folder), name);
    }

    /** Works out where a copied or moved item goes: inside a folder, or to a new name. */
    private Place destination(Node source, String to) {
        Node target = exists(to) ? find(to) : null;
        Place place;
        if (target != null && target.isFolder()) place = new Place(target, source.name);
        else if (target != null) place = new Place(target.parent, target.name);
        else place = placeFor(to);

        Node old = place.folder.children.get(place.name);
        if (old == source) throw new FileException(Problem.SAME_FILE);
        if (isInside(place.folder, source)) throw new FileException(Problem.INTO_ITSELF);
        if (old != null && old.isFolder()) throw new FileException(Problem.ALREADY_EXISTS);
        if (old != null && source.isFolder()) throw new FileException(Problem.NOT_A_FOLDER);
        return place;
    }

    private void copyInto(Node source, Node folder, String name) {
        if (!source.isFolder()) {
            folder.children.remove(name);
            addFile(folder, name, source.content);
            return;
        }
        Node copy = addFolder(folder, name);
        for (Node child : source.children()) copyInto(child, copy, child.name);
    }

    private Node readable(String path) {
        Node node = find(path);
        if (node.isFolder()) throw new FileException(Problem.IS_A_FOLDER);
        return node;
    }

    private Node fileAt(String path) {
        if (exists(path)) return readable(path);
        Place place = placeFor(path);
        return addFile(place.folder, place.name, "");
    }

    private boolean isInside(Node node, Node folder) {
        for (Node n = node; n != null; n = n.parent) if (n == folder) return true;
        return false;
    }

    private Node newFolder(String name) {
        // Windows and macOS treat "Notes" and "notes" as the same name. Linux does not.
        return new Node(name, os == OSType.LINUX ? new TreeMap<>() : new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
    }

    private Node addFolder(Node parent, String name) {
        return attach(parent, newFolder(name));
    }

    private Node addFile(Node parent, String name, String content) {
        Node file = new Node(name, null);
        file.content = content;
        return attach(parent, file);
    }

    private Node attach(Node parent, Node child) {
        child.parent = parent;
        parent.children.put(child.name, child);
        parent.modified = LocalDateTime.now();
        return child;
    }
}
