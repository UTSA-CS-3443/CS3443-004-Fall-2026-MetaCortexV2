/* *************************************************
 *  Purpose: One folder or file in the Folder mode
 *           tree. Holds the skip reason for greyed
 *           items and the match count shown as a
 *           badge (a folder's count is the sum of
 *           its descendants).
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import com.regez.core.model.scanning.SkipReason;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Node in the scanned folder tree. Structure is fixed once built;
 * only the skip reason (set when a later scan entry reports a
 * directory read error) and the match count change afterwards.
 */
public class FolderTreeNode {

    private final String name;
    private final Path relativePath;
    private final boolean directory;
    private final List<FolderTreeNode> children = new ArrayList<>();
    private SkipReason skipReason;
    private long matchCount;

    /**
     * @param name         display name
     * @param relativePath path relative to the chosen folder (empty for the root)
     * @param directory    true for a folder
     * @param skipReason   why the item was skipped, or null if it was read
     * @throws IllegalArgumentException if name or relativePath is null
     */
    FolderTreeNode(String name, Path relativePath, boolean directory, SkipReason skipReason) {
        if (name == null) {
            throw new IllegalArgumentException("Name must not be null");
        }
        if (relativePath == null) {
            throw new IllegalArgumentException("Relative path must not be null");
        }
        this.name = name;
        this.relativePath = relativePath;
        this.directory = directory;
        this.skipReason = skipReason;
    }

    public String getName() {
        return name;
    }

    /** @return path relative to the chosen folder; empty for the root */
    public Path getRelativePath() {
        return relativePath;
    }

    public boolean isDirectory() {
        return directory;
    }

    /** @return the skip reason, or null if this item was read */
    public SkipReason getSkipReason() {
        return skipReason;
    }

    public boolean isSkipped() {
        return skipReason != null;
    }

    /** @return unmodifiable view of the children, in scan order */
    public List<FolderTreeNode> getChildren() {
        return Collections.unmodifiableList(children);
    }

    /** @return matches in this file, or in all descendants for a folder */
    public long getMatchCount() {
        return matchCount;
    }

    void addChild(FolderTreeNode child) {
        children.add(child);
    }

    void markSkipped(SkipReason reason) {
        this.skipReason = reason;
    }

    void setMatchCount(long matchCount) {
        this.matchCount = matchCount;
    }
}
