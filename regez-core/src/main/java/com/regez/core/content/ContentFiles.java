/* *************************************************
 *  Purpose: Central registry of bundled content
 *           file paths and the resource root.
 ************************************************* */
package com.regez.core.content;

import java.util.List;

/**
 * Constants for locating bundled content resources.
 */
public final class ContentFiles {

    public static final String CONTENT_ROOT = "/com/regez/core/content/";

    public static final List<String> LESSON_FILES = List.of(
            "lesson-01-literals.json",
            "lesson-02-character-classes.json",
            "lesson-03-escaping.json",
            "lesson-04-quantifiers.json",
            "lesson-05-anchors.json",
            "lesson-06-flags.json",
            "lesson-07-groups-and-backreferences.json",
            "lesson-08-alternation.json",
            "lesson-09-lookarounds.json");

    private ContentFiles() {}
}
