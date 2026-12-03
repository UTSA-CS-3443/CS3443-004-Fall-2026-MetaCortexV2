/* *************************************************
 *  Purpose: Tests tree construction, match-count
 *           roll-up, and first-match lookup for the
 *           Folder mode tree.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.model.matching.MatchServiceResult;
import com.regez.core.model.scanning.FileMatchResult;
import com.regez.core.model.scanning.FolderMatchResult;
import com.regez.core.model.scanning.ScannedFile;
import com.regez.core.model.scanning.SkipReason;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class FolderTreeBuilderTest {

    private static ScannedFile dir(String path) {
        return ScannedFile.directory(Path.of(path));
    }

    private static ScannedFile file(String path) {
        return ScannedFile.file(Path.of(path), "content");
    }

    private static FileMatchResult matches(String path, long count) {
        return new FileMatchResult(Path.of(path), MatchServiceResult.success(List.of(), count));
    }

    /** a.txt, src/b.txt, src/deep/c.txt, plus skipped bin.dat and .git. */
    private FolderTreeNode sampleTree() {
        return FolderTreeBuilder.build(
                "project",
                List.of(
                        file("a.txt"),
                        ScannedFile.skipped(Path.of("bin.dat"), false, SkipReason.BINARY),
                        ScannedFile.skipped(Path.of(".git"), true, SkipReason.HIDDEN),
                        dir("src"),
                        file("src/b.txt"),
                        dir("src/deep"),
                        file("src/deep/c.txt")));
    }

    @Test
    void buildNestsEntriesUnderTheirFolders() {
        FolderTreeNode root = sampleTree();

        assertEquals("project", root.getName());
        assertEquals(4, root.getChildren().size());
        FolderTreeNode src = root.getChildren().get(3);
        assertEquals("src", src.getName());
        assertTrue(src.isDirectory());
        assertEquals(2, src.getChildren().size());
        assertEquals("c.txt", src.getChildren().get(1).getChildren().get(0).getName());
    }

    @Test
    void buildKeepsSkipReasons() {
        FolderTreeNode root = sampleTree();

        assertEquals(SkipReason.BINARY, root.getChildren().get(1).getSkipReason());
        assertTrue(root.getChildren().get(2).isDirectory());
        assertTrue(root.getChildren().get(2).isSkipped());
        assertFalse(root.getChildren().get(0).isSkipped());
    }

    @Test
    void directoryThatFailedToListIsFoldedIntoOneNode() {
        FolderTreeNode root = FolderTreeBuilder.build(
                "p", List.of(dir("locked"), ScannedFile.skipped(Path.of("locked"), true, SkipReason.READ_ERROR)));

        assertEquals(1, root.getChildren().size());
        assertEquals(SkipReason.READ_ERROR, root.getChildren().get(0).getSkipReason());
    }

    @Test
    void unreadableRootMarksTheRootSkipped() {
        FolderTreeNode root =
                FolderTreeBuilder.build("p", List.of(ScannedFile.skipped(Path.of(""), true, SkipReason.READ_ERROR)));

        assertEquals(SkipReason.READ_ERROR, root.getSkipReason());
        assertTrue(root.getChildren().isEmpty());
    }

    @Test
    void entryWithMissingParentAttachesToRoot() {
        FolderTreeNode root = FolderTreeBuilder.build("p", List.of(file("ghost/x.txt")));

        assertEquals(1, root.getChildren().size());
        assertEquals("x.txt", root.getChildren().get(0).getName());
    }

    @Test
    void applyCountsRollsFileCountsUpIntoFolders() {
        FolderTreeNode root = sampleTree();

        FolderTreeBuilder.applyCounts(
                root,
                new FolderMatchResult(
                        List.of(matches("a.txt", 2), matches("src/b.txt", 3), matches("src/deep/c.txt", 4))));

        FolderTreeNode src = root.getChildren().get(3);
        assertEquals(9, root.getMatchCount());
        assertEquals(7, src.getMatchCount());
        assertEquals(4, src.getChildren().get(1).getMatchCount());
        assertEquals(2, root.getChildren().get(0).getMatchCount());
        assertEquals(0, root.getChildren().get(1).getMatchCount());
    }

    @Test
    void applyCountsIgnoresErrorsAndReadFailures() {
        FolderTreeNode root = sampleTree();

        FolderTreeBuilder.applyCounts(
                root,
                new FolderMatchResult(List.of(
                        new FileMatchResult(Path.of("a.txt"), MatchServiceResult.error("bad", 0)),
                        new FileMatchResult(Path.of("src/b.txt"), "could not read"),
                        matches("src/deep/c.txt", 1))));

        assertEquals(1, root.getMatchCount());
    }

    @Test
    void applyCountsReplacesEarlierCounts() {
        FolderTreeNode root = sampleTree();
        FolderTreeBuilder.applyCounts(root, new FolderMatchResult(List.of(matches("a.txt", 5))));

        FolderTreeBuilder.applyCounts(root, new FolderMatchResult(List.of(matches("src/b.txt", 1))));

        assertEquals(1, root.getMatchCount());
        assertEquals(0, root.getChildren().get(0).getMatchCount());
    }

    @Test
    void clearCountsZeroesEverything() {
        FolderTreeNode root = sampleTree();
        FolderTreeBuilder.applyCounts(root, new FolderMatchResult(List.of(matches("a.txt", 5))));

        FolderTreeBuilder.clearCounts(root);

        assertEquals(0, root.getMatchCount());
        assertEquals(0, root.getChildren().get(0).getMatchCount());
    }

    @Test
    void firstMatchingFileFollowsTreeOrder() {
        FolderTreeNode root = sampleTree();
        FolderTreeBuilder.applyCounts(
                root, new FolderMatchResult(List.of(matches("src/deep/c.txt", 1), matches("src/b.txt", 1))));

        assertEquals(Path.of("src/b.txt"), FolderTreeBuilder.firstMatchingFile(root));
    }

    @Test
    void firstMatchingFileIsNullWithoutMatches() {
        FolderTreeNode root = sampleTree();
        FolderTreeBuilder.applyCounts(root, new FolderMatchResult(List.of(matches("a.txt", 0))));

        assertNull(FolderTreeBuilder.firstMatchingFile(root));
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> FolderTreeBuilder.build(null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> FolderTreeBuilder.build("p", null));
        assertThrows(IllegalArgumentException.class, () -> FolderTreeBuilder.applyCounts(null, null));
        assertThrows(IllegalArgumentException.class, () -> FolderTreeBuilder.clearCounts(null));
        assertThrows(IllegalArgumentException.class, () -> FolderTreeBuilder.firstMatchingFile(null));
    }
}
