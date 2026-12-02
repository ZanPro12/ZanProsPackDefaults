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
        String newLine = key + " = " + to;
        if (!Files.exists(tomlFile)) {
            Files.createDirectories(tomlFile.toAbsolutePath().getParent());
            TextFileEdits.FileText.create(newLine).write(tomlFile);
            return TextFileEdits.Result.CREATED;
        } else {
            TextFileEdits.FileText text = TextFileEdits.FileText.read(tomlFile);
            Pattern pattern = booleanLine(key);

            for (int i = 0; i < text.lines.size(); i++) {
                String line = text.lines.get(i);
                if (line.trim().startsWith("[")) {
                    break;
                }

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

            text.lines.add(0, newLine);
            text.write(tomlFile);
            return TextFileEdits.Result.ADDED;
        }
    }

    private static final class FileText {
        final List<String> lines;
        final String lineEnding;
        final boolean endsWithNewline;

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
