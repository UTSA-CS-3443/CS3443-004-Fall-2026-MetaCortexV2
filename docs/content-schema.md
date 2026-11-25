# Content File Schema

This document describes the JSON format for lesson and reference content files.
All field names use hyphens. Optional fields should be omitted entirely when they do not apply. The loader treats an explicit `null` the same as an omitted field, and rejects an empty or blank string so a typo cannot show an empty hint or insert nothing on click.

## Lesson file

Location: `regez-core/src/main/resources/com/regez/core/content/lessons/lesson-NN-topic.json`

### Top-level fields

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `schema-version` | integer | yes | Always `1`. |
| `id` | string | yes | `"lesson-NN"` matching the file name prefix. |
| `title` | string | yes | Display title (e.g. "Literals"). |
| `explanation` | string | yes | 2–4 sentence explanation shown to the learner. |
| `exercises` | array | yes | One or more exercise objects. |

### Exercise object

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `id` | string | yes | `"N.M"` format (lesson number dot exercise number). Unique across all lessons, since saved progress is keyed by exercise id. |
| `title` | string | yes | Short name. |
| `prompt` | string | yes | Instruction shown to the learner. |
| `match-mode` | string | yes | `"find"` or `"full"`. See below. |
| `should-match` | array | yes | 1+ test-string objects the pattern must match. |
| `should-not-match` | array | yes | 1+ test-string objects the pattern must not match. |
| `hint` | string | no | Hint shown on request. Omit if not applicable. |
| `solution` | string | yes | Draft solution (for build tests, never shown to learner). |
| `solution-note` | string | no | Why the solution works. Omit if not applicable. |

**match-mode:**
- `"find"` — pattern must appear somewhere in the string (`Matcher.find()`).
- `"full"` — pattern must cover the entire string (`Matcher.matches()`).

### Test-string object

| Field | Type | Required | Notes |
|-------|------|----------|-------|
| `string` | string | yes | May be empty, to test the empty input. |
| `failure-message` | string | yes | Must not be blank. |

**Special characters:** line breaks as `\n`, literal backslashes as `\\`, tabs as `\t` in JSON. Leading/trailing whitespace is significant.

## Reference file

Location: `regez-core/src/main/resources/com/regez/core/content/reference.json`

### Top-level fields

| Field | Type | Required |
|-------|------|----------|
| `schema-version` | integer | yes |
| `categories` | array | yes, with at least one category |

### Category object

| Field | Type | Required |
|-------|------|----------|
| `category` | string | yes |
| `tokens` | array | yes |

### Token object

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `token` | string | yes | The regex token as displayed. |
| `meaning` | string | yes | One-line description. |
| `insert` | string | no | Snippet inserted on click. Omit when the token inserts itself literally; the UI falls back to the `token` value. |
