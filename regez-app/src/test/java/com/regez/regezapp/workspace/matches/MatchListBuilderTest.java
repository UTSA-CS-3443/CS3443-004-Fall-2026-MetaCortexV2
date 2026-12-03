/* *************************************************
 *  Purpose: Tests the Matches panel rows built for
 *           Text and Folder mode, the shared 10,000
 *           row cap, and the row and tooltip text.
 ************************************************* */

package com.regez.regezapp.workspace.matches;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.matching.MatchInfo;
import com.regez.core.model.matching.MatchList;
import com.regez.core.model.matching.MatchRow;
import com.regez.core.model.matching.MatchServiceResult;
import com.regez.core.model.scanning.FileMatchResult;
import com.regez.core.model.scanning.FolderMatchResult;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatchListBuilderTest {

    /** count one-char matches "a" at offsets 0, 2, 4, ... */
    private static List<MatchInfo> matches(int count) {
        List<MatchInfo> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(new MatchInfo(i * 2, i * 2 + 1, "a"));
        }
        return list;
    }

    private static FileMatchResult file(String path, int count, long total) {
        int[] lines = new int[count];
        Arrays.fill(lines, 1);
        return new FileMatchResult(Path.of(path), MatchServiceResult.success(matches(count), total), lines);
    }

    // ---- Text mode ----

    @Test
    void textRowsAreLocatedByLine() {
        String text = "cat\ndog\ncat";
        MatchServiceResult result =
                MatchServiceResult.success(List.of(new MatchInfo(0, 3, "cat"), new MatchInfo(8, 11, "cat")), 2);

        MatchList list = MatchListBuilder.forText(result, text);

        assertEquals(2, list.size());
        assertEquals(2, list.getTotalCount());
        MatchRow second = list.getRows().get(1);
        assertEquals("Line 3", second.location());
        assertEquals("cat", second.text());
        assertEquals(1, second.matchIndex());
        assertEquals(8, second.start());
        assertEquals(11, second.end());
        assertNull(second.file());
    }

    @Test
    void textResultThatIsNotASuccessGivesAnEmptyList() {
        MatchList list = MatchListBuilder.forText(MatchServiceResult.error("bad", 0), "abc");
        assertEquals(0, list.size());
        assertEquals(0, list.getTotalCount());
    }

    @Test
    void textCappedResultKeepsTheTrueTotal() {
        MatchServiceResult result = MatchServiceResult.success(matches(MatchListBuilder.MAX_ROWS), 52_310);

        MatchList list = MatchListBuilder.forText(result, "a ".repeat(MatchListBuilder.MAX_ROWS));

        assertEquals(MatchListBuilder.MAX_ROWS, list.size());
        assertEquals(52_310, list.getTotalCount());
        assertTrue(list.isCapped());
    }

    // ---- Folder mode ----

    @Test
    void folderRowsUseSlashPathAndLine() {
        FileMatchResult utils = new FileMatchResult(
                Path.of("src", "utils.js"),
                MatchServiceResult.success(List.of(new MatchInfo(4, 7, "foo")), 1),
                new int[] {2});

        MatchList list = MatchListBuilder.forFolder(new FolderMatchResult(List.of(utils)));

        MatchRow row = list.getRows().get(0);
        assertEquals("src/utils.js : 2", row.location());
        assertEquals(Path.of("src", "utils.js"), row.file());
        assertEquals(0, row.matchIndex());
    }

    @Test
    void folderRowsFollowFileOrderAndSkipUnusableFiles() {
        FolderMatchResult result = new FolderMatchResult(List.of(
                file("a.txt", 2, 2),
                new FileMatchResult(Path.of("broken.txt"), "Cannot read"),
                new FileMatchResult(Path.of("slow.txt"), MatchServiceResult.warning("Timed out")),
                file("b.txt", 1, 1)));

        MatchList list = MatchListBuilder.forFolder(result);

        assertEquals(3, list.size());
        assertEquals(3, list.getTotalCount());
        assertEquals(Path.of("a.txt"), list.getRows().get(0).file());
        assertEquals(1, list.getRows().get(1).matchIndex());
        assertEquals(Path.of("b.txt"), list.getRows().get(2).file());
        assertEquals(0, list.getRows().get(2).matchIndex());
    }

    @Test
    void folderCapIsSharedAcrossFiles() {
        FolderMatchResult result =
                new FolderMatchResult(List.of(file("a.txt", 6_000, 6_000), file("b.txt", 6_000, 6_000)));

        MatchList list = MatchListBuilder.forFolder(result);

        assertEquals(MatchListBuilder.MAX_ROWS, list.size());
        assertEquals(12_000, list.getTotalCount());
        assertTrue(list.isCapped());
        MatchRow last = list.getRows().get(list.size() - 1);
        assertEquals(Path.of("b.txt"), last.file());
        assertEquals(3_999, last.matchIndex());
    }

    @Test
    void folderRowWithoutRecordedLineShowsOnlyThePath() {
        FileMatchResult noLines =
                new FileMatchResult(Path.of("a.txt"), MatchServiceResult.success(List.of(new MatchInfo(0, 1, "a")), 1));

        MatchList list = MatchListBuilder.forFolder(new FolderMatchResult(List.of(noLines)));

        assertEquals("a.txt", list.getRows().get(0).location());
    }

    @Test
    void emptyFolderResultGivesAnEmptyList() {
        MatchList list = MatchListBuilder.forFolder(new FolderMatchResult(List.of()));
        assertEquals(0, list.size());
        assertFalse(list.isCapped());
    }

    // ---- Row and tooltip text ----

    @Test
    void emptyMatchHasPlaceholderText() {
        assertEquals("(empty match)", MatchListBuilder.displayText(""));
        assertEquals("(empty match)", MatchListBuilder.tooltipText(""));
    }

    @Test
    void lineBreaksAndTabsShowAsSymbols() {
        assertEquals("a⏎b⏎c⏎d⇥e", MatchListBuilder.displayText("a\r\nb\nc\rd\te"));
    }

    @Test
    void longRowTextIsCutWithAnEllipsis() {
        String shown = MatchListBuilder.displayText("x".repeat(200));
        assertEquals("x".repeat(MatchListBuilder.MAX_ROW_CHARS) + "…", shown);
    }

    @Test
    void rowTextAtTheLimitIsNotCut() {
        String exact = "x".repeat(MatchListBuilder.MAX_ROW_CHARS);
        assertEquals(exact, MatchListBuilder.displayText(exact));
    }

    @Test
    void cutDoesNotSplitASurrogatePair() {
        String text = "x".repeat(MatchListBuilder.MAX_ROW_CHARS - 1) + "😀" + "tail";
        String shown = MatchListBuilder.displayText(text);
        assertEquals("x".repeat(MatchListBuilder.MAX_ROW_CHARS - 1) + "…", shown);
    }

    @Test
    void tooltipKeepsLineBreaksAndIsCapped() {
        assertEquals("a\nb", MatchListBuilder.tooltipText("a\nb"));
        String shown = MatchListBuilder.tooltipText("y".repeat(5_000));
        assertEquals(MatchListBuilder.MAX_TOOLTIP_CHARS + 1, shown.length());
        assertTrue(shown.endsWith("…"));
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> MatchListBuilder.forText(null, ""));
        assertThrows(IllegalArgumentException.class, () -> MatchListBuilder.forText(MatchServiceResult.empty(), null));
        assertThrows(IllegalArgumentException.class, () -> MatchListBuilder.forFolder(null));
    }
}
