/* *************************************************
 *  Purpose: Converts between offsets in the text a
 *           match ran on and offsets in the content
 *           view showing it, for views whose text
 *           differs from the source (the Folder mode
 *           file view shows each \r\n as one \n).
 ************************************************* */

package com.regez.regezapp.workspace;

/**
 * Two-way offset conversion between the matched text (the source) and
 * the text a CodeArea shows (the view). Both directions must keep
 * offsets in order, so ranges stay ranges after conversion.
 */
public interface OffsetMapping {

    /** A mapping for views that show the source text unchanged. */
    OffsetMapping IDENTITY = new OffsetMapping() {
        @Override
        public int toView(int sourceOffset) {
            return sourceOffset;
        }

        @Override
        public int toSource(int viewOffset) {
            return viewOffset;
        }
    };

    /**
     * Convert an offset in the source text to the view.
     *
     * @param sourceOffset an offset in the source text, 0 or more
     * @return the matching offset in the view
     */
    int toView(int sourceOffset);

    /**
     * Convert an offset in the view to the source text.
     *
     * @param viewOffset an offset in the view, 0 or more
     * @return the matching offset in the source text
     */
    int toSource(int viewOffset);
}
