/* *************************************************
 *  Purpose: Builds the Matches panel's rows from a
 *           Text mode or Folder mode match result,
 *           with the row text and location for each.
 ************************************************* */

package com.regez.regezapp.workspace.matches;

import com.regez.core.model.io.LineIndex;
import com.regez.core.model.matching.MatchInfo;
import com.regez.core.model.matching.MatchList;
import com.regez.core.model.matching.MatchRow;
import com.regez.core.model.matching.MatchServiceResult;
import com.regez.core.model.scanning.FileMatchResult;
import com.regez.core.model.scanning.FolderMatchResult;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * Turns match results into a MatchList. Pure logic with no JavaFX, so it
 * can run off the FX thread and be tested directly. At most MAX_ROWS rows
 * are listed across the whole result (WS-33); in Folder mode that cap is
 * shared by all files, not applied per file.
 */
public final class MatchListBuilder {

    /** Most rows listed; the same cap a single match result stores. */
    public static final int MAX_ROWS = MatchServiceResult.getMaxStoredMatches();

    /** Longest row text before it is cut short with an ellipsis. */
    static final int MAX_ROW_CHARS = 80;

    /** Longest tooltip text before it is cut short with an ellipsis. */
    static final int MAX_TOOLTIP_CHARS = 2000;

    static final String EMPTY_MATCH_TEXT = "(empty match)";
    static final String LINE_BREAK_SYMBOL = "⏎";
    static final String TAB_SYMBOL = "⇥";
    static final String ELLIPSIS = "…";

    private MatchListBuilder() {}

    /**
     * Rows for Text mode, located as "Line 2".
     *
     * @param result the match result; anything but a success gives an
     *               empty list
     * @param text   the text that was matched, for line numbers
     * @return the rows and total
     * @throws IllegalArgumentException if either argument is null
     */
    public static MatchList forText(MatchServiceResult result, String text) {
        if (result == null || text == null) {
            throw new IllegalArgumentException("Result and text must not be null");
        }
        if (!result.isSuccess()) {
            return MatchList.empty();
        }
        List<MatchInfo> matches = result.getMatches();
        if (matches.isEmpty()) {
            return new MatchList(List.of(), result.getTotalCount());
        }
        LineIndex lines = LineIndex.of(text);
        int count = Math.min(matches.size(), MAX_ROWS);
        List<MatchRow> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            MatchInfo match = matches.get(i);
            String location = "Line " + lines.lineOf(match.getStart());
            rows.add(row(null, i, match, location));
        }
        return new MatchList(rows, result.getTotalCount());
    }

    /**
     * Rows for Folder mode, located as "src/utils.js : 2", in the order
     * the files were scanned (the same order as the tree). Files that
     * could not be read or did not match cleanly add no rows.
     *
     * @param result the folder match result
     * @return the rows and the total across all files
     * @throws IllegalArgumentException if result is null
     */
    public static MatchList forFolder(FolderMatchResult result) {
        if (result == null) {
            throw new IllegalArgumentException("Result must not be null");
        }
        List<MatchRow> rows = new ArrayList<>();
        for (FileMatchResult file : result.getFileResults()) {
            if (rows.size() >= MAX_ROWS) {
                break;
            }
            if (file.isReadError() || !file.getMatchResult().isSuccess()) {
                continue;
            }
            String path = slashPath(file.getRelativePath());
            List<MatchInfo> matches = file.getMatchResult().getMatches();
            int count = Math.min(matches.size(), MAX_ROWS - rows.size());
            for (int i = 0; i < count; i++) {
                int line = file.getMatchLine(i);
                String location = line > 0 ? path + " : " + line : path;
                rows.add(row(file.getRelativePath(), i, matches.get(i), location));
            }
        }
        return new MatchList(rows, result.getTotalMatches());
    }

    /**
     * Row text: one line, with line breaks shown as ⏎ and tabs as ⇥, cut
     * at MAX_ROW_CHARS characters with an ellipsis.
     *
     * @param matched the matched text
     * @return the text to show in the row
     */
    public static String displayText(String matched) {
        if (matched.isEmpty()) {
            return EMPTY_MATCH_TEXT;
        }
        StringBuilder out = new StringBuilder(Math.min(matched.length(), MAX_ROW_CHARS) + 1);
        for (int i = 0; i < matched.length(); i++) {
            if (out.length() >= MAX_ROW_CHARS) {
                return cut(out, MAX_ROW_CHARS) + ELLIPSIS;
            }
            char ch = matched.charAt(i);
            if (ch == '\r' || ch == '\n') {
                if (ch == '\r' && i + 1 < matched.length() && matched.charAt(i + 1) == '\n') {
                    i++;
                }
                out.append(LINE_BREAK_SYMBOL);
            } else if (ch == '\t') {
                out.append(TAB_SYMBOL);
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }

    /**
     * Tooltip text: the matched text as is, line breaks included, cut at
     * MAX_TOOLTIP_CHARS characters with an ellipsis.
     *
     * @param matched the matched text
     * @return the text for the row's tooltip
     */
    public static String tooltipText(String matched) {
        if (matched.isEmpty()) {
            return EMPTY_MATCH_TEXT;
        }
        if (matched.length() <= MAX_TOOLTIP_CHARS) {
            return matched;
        }
        return cut(new StringBuilder(matched), MAX_TOOLTIP_CHARS) + ELLIPSIS;
    }

    /**
     * A path joined with "/" whatever the platform, as the spec shows it.
     *
     * @param path a relative path
     * @return e.g. "src/utils.js"
     */
    static String slashPath(Path path) {
        StringJoiner joined = new StringJoiner("/");
        for (Path part : path) {
            joined.add(part.toString());
        }
        return joined.toString();
    }

    private static MatchRow row(Path file, int index, MatchInfo match, String location) {
        String matched = match.getText();
        return new MatchRow(
                file, index, match.getStart(), match.getEnd(), displayText(matched), tooltipText(matched), location);
    }

    /**
     * The first limit chars, one fewer if that would split a surrogate
     * pair (an emoji, for example).
     */
    private static String cut(CharSequence text, int limit) {
        int end = Character.isHighSurrogate(text.charAt(limit - 1)) ? limit - 1 : limit;
        return text.subSequence(0, end).toString();
    }
}
