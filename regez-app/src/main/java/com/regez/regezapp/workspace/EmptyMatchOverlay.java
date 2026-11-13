/* *************************************************
 *  Purpose: Draws a thin marker in the content view
 *           at every zero-length match (WS-16). All
 *           markers share one Path on a transparent
 *           layer above the CodeArea, because one
 *           RichTextFX caret per marker is too slow
 *           once there are hundreds of them.
 ************************************************* */

package com.regez.regezapp.workspace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.layout.Pane;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Rectangle;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.PlainTextChange;

/**
 * A transparent layer, stacked on top of the CodeArea, that draws a
 * vertical bar between characters at each zero-length match.
 *
 * <p>RichTextFX reports the exact spot between two characters as the
 * bounds of a zero-length range at that offset, the same spot the caret
 * is drawn at, and that works on empty lines too. Asking for every
 * marker costs about 0.2 ms each, too slow with thousands, so most
 * markers use arithmetic instead. The content font is monospaced, so
 * on a line of one-column characters and tabs a marker at screen
 * column c sits at textStart + c * charWidth, where a tab advances to
 * the next tab stop. Both values are measured on every redraw from one
 * visible line. Lines with any other character, which may come from a
 * fallback font at another width, or every line when no visible line
 * could be measured, ask RichTextFX for each marker instead.
 *
 * <p>Markers are redrawn whenever the view scrolls, and edits shift
 * them like text so they stay in place until the next match result
 * replaces them.
 */
public class EmptyMatchOverlay extends Pane {

    /** Style class of the marker Path; styled in theme-light.css. */
    static final String MARKER_CLASS = "empty-match-marker";

    /**
     * Fraction of the line height left empty above and below each
     * marker, so it reads as a small tick between characters rather
     * than a wall through the line.
     */
    static final double MARKER_INSET = 0.1;

    /** Columns between tab stops; JavaFX's default for text. */
    static final int TAB_SIZE = 8;

    private final CodeArea area;
    private final Path markers = new Path();
    private final Rectangle clip = new Rectangle();

    /** Marker offsets in the text, sorted ascending. */
    private int[] positions = new int[0];

    /** Screen x of column 0, measured during the current redraw. */
    private double textStartX;

    /**
     * Width of one monospaced character, measured during the current
     * redraw, or 0 if no visible line could be measured. Never reused
     * from an earlier redraw, since scrolling sideways moves column 0.
     */
    private double charWidth;

    /**
     * Create the overlay for a CodeArea. The caller stacks it on top of
     * the area's scroll pane at the same size.
     *
     * @param area the content view whose text the markers sit in
     */
    public EmptyMatchOverlay(CodeArea area) {
        this.area = area;
        getStyleClass().add("empty-match-overlay");
        setMouseTransparent(true);
        setPickOnBounds(false);

        markers.getStyleClass().add(MARKER_CLASS);
        markers.setManaged(false);
        getChildren().add(markers);
        setClip(clip);

        // Scrolling and resizing move the text, so redraw in the same pulse.
        area.viewportDirtyEvents().subscribe(e -> requestLayout());
        area.plainTextChanges().subscribe(this::onTextChange);
    }

    /**
     * Replace the markers.
     *
     * @param newPositions offsets of zero-length matches, sorted
     *                     ascending (as HighlightPlanner returns them)
     */
    public void setPositions(List<Integer> newPositions) {
        positions = newPositions.stream().mapToInt(Integer::intValue).toArray();
        requestLayout();
    }

    /**
     * Keep markers attached to the text around them after an edit, the
     * way highlights move with their text, until the rematch replaces
     * them.
     *
     * @param change the edit RichTextFX reports
     */
    private void onTextChange(PlainTextChange change) {
        if (positions.length == 0) {
            return;
        }
        positions = shiftPositions(positions, change.getPosition(), change.getRemovalEnd(), change.getNetLength());
        requestLayout();
    }

    /**
     * Move marker offsets to account for an edit. Markers after the
     * edited range shift by the change in length. Markers inside the
     * removed text move to where it started. Markers before the edit,
     * or exactly at an insertion point, stay where they are.
     *
     * @param positions  marker offsets, sorted ascending
     * @param start      offset where the edit starts
     * @param removalEnd offset just past the removed text (start if
     *                   nothing was removed)
     * @param netLength  inserted length minus removed length
     * @return the shifted offsets, still sorted, without duplicates
     */
    static int[] shiftPositions(int[] positions, int start, int removalEnd, int netLength) {
        int[] shifted = new int[positions.length];
        int count = 0;
        for (int position : positions) {
            int moved;
            if (position <= start) {
                moved = position;
            } else if (position < removalEnd) {
                moved = start;
            } else {
                moved = position + netLength;
            }
            // Removing text can stack markers on one spot; keep one.
            if (count == 0 || shifted[count - 1] != moved) {
                shifted[count++] = moved;
            }
        }
        return Arrays.copyOf(shifted, count);
    }

    /** Redraw the markers on the visible lines. */
    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        updateClip();

        int visibleCount = area.getVisibleParagraphs().size();
        if (positions.length == 0 || visibleCount == 0 || getScene() == null) {
            markers.getElements().clear();
            return;
        }
        measureFont(visibleCount);

        // Snapping works in scene coordinates, which line up with the
        // window's device pixels; the overlay itself may sit at a
        // fractional offset inside the scene.
        Point2D sceneOrigin = localToScene(0, 0);
        double scale = (getScene().getWindow() != null) ? getScene().getWindow().getRenderScaleX() : 1;
        double strokeWidth = markers.getStrokeWidth();

        List<PathElement> elements = new ArrayList<>();
        for (int v = 0; v < visibleCount; v++) {
            int paragraph = area.visibleParToAllParIndex(v);
            if (paragraph < 0) {
                continue;
            }
            int lineStart = area.getAbsolutePosition(paragraph, 0);
            String text = area.getParagraph(paragraph).getText();
            int first = firstAtOrAfter(positions, lineStart);
            if (first >= positions.length || positions[first] > lineStart + text.length()) {
                continue;
            }
            Bounds line = area.getVisibleParagraphBoundsOnScreen(v);
            boolean useArithmetic = charWidth > 0 && isFixedWidth(text);

            // Walk the line once, converting each marker's offset to a
            // screen column; a tab can span several columns.
            int scanned = 0;
            int screenColumn = 0;
            for (int i = first; i < positions.length && positions[i] <= lineStart + text.length(); i++) {
                double x;
                if (useArithmetic) {
                    int index = positions[i] - lineStart;
                    for (; scanned < index; scanned++) {
                        screenColumn = nextColumn(screenColumn, text.charAt(scanned));
                    }
                    x = textStartX + screenColumn * charWidth;
                } else {
                    x = measuredX(positions[i]);
                }
                if (Double.isNaN(x)) {
                    continue;
                }
                double inset = line.getHeight() * MARKER_INSET;
                Point2D top = screenToLocal(x, line.getMinY() + inset);
                Point2D bottom = screenToLocal(x, line.getMaxY() - inset);
                if (top != null && bottom != null) {
                    double lineX = snapStroke(top.getX() + sceneOrigin.getX(), strokeWidth, scale) - sceneOrigin.getX();
                    double topY = snapEdge(top.getY() + sceneOrigin.getY(), scale) - sceneOrigin.getY();
                    double bottomY = snapEdge(bottom.getY() + sceneOrigin.getY(), scale) - sceneOrigin.getY();
                    elements.add(new MoveTo(lineX, topY));
                    elements.add(new LineTo(lineX, bottomY));
                }
            }
        }
        markers.getElements().setAll(elements);
    }

    /**
     * Move a vertical line's center so its stroke starts on a device
     * pixel boundary. Characters are a fractional number of pixels
     * wide, so unsnapped markers land at varying fractions of a pixel;
     * the antialiasing then draws some 1 px markers as a blurry 2 px
     * and others crisp. Snapping moves each by at most half a pixel.
     *
     * @param x           center of the line, in scene coordinates
     * @param strokeWidth stroke width, in scene units
     * @param scale       device pixels per scene unit (render scale)
     * @return the snapped center, in scene coordinates
     */
    static double snapStroke(double x, double strokeWidth, double scale) {
        double half = strokeWidth / 2;
        return Math.round((x - half) * scale) / scale + half;
    }

    /**
     * Round a coordinate to the nearest device pixel boundary, so the
     * ends of every marker are cut the same way.
     *
     * @param y     a coordinate, in scene coordinates
     * @param scale device pixels per scene unit (render scale)
     * @return the snapped coordinate
     */
    static double snapEdge(double y, double scale) {
        return Math.round(y * scale) / scale;
    }

    /** Clip markers to the text area, so none draw over the scroll bars. */
    private void updateClip() {
        Bounds screen = area.localToScreen(area.getLayoutBounds());
        Bounds local = (screen == null) ? null : screenToLocal(screen);
        if (local == null) {
            clip.setWidth(0);
            clip.setHeight(0);
            return;
        }
        clip.setX(local.getMinX());
        clip.setY(local.getMinY());
        clip.setWidth(local.getWidth());
        clip.setHeight(local.getHeight());
    }

    /**
     * Measure where column 0 starts on screen and how wide one character
     * is, using the first visible line that starts with plain ASCII. The
     * width is the distance from column 0 to column k, divided by k.
     * Both come from zero-length ranges, because the bounds of a real
     * character include a pixel of padding on each side. Sets charWidth
     * to 0 if no visible line qualifies, such as an empty text or a
     * screen of blank lines, so every marker is measured directly.
     *
     * @param visibleCount number of visible paragraphs
     */
    private void measureFont(int visibleCount) {
        charWidth = 0;
        for (int v = 0; v < visibleCount; v++) {
            int paragraph = area.visibleParToAllParIndex(v);
            if (paragraph < 0) {
                continue;
            }
            int columns = plainPrefixLength(area.getParagraph(paragraph).getText(), 40);
            if (columns == 0) {
                continue;
            }
            int lineStart = area.getAbsolutePosition(paragraph, 0);
            double start = measuredX(lineStart);
            double end = measuredX(lineStart + columns);
            if (!Double.isNaN(start) && !Double.isNaN(end)) {
                textStartX = start;
                charWidth = (end - start) / columns;
                return;
            }
        }
    }

    /**
     * Ask RichTextFX for the exact screen x between two characters: the
     * bounds of a zero-length range there, which is also where the caret
     * would be drawn. Works at the start or end of a line and on empty
     * lines.
     *
     * @param offset the offset in the text
     * @return screen x of that offset, or NaN if it is not on screen
     */
    private double measuredX(int offset) {
        return area.getCharacterBoundsOnScreen(offset, offset)
                .map(Bounds::getMinX)
                .orElse(Double.NaN);
    }

    /**
     * Character ranges, inclusive, that JetBrains Mono draws exactly one
     * column wide: printable ASCII, Latin-1 and Latin Extended-A (most
     * European accents), Greek, and Russian/Ukrainian Cyrillic. Measured
     * against the real CodeArea, not assumed: the font lacks many other
     * characters, even inside these blocks, and JavaFX draws those from
     * a fallback font at a different width. Combining accents take no
     * width at all.
     */
    private static final char[][] ONE_COLUMN_RANGES = {
        {0x20, 0x7E}, {0xA0, 0x131}, {0x134, 0x17F}, {0x384, 0x3CE}, {0x400, 0x40C}, {0x40E, 0x45C}, {0x45E, 0x45F}
    };

    /**
     * Check whether every character is a tab or takes exactly one
     * column, so column arithmetic places markers exactly.
     *
     * @param text the line's text
     * @return true if column arithmetic is safe on this line
     */
    static boolean isFixedWidth(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\t' && !isOneColumn(c)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Check whether a character is drawn exactly one column wide.
     *
     * @param c the character
     * @return true if it is in one of the measured one-column ranges
     */
    static boolean isOneColumn(char c) {
        for (char[] range : ONE_COLUMN_RANGES) {
            if (c >= range[0] && c <= range[1]) {
                return true;
            }
        }
        return false;
    }

    /**
     * The screen column after drawing one character. A tab moves to the
     * next tab stop, every TAB_SIZE columns, as JavaFX draws it; any
     * other character takes one column.
     *
     * @param column the screen column before the character
     * @param c      the character
     * @return the screen column after it
     */
    static int nextColumn(int column, char c) {
        return (c == '\t') ? (column / TAB_SIZE + 1) * TAB_SIZE : column + 1;
    }

    /**
     * Count leading printable ASCII characters, up to a limit.
     *
     * @param text  the line's text
     * @param limit the most characters to count
     * @return the count
     */
    static int plainPrefixLength(String text, int limit) {
        int end = Math.min(limit, text.length());
        for (int i = 0; i < end; i++) {
            char c = text.charAt(i);
            if (c < 0x20 || c > 0x7E) {
                return i;
            }
        }
        return end;
    }

    /**
     * Binary search for the first offset at or after a target.
     *
     * @param sorted offsets, sorted ascending
     * @param target the offset to find
     * @return the index of the first offset at or after target, or
     *         sorted.length if none
     */
    static int firstAtOrAfter(int[] sorted, int target) {
        int low = 0;
        int high = sorted.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (sorted[mid] < target) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
