/* *************************************************
 *  Purpose: Which of an exercise's help panels exist
 *           and which are open, so the hint and
 *           solution toggles can be tested without a
 *           window (TUT-9, TUT-10).
 ************************************************* */

package com.regez.regezapp.controller;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The open or closed state of an exercise's hint and solution panels.
 * Each panel opens and closes on its own, so both can be open at once.
 */
public final class HelpToggles {

    /** The help panels, in the order they are shown. */
    public enum Panel {
        /** The hint, shown first. */
        HINT,
        /** The solution, shown below the hint. */
        SOLUTION
    }

    private final List<Panel> available;
    private final Set<Panel> open = EnumSet.noneOf(Panel.class);

    /**
     * Creates the toggles with every panel closed. The solution panel
     * always exists; the hint panel exists only for an exercise with a hint.
     *
     * @param hasHint true if the exercise has a hint
     */
    public HelpToggles(boolean hasHint) {
        available = hasHint ? List.of(Panel.HINT, Panel.SOLUTION) : List.of(Panel.SOLUTION);
    }

    /** @return the panels this exercise has, hint first */
    public List<Panel> panels() {
        return available;
    }

    /**
     * Opens a closed panel or closes an open one, leaving the other as it is.
     *
     * @param panel the panel
     * @throws IllegalArgumentException if this exercise has no such panel
     * @throws NullPointerException if panel is null
     */
    public void toggle(Panel panel) {
        requireAvailable(panel);
        if (!open.remove(panel)) {
            open.add(panel);
        }
    }

    /**
     * Checks whether a panel is open.
     *
     * @param panel the panel
     * @return true if it is open
     * @throws NullPointerException if panel is null
     */
    public boolean isOpen(Panel panel) {
        return open.contains(Objects.requireNonNull(panel, "panel"));
    }

    /**
     * Labels a panel's button for its current state (TUT-9, TUT-10).
     *
     * @param panel the panel
     * @return "Hint" or "Hide hint", "Show solution" or "Hide solution"
     * @throws NullPointerException if panel is null
     */
    public String label(Panel panel) {
        boolean isOpen = isOpen(panel);
        return switch (panel) {
            case HINT -> HelpText.hintButtonLabel(isOpen);
            case SOLUTION -> HelpText.solutionButtonLabel(isOpen);
        };
    }

    /**
     * Rejects a panel this exercise does not have.
     *
     * @param panel the panel
     * @throws IllegalArgumentException if this exercise has no such panel
     * @throws NullPointerException if panel is null
     */
    private void requireAvailable(Panel panel) {
        if (!available.contains(Objects.requireNonNull(panel, "panel"))) {
            throw new IllegalArgumentException("This exercise has no " + panel + " panel");
        }
    }
}
