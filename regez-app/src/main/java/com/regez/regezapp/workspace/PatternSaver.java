/* *************************************************
 *  Purpose: Saves the Workspace pattern into the
 *           shared PatternStore, asking before any
 *           save that would replace an existing entry
 *           (WS-50, WS-51). Holds no JavaFX code so
 *           the rules can be unit tested.
 ************************************************* */

package com.regez.regezapp.workspace;

import com.regez.core.storage.PatternStore;
import com.regez.core.storage.SavedPattern;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Creates or overwrites saved patterns. Both "Update" and "Save as new"
 * go through {@link #save}: whenever the chosen name is already taken,
 * the confirmer is asked first and nothing is written if it declines.
 */
public final class PatternSaver {

    /** Decides whether an existing saved pattern may be replaced. */
    @FunctionalInterface
    public interface OverwriteConfirmer {

        /**
         * Asks whether to replace the saved pattern the prompt names.
         *
         * @param prompt what would be replaced, and the text to show
         * @return true to overwrite, false to cancel the save
         */
        boolean confirm(OverwritePrompt prompt);
    }

    /**
     * What an overwrite would replace, and the confirmation text for it.
     *
     * @param name the existing entry's display name
     * @param addsSyntaxError true when the new pattern has a syntax error
     *     and the saved one does not
     */
    public record OverwritePrompt(String name, boolean addsSyntaxError) {

        /** Shown when the overwrite would replace a working pattern with a broken one. */
        static final String SYNTAX_ERROR_NOTE = "The new pattern has a syntax error, but the saved one does not.";

        private static final String REPLACE_NOTE = "The saved pattern will be replaced. This cannot be undone.";

        /**
         * Validates the prompt.
         *
         * @throws NullPointerException if name is null
         */
        public OverwritePrompt {
            Objects.requireNonNull(name, "name");
        }

        /** @return the question naming the pattern, e.g. "Overwrite Email address?" */
        public String header() {
            return "Overwrite " + name + "?";
        }

        /** @return the explanation, including the syntax error note when it applies */
        public String content() {
            return addsSyntaxError ? REPLACE_NOTE + "\n\n" + SYNTAX_ERROR_NOTE : REPLACE_NOTE;
        }
    }

    private final PatternStore store;

    /**
     * Creates a saver over the shell's single store.
     *
     * @param store the shared pattern store
     * @throws NullPointerException if store is null
     */
    public PatternSaver(PatternStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    /**
     * Saves a pattern under a name. A pattern with a syntax error is
     * saved like any other, so unfinished work can be kept.
     *
     * @param name the name to save under; trimmed, compared case-insensitively
     * @param pattern the regular expression text
     * @param flags the Java Pattern flags
     * @param confirmer asked first if the name is already taken
     * @return the stored entry, or empty if the overwrite was declined
     * @throws IllegalArgumentException if name is null or blank, or pattern is null
     * @throws java.io.UncheckedIOException if the patterns file cannot be written
     */
    public Optional<SavedPattern> save(String name, String pattern, int flags, OverwriteConfirmer confirmer) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name must not be blank");
        }
        if (pattern == null) {
            throw new IllegalArgumentException("Pattern must not be null");
        }
        Optional<SavedPattern> existing = store.find(name);
        if (existing.isEmpty()) {
            return Optional.of(store.create(name, pattern, flags));
        }
        SavedPattern saved = existing.get();
        boolean addsSyntaxError = hasSyntaxError(pattern, flags) && !saved.hasWarning();
        if (!confirmer.confirm(new OverwritePrompt(saved.getName(), addsSyntaxError))) {
            return Optional.empty();
        }
        return Optional.of(store.update(saved.getName(), pattern, flags));
    }

    /**
     * Checks whether a name is taken, so the dialog only offers "Update"
     * while the linked entry still exists.
     *
     * @param name the name to check
     * @return true if a saved pattern has that name
     */
    public boolean exists(String name) {
        return name != null && store.exists(name);
    }

    /**
     * Checks whether a pattern fails to compile with its flags.
     *
     * @param pattern the regular expression text
     * @param flags the Java Pattern flags
     * @return true if compiling it throws
     */
    public static boolean hasSyntaxError(String pattern, int flags) {
        try {
            Pattern.compile(pattern, flags);
            return false;
        } catch (IllegalArgumentException e) {
            // PatternSyntaxException is a subclass; the base class itself
            // is thrown only for undefined flag bits.
            return true;
        }
    }
}
