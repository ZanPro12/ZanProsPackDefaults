package com.zanpro.packdefaults;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextFileEdits {
    private TextFileEdits() {
    }

    public static TextFileEdits.Result migrateOptionsKey(Path optionsTxt, String keyMapping, String fromKey, String toKey) throws IOException {
        if (!Files.isRegularFile(optionsTxt)) {
            return TextFileEdits.Result.NO_FILE;
        } else {
            TextFileEdits.FileText text = TextFileEdits.FileText.read(optionsTxt);
            String prefix = "key_" + keyMapping + ":";

            for (int i = 0; i < text.lines.size(); i++) {
                String line = text.lines.get(i);
                if (line.startsWith(prefix)) {
                    String value = line.substring(prefix.length()).trim();
                    if (!value.equals(fromKey)) {
                        return TextFileEdits.Result.LEFT_ALONE;
                    }

                    text.lines.set(i, prefix + toKey);
                    text.write(optionsTxt);
                    return TextFileEdits.Result.CHANGED;
                }
            }

            return TextFileEdits.Result.NOT_PRESENT;
        }
    }

    private static Pattern booleanLine(String key) {
        return Pattern.compile("^(\\s*" + Pattern.quote(key) + "\\s*=\\s*)(true|false)(\\s*(#.*)?)$");
    }

    public static TextFileEdits.Result setTopLevelBoolean(Path tomlFile, String key, boolean from, boolean to) throws IOException {
        return setBoolean(tomlFile, null, key, from, to);
    }

    /**
     * Changes {@code key = from} to {@code key = to} once, either among the top-level keys
     * ({@code section} null) or inside one TOML table such as {@code [level]}.
     * Keys with the same name in any other table, including sub-tables like {@code [level.bar_colors]},
     * are never touched. A value that isn't {@code from} is left alone. A missing key is added to its
     * table, a missing table is appended to the file, and a missing file is created.
     */
    public static TextFileEdits.Result setBoolean(Path tomlFile, String section, String key, boolean from, boolean to) throws IOException {
        String newLine = key + " = " + to;
        if (!Files.exists(tomlFile)) {
            Files.createDirectories(tomlFile.toAbsolutePath().getParent());
            TextFileEdits.FileText created = TextFileEdits.FileText.create(section == null ? newLine : "[" + section + "]");
            if (section != null) {
                created.lines.add(newLine);
            }

            created.write(tomlFile);
            return TextFileEdits.Result.CREATED;
        }

        TextFileEdits.FileText text = TextFileEdits.FileText.read(tomlFile);
        Pattern pattern = booleanLine(key);
        boolean inTable = section == null;
        // Where a missing key gets inserted: the first line of our table (0 = top of file), or -1 if the table is missing.
        int insertAt = section == null ? 0 : -1;

        for (int i = 0; i < text.lines.size(); i++) {
            String line = text.lines.get(i);
            if (line.trim().startsWith("[")) {
                if (inTable) {
                    break;
                }

                if (section.equals(tableName(line))) {
                    inTable = true;
                    insertAt = i + 1;
                }

                continue;
            }

            if (inTable) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.matches()) {
                    boolean current = Boolean.parseBoolean(matcher.group(2));
                    if (current != from) {
                        return TextFileEdits.Result.LEFT_ALONE;
                    }

                    text.lines.set(i, matcher.group(1) + to + matcher.group(3));
                    text.write(tomlFile);
                    return TextFileEdits.Result.CHANGED;
                }
            }
        }

        if (insertAt >= 0) {
            text.lines.add(insertAt, newLine);
        } else {
            if (!text.lines.isEmpty() && !text.lines.get(text.lines.size() - 1).isBlank()) {
                text.lines.add("");
            }

            text.lines.add("[" + section + "]");
            text.lines.add(newLine);
            text.endsWithNewline = true;
        }

        text.write(tomlFile);
        return TextFileEdits.Result.ADDED;
    }

    /** "level" for a header line like "[level]" or "  [ level ]  # comment"; null if the line is not a single-bracket table header. */
    private static String tableName(String line) {
        String trimmed = line.trim();
        int comment = trimmed.indexOf('#');
        if (comment >= 0) {
            trimmed = trimmed.substring(0, comment).trim();
        }

        if (trimmed.startsWith("[[") || !trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return null;
        }

        return trimmed.substring(1, trimmed.length() - 1).trim();
    }

    private static final class FileText {
        final List<String> lines;
        final String lineEnding;
        boolean endsWithNewline;

        private FileText(List<String> lines, String lineEnding, boolean endsWithNewline) {
            this.lines = lines;
            this.lineEnding = lineEnding;
            this.endsWithNewline = endsWithNewline;
        }

        static TextFileEdits.FileText create(String line) {
            List<String> lines = new ArrayList<>();
            lines.add(line);
            return new TextFileEdits.FileText(lines, System.lineSeparator(), true);
        }

        static TextFileEdits.FileText read(Path file) throws IOException {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String lineEnding = content.contains("\r\n") ? "\r\n" : "\n";
            boolean endsWithNewline = content.endsWith("\n");
            String body = endsWithNewline ? content.substring(0, content.length() - (content.endsWith("\r\n") ? 2 : 1)) : content;
            List<String> lines = new ArrayList<>(body.isEmpty() ? List.of() : List.of(body.split("\r?\n", -1)));
            return new TextFileEdits.FileText(lines, lineEnding, endsWithNewline);
        }

        void write(Path file) throws IOException {
            String content = String.join(this.lineEnding, this.lines) + (this.endsWithNewline ? this.lineEnding : "");
            Path temp = file.resolveSibling(file.getFileName() + ".zanpro-tmp");
            Files.writeString(temp, content, StandardCharsets.UTF_8);

            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    public static enum Result {
        CHANGED,
        CREATED,
        ADDED,
        LEFT_ALONE,
        NO_FILE,
        NOT_PRESENT;
    }
}
