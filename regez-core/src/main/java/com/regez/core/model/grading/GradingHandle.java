/* *************************************************
 *  Purpose: A handle on one background grade, so the
 *           caller can stop it and drop its result
 *           when the pattern it was for is gone
 *           (TUT-6).
 ************************************************* */

package com.regez.core.model.grading;

/** Stops a grade that is queued or running and drops its result. */
@FunctionalInterface
public interface GradingHandle {
    /** A handle for no grade, which does nothing when cancelled. */
    GradingHandle NONE = () -> {};

    /** Cancels the grade. Calling it again, or after the result arrived, does nothing. */
    void cancel();
}
