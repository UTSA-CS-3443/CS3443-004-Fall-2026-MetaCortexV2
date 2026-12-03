/* *************************************************
 *  Purpose: Builds the Folder mode tree from a scan
 *           result and rolls per-file match counts
 *           up into their folders.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import com.regez.core.model.scanning.FileMatchResult;
import com.regez.core.model.scanning.FolderMatchResult;
import com.regez.core.model.scanning.ScannedFile;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the flat, pre-order entry list from FolderScanner into a tree
 * and applies match counts to it. Pure logic, no JavaFX.
 */
public final class FolderTreeBuilder {

    private static final Path ROOT_PATH = Path.of("");

    private FolderTreeBuilder() {}

    /**
     * Build the tree for a scan. A directory that was entered and then
     * failed to list appears twice in the scan entries (once as a
     * directory, once as skipped); the skip is folded into the one node.
     *
     * @param rootName name shown for the chosen folder
     * @param entries  scan entries in the order the scanner produced them
     * @return the root node
     * @throws IllegalArgumentException if either argument is null
     */
    public static FolderTreeNode build(String rootName, List<ScannedFile> entries) {
        if (rootName == null) {
            throw new IllegalArgumentException("Root name must not be null");
        }
        if (entries == null) {
            throw new IllegalArgumentException("Entries must not be null");
        }
        FolderTreeNode root = new FolderTreeNode(rootName, ROOT_PATH, true, null);
        Map<Path, FolderTreeNode> byPath = new HashMap<>();
        byPath.put(ROOT_PATH, root);

        for (ScannedFile entry : entries) {
            Path path = entry.getRelativePath();
            FolderTreeNode existing = byPath.get(path);
            if (existing != null) {
                if (entry.isSkipped()) {
                    existing.markSkipped(entry.getSkipReason());
                }
                continue;
            }
            Path parentPath = path.getParent() == null ? ROOT_PATH : path.getParent();
            FolderTreeNode parent = byPath.get(parentPath);
            if (parent == null) {
                // The scanner always emits a folder before its children; anything
                // else means the entry list is malformed, so attach to the root
                // rather than lose the item.
                parent = root;
            }
            FolderTreeNode node =
                    new FolderTreeNode(path.getFileName().toString(), path, entry.isDirectory(), entry.getSkipReason());
            parent.addChild(node);
            byPath.put(path, node);
        }
        return root;
    }

    /**
     * Set every node's match count from a match-stage result. Files take
     * their own count; folders take the sum of their descendants.
     *
     * @param root   the tree to update
     * @param result the match-stage result
     * @throws IllegalArgumentException if either argument is null
     */
    public static void applyCounts(FolderTreeNode root, FolderMatchResult result) {
        if (root == null || result == null) {
            throw new IllegalArgumentException("Root and result must not be null");
        }
        Map<Path, Long> counts = new HashMap<>();
        for (FileMatchResult fileResult : result.getFileResults()) {
            if (fileResult.isReadError() || fileResult.getMatchResult().isError()) {
                continue;
            }
            counts.put(fileResult.getRelativePath(), fileResult.getMatchResult().getTotalCount());
        }
        sum(root, counts);
    }

    /** Reset every count to zero (empty or invalid pattern). */
    public static void clearCounts(FolderTreeNode root) {
        if (root == null) {
            throw new IllegalArgumentException("Root must not be null");
        }
        sum(root, Map.of());
    }

    private static long sum(FolderTreeNode node, Map<Path, Long> counts) {
        long total;
        if (node.isDirectory()) {
            total = 0;
            for (FolderTreeNode child : node.getChildren()) {
                total += sum(child, counts);
            }
        } else {
            total = counts.getOrDefault(node.getRelativePath(), 0L);
        }
        node.setMatchCount(total);
        return total;
    }

    /**
     * Find the first file, in tree order, that has at least one match.
     *
     * @param root the tree to search
     * @return its relative path, or null if no file matches
     */
    public static Path firstMatchingFile(FolderTreeNode root) {
        if (root == null) {
            throw new IllegalArgumentException("Root must not be null");
        }
        for (FolderTreeNode child : root.getChildren()) {
            if (child.isDirectory()) {
                Path found = firstMatchingFile(child);
                if (found != null) {
                    return found;
                }
            } else if (child.getMatchCount() > 0) {
                return child.getRelativePath();
            }
        }
        return null;
    }
}
