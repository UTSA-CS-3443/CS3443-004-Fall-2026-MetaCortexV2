/* *************************************************
 *  Purpose: Tests the Folder mode highlights on a
 *           live JavaFX toolkit: clearing them when
 *           the pattern changes, and moving the
 *           selected match in the file view.
 ************************************************* */

package com.regez.regezapp.workspace.folder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.regez.core.io.FileReader;
import com.regez.core.matching.MatchInfo;
import com.regez.core.matching.MatchPositions;
import com.regez.core.matching.MatchService;
import com.regez.core.scanning.FolderMatchResult;
import com.regez.core.scanning.FolderScanner;
import com.regez.core.scanning.ScanProgressListener;
import com.regez.regezapp.FxTestSupport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.Node;
import javafx.scene.Parent;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

/** Runs on Linux with a display, or with -Dregez.fx.tests=true on macOS/Linux. */
@EnabledIf("com.regez.regezapp.FxTestSupport#hasDisplay")
class FolderHighlightsFxTest {

    private static final long WAIT_SECONDS = 10;

    private static final String TEXT = "cat cat";

    @TempDir
    Path tempDir;

    /** A scanner that holds the match for one pattern until the test releases it. */
    private static final class GatedScanner extends FolderScanner {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        private final String gatedRegex;

        GatedScanner(FileReader reader, String gatedRegex) {
            super(reader, new MatchService());
            this.gatedRegex = gatedRegex;
        }

        @Override
        public FolderMatchResult match(String regex, int flags, ScanProgressListener listener) {
            if (regex.equals(gatedRegex)) {
                entered.countDown();
                try {
                    release.await(WAIT_SECONDS, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return super.match(regex, flags, listener);
        }
    }

    /** Verify old highlights are cleared while the new pattern's folder match is still running. */
    @Test
    void patternChangeClearsFileHighlightsBeforeTheFolderMatchFinishes() throws Exception {
        Files.writeString(tempDir.resolve("a.txt"), TEXT);
        FileReader reader = new FileReader();
        GatedScanner scanner = new GatedScanner(reader, "dog");
        CountDownLatch highlighted = new CountDownLatch(1);
        CountDownLatch stale = new CountDownLatch(1);
        AtomicReference<FolderModePane> pane = new AtomicReference<>();
        FxTestSupport.run(() -> {
            pane.set(new FolderModePane(reader, scanner));
            pane.get().setOnFileMatchesChanged(matches -> {
                if (matches.size() > 0) {
                    highlighted.countDown();
                }
            });
            pane.get().setOnFileHighlightsStale(() -> {
                if (highlighted.getCount() == 0) {
                    stale.countDown();
                }
            });
            pane.get().setPattern("cat", 0);
            pane.get().scan(tempDir);
            return null;
        });
        try {
            assertTrue(highlighted.await(WAIT_SECONDS, TimeUnit.SECONDS), "the first pattern must highlight");

            FxTestSupport.run(() -> {
                pane.get().setPattern("dog", 0);
                return null;
            });

            assertTrue(scanner.entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
            // Shorter than the gate's own timeout, so clearing only after the match fails here.
            assertTrue(stale.await(WAIT_SECONDS / 2, TimeUnit.SECONDS), "old highlights must clear at once");
        } finally {
            scanner.release.countDown();
        }
    }

    /** Verify revealing another match moves the selected style and clearing the reveal removes it. */
    @Test
    void revealMovesTheSelectedHighlight() throws Exception {
        FxTestSupport.run(() -> {
            FileViewPane view = showTextWithMatches();

            view.reveal(0, 3);
            view.reveal(4, 7);

            assertStyle(view, 0, "match-0");
            assertStyle(view, 4, "match-selected");

            view.clearReveal();

            assertStyle(view, 4, "match-1");
            return null;
        });
    }

    /** Verify clearing the highlights also drops the revealed match, so it is not marked on its own. */
    @Test
    void clearHighlightsRemovesTheRevealedMatchToo() throws Exception {
        FxTestSupport.run(() -> {
            FileViewPane view = showTextWithMatches();
            view.reveal(4, 7);

            view.clearHighlights();

            assertEquals(List.of(), List.copyOf(styleAt(view, 0)));
            assertEquals(List.of(), List.copyOf(styleAt(view, 4)));
            return null;
        });
    }

    /**
     * Build a file view showing TEXT with both of its matches highlighted.
     *
     * @return the view
     */
    private static FileViewPane showTextWithMatches() {
        FileViewPane view = new FileViewPane();
        view.show(Path.of("a.txt"), new FolderScanCoordinator.FileContent(TEXT, null));
        view.setMatches(MatchPositions.of(List.of(new MatchInfo(0, 3, "cat"), new MatchInfo(4, 7, "cat"))));
        return view;
    }

    private static void assertStyle(FileViewPane view, int offset, String styleClass) {
        assertEquals(List.of(styleClass), List.copyOf(styleAt(view, offset)));
    }

    private static Collection<String> styleAt(FileViewPane view, int offset) {
        return findCodeArea(view).getStyleOfChar(offset);
    }

    private static CodeArea findCodeArea(Parent parent) {
        for (Node child : parent.getChildrenUnmodifiable()) {
            if (child instanceof VirtualizedScrollPane<?> scroll && scroll.getContent() instanceof CodeArea area) {
                return area;
            }
            if (child instanceof Parent nested) {
                CodeArea found = findCodeArea(nested);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
