# Reference Token Insertion Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans to implement this plan in this session.

**Goal:** Deliver issue #49 (REF-4): clicking a Reference token inserts at the Workspace cursor and opens Workspace.

**Architecture:** Stack on #81. Reference token buttons pass their insertion text through the controller to WorkspaceContract.insertToken, then navigate using the shell callback. Keep the existing Reference layout and search.

**Tech Stack:** Java 21, JavaFX 21, JUnit 5, Maven, existing bundled JSON.

**Spec:** [Issue #49](https://github.com/UTSA-CS-3443/CS3443-004-Fall-2026-MetaCortexV2/issues/49) and the approved short design: clickable tokens, insert examples, preserve the existing pattern and cursor position.

## Global Constraints

- `{n}` inserts `{3}`, `{n,}` inserts `{3,}`, `{n,m}` inserts `{2,4}`, and `\Q...\E` inserts `\Q.\E`.
- Preserve existing pattern, flags, text, source mode, and saved-entry link.
- Use the end of the input when it has never been focused.
- Follow existing branch naming, Java documentation, PR template, and Spotless formatting.

## Review Focus

- Mid-pattern and selected text: insert without replacing either side or the selection.
- Never-focused field: append rather than insert at zero.
- Repeated token clicks: advance the cursor after each insertion.
- Filtered cards: retain working token actions and insertion examples.
- Keyboard use: tokens are buttons accessible with Tab and Enter/Space.

### Task 1: Wire token actions and preserve cursor behavior

**Files:** Modify ReferenceCategoryCard.java, ReferenceController.java, ShellController.java, theme-light.css, and WorkspaceController.java only if real cursor checks expose a gap. Add ReferenceTokenInsertionTest.java and a shared JavaFX test helper if toolkit startup requires one.

**Interfaces:** ReferenceController.setWorkspace(WorkspaceContract, Runnable); ReferenceCategoryCard(ReferenceCategory, Consumer<String>); reuse WorkspaceContract.insertToken(String).

- [x] Write integration tests for mid-pattern insertion, selection preservation, never-focused fallback, all four bundled placeholders, repeated clicks, filtered cards, and Workspace navigation.
- [x] Run the tests against the current implementation and confirm failure because tokens have no action.
- [x] Replace token labels with styled buttons and wire the controller through the shell; choose insert when present, otherwise token.
- [x] Verify the real Workspace cursor behavior and fix any issue needed for REF-4.
- [x] Run the full Maven verification, including opt-in JavaFX tests on macOS; inspect the resulting layout.
- [x] Review the branch diff, commit the implementation, and prepare the PR description with actual validation results.

## Verification record

- Integration tests first failed against token labels, then passed after wiring real buttons.
- Review found missing Enter activation on macOS and two first-focus cursor cases. Each behavior received a failing regression test before its fix.
- A second review caught never-focused insertion after loading another saved pattern. The new regression failed with `+abc` instead of `abc+` before the fix.
- Desktop integration tests run on Linux with a display and opt-in on macOS; Windows is skipped so its APPDATA storage is never touched by the fixture.
- Final independent review: no actionable findings.
- Full `./mvnw -o verify -Dregez.fx.tests=true`: 536 tests, zero failures/errors, one Linux-only startup test skipped on macOS.
- Visual inspection: Reference screen at normal and minimum window sizes, with wrapping meanings and focus/hover styles.

- Post-PR review reproduced focus loss resetting the caret before the Reference tab action. The cursor listener now ignores unfocused resets, and every Reference navigation test transfers focus before firing the action.
- Opt-in macOS focus checks bring their test window forward before requesting focus. The complete suite passes with all seven UI tests enabled.
