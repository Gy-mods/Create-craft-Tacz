package com.createcrafttacz.config;

import com.createcrafttacz.CreateCraftTacz;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * A text file that the player and the mod write together. Each time the recipes load the mod reads it, then writes it
 * again: the player's part stays as it is, and the notes after a double # are brought up to date.
 */
final class ConfigFile {
    static final String PROBLEM = "PROBLEM: ";

    private final Path path;
    private final String name;
    private final int noteColumn;
    private final ConfigProblems problems;
    private final List<String> newLines = new ArrayList<>();
    private List<String> oldLines = List.of();
    private boolean readable = true;

    /**
     * @param name       where the file is, for example {@code allrecipes/tacz.toml}
     * @param noteColumn where the notes behind the lines start, so that they are all below each other
     */
    ConfigFile(Path folder, String name, int noteColumn, ConfigProblems problems) {
        this.path = folder.resolve(name);
        this.name = name;
        this.noteColumn = noteColumn;
        this.problems = problems;
        if (Files.exists(path)) {
            try {
                oldLines = decode(Files.readAllBytes(path)).lines().toList();
            } catch (IOException e) {
                readable = false;
                problems.add(name, "cannot be read, so its settings do not work at the moment (" + e + ")");
            }
        }
    }

    /** Old text editors do not always save UTF-8. Then the special letters in comments may be wrong, but nothing is lost. */
    private static String decode(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            return new String(bytes, StandardCharsets.ISO_8859_1);
        }
    }

    /** What was in the file. The lines that belong to the mod are left out, because they are written anew every time. */
    List<ConfigLine> read() {
        return oldLines.stream().filter(line -> !line.stripLeading().startsWith("##")).map(ConfigLine::parse).toList();
    }

    void addLine(String own) {
        newLines.add(own);
    }

    void addNote(String note) {
        newLines.add(("## " + note).stripTrailing());
    }

    /** @param note what the mod has to say about this line, or an empty text */
    void addLine(String own, String note) {
        newLines.add(note.isEmpty() ? own : own + " ".repeat(Math.max(2, noteColumn - own.length())) + "## " + note);
    }

    /** A name that TOML only allows in quotes gets them. */
    static String quoted(String name) {
        return name.matches("[A-Za-z0-9_-]+") ? name : '"' + name + '"';
    }

    /** Explains a mistake right where it is, and tells the player about it. */
    void addProblem(String own, String problem) {
        addLine(own, PROBLEM + problem);
        problems.add(name + ", line " + newLines.size(), problem);
    }

    /** Saves the new version, unless it is the same as before or the old one could not be read. */
    void save() {
        if (!readable || newLines.equals(oldLines)) {
            return;
        }
        Path unfinished = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.createDirectories(path.getParent());
            Files.write(unfinished, newLines, StandardCharsets.UTF_8);
            try {
                Files.move(unfinished, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(unfinished, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            CreateCraftTacz.LOGGER.error("Cannot save {}", path, e);
        }
    }
}
