/* *************************************************
 *  Purpose: Tests PatternSaver, which creates or
 *           overwrites saved patterns and asks before
 *           replacing one (WS-50, WS-51, WS-52).
 ************************************************* */

package com.regez.regezapp.workspace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.storage.JsonPatternStore;
import com.regez.core.storage.JsonSettings;
import com.regez.core.storage.PatternStore;
import com.regez.core.storage.SavedPattern;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PatternSaverTest {

    private static final String WORKING = "\\d+";
    private static final String BROKEN = "(abc";
    private static final String OTHER_BROKEN = "[a-";

    @TempDir
    Path tempDir;

    private PatternStore store;
    private PatternSaver saver;

    /** Prompts the confirmer was asked, in order. */
    private final List<PatternSaver.OverwritePrompt> prompts = new ArrayList<>();

    @BeforeEach
    void setUp() {
        JsonSettings settings = new JsonSettings(tempDir.resolve("settings.json"));
        store = new JsonPatternStore(tempDir.resolve("patterns.json"), settings);
        saver = new PatternSaver(store);
    }

    private PatternSaver.OverwriteConfirmer answering(boolean answer) {
        return prompt -> {
            prompts.add(prompt);
            return answer;
        };
    }

    /** A new name is created without asking, and the store lists it at once. */
    @Test
    void saveNewNameCreatesWithoutAsking() {
        Optional<SavedPattern> saved = saver.save("Digits", WORKING, 0, answering(false));

        assertTrue(saved.isPresent());
        assertTrue(prompts.isEmpty());
        assertTrue(store.getAll().stream().anyMatch(p -> p.getName().equals("Digits")));
    }

    /** A pattern with a syntax error can still be saved. */
    @Test
    void saveBrokenPatternIsAllowed() {
        SavedPattern saved = saver.save("WIP", BROKEN, 0, answering(false)).orElseThrow();

        assertEquals(BROKEN, saved.getPattern());
        assertTrue(saved.hasWarning());
    }

    /** Saving over an existing name asks first and overwrites on yes. */
    @Test
    void saveExistingNameConfirmedOverwrites() {
        store.create("Digits", WORKING, 0);

        SavedPattern saved = saver.save("Digits", "\\d{3}", Pattern.CASE_INSENSITIVE, answering(true))
                .orElseThrow();

        assertEquals(1, prompts.size());
        assertEquals("\\d{3}", saved.getPattern());
        assertEquals(
                Pattern.CASE_INSENSITIVE, store.find("Digits").orElseThrow().getFlags());
    }

    /** Declining the confirmation leaves the saved pattern unchanged. */
    @Test
    void saveExistingNameDeclinedLeavesEntryUnchanged() {
        store.create("Digits", WORKING, 0);

        Optional<SavedPattern> saved = saver.save("Digits", "\\w+", 0, answering(false));

        assertTrue(saved.isEmpty());
        assertEquals(WORKING, store.find("Digits").orElseThrow().getPattern());
    }

    /** The prompt names the existing entry as saved, even if typed in another case. */
    @Test
    void saveDifferentCaseNamesExistingEntry() {
        store.create("Digits", WORKING, 0);

        saver.save("  digits ", WORKING, 0, answering(true));

        assertEquals("Digits", prompts.get(0).name());
        assertEquals("Overwrite Digits?", prompts.get(0).header());
        assertEquals(
                1,
                store.getAll().stream()
                        .filter(p -> p.getName().equalsIgnoreCase("digits"))
                        .count());
    }

    /** Replacing a working pattern with a broken one adds the syntax error note. */
    @Test
    void overwriteWorkingWithBrokenNotesSyntaxError() {
        store.create("Digits", WORKING, 0);

        saver.save("Digits", BROKEN, 0, answering(true));

        assertTrue(prompts.get(0).addsSyntaxError());
        assertTrue(prompts.get(0).content().contains(PatternSaver.OverwritePrompt.SYNTAX_ERROR_NOTE));
    }

    /** Replacing a broken pattern with another broken one adds no note. */
    @Test
    void overwriteBrokenWithBrokenHasNoNote() {
        store.create("WIP", BROKEN, 0);

        saver.save("WIP", OTHER_BROKEN, 0, answering(true));

        assertFalse(prompts.get(0).addsSyntaxError());
        assertFalse(prompts.get(0).content().contains(PatternSaver.OverwritePrompt.SYNTAX_ERROR_NOTE));
    }

    /** Replacing a broken pattern with a working one adds no note. */
    @Test
    void overwriteBrokenWithWorkingHasNoNote() {
        store.create("WIP", BROKEN, 0);

        saver.save("WIP", WORKING, 0, answering(true));

        assertFalse(prompts.get(0).addsSyntaxError());
    }

    /** "Save as new" under a fresh name keeps the original entry. */
    @Test
    void saveAsNewKeepsOriginal() {
        store.create("Digits", WORKING, 0);

        saver.save("Digits WIP", BROKEN, 0, answering(false));

        assertEquals(WORKING, store.find("Digits").orElseThrow().getPattern());
        assertEquals(BROKEN, store.find("Digits WIP").orElseThrow().getPattern());
    }

    /** A blank name is rejected before the store is touched. */
    @Test
    void saveBlankNameThrows() {
        assertThrows(IllegalArgumentException.class, () -> saver.save("  ", WORKING, 0, answering(true)));
    }

    /** A null name is rejected. */
    @Test
    void saveNullNameThrows() {
        assertThrows(IllegalArgumentException.class, () -> saver.save(null, WORKING, 0, answering(true)));
    }

    /** A null pattern is rejected. */
    @Test
    void saveNullPatternThrows() {
        assertThrows(IllegalArgumentException.class, () -> saver.save("Name", null, 0, answering(true)));
    }

    /** exists treats null as "not linked" rather than throwing. */
    @Test
    void existsNullIsFalse() {
        assertFalse(saver.exists(null));
    }

    /** exists reflects a deleted linked entry, so "Update" is not offered. */
    @Test
    void existsFalseAfterDelete() {
        store.create("Digits", WORKING, 0);
        store.delete("Digits");

        assertFalse(saver.exists("Digits"));
    }

    /** A null store is a programming error. */
    @Test
    void constructNullStoreThrows() {
        assertThrows(NullPointerException.class, () -> new PatternSaver(null));
    }

    /** Valid patterns report no syntax error. */
    @Test
    void hasSyntaxErrorFalseForValidPattern() {
        assertFalse(PatternSaver.hasSyntaxError(WORKING, 0));
    }

    /** Unclosed groups report a syntax error. */
    @Test
    void hasSyntaxErrorTrueForUnclosedGroup() {
        assertTrue(PatternSaver.hasSyntaxError(BROKEN, 0));
    }

    /** Undefined flag bits count as an error, matching SavedPattern. */
    @Test
    void hasSyntaxErrorTrueForUndefinedFlags() {
        assertTrue(PatternSaver.hasSyntaxError(WORKING, Integer.MIN_VALUE));
    }

    /** A prompt without a name is a programming error. */
    @Test
    void overwritePromptNullNameThrows() {
        assertThrows(NullPointerException.class, () -> new PatternSaver.OverwritePrompt(null, false));
    }
}
