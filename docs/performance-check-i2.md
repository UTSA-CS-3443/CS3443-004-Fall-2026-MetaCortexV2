
# I-2: Performance Check

## Issue Information

- Issue: #95
- Project: RegEz
- Branch: feature/i2-performance-check
- Baseline commit: c4ed913
- Testing dates: December 1-3, 2026

## 1. Objective

Evaluate RegEz against the following performance requirements:

- G1 highlight updates within 250 ms of the last keystroke.
- Scan 1,000 small source files in less than 3 seconds.
- Smooth scrolling of a 2 MB file in the content view.
- Maintain UI responsiveness during a runaway regex timeout.
- Record performance measurements and testing environment details.

## 2. Testing Environment

| Component | Specification |
|---|---|
| Manufacturer | ASUSTeK COMPUTER INC. |
| Model | ROG Zephyrus G14 GA402RJ |
| Processor | AMD Ryzen 9 6900HS |
| Physical CPU cores | 8 |
| Logical processors | 16 |
| Available physical memory | 15.23 GiB |
| Operating system | Windows 11 Home (64-bit) |
| OS build | 26300 |
| Java version | OpenJDK 21.0.2 |
| Maven version | Apache Maven 3.8.5 |
| Development environment | IntelliJ IDEA |

## 3. Performance Results

### G1: Highlight Update Performance

**Requirement:** Highlight updates within 250 ms, including the
150 ms debounce period.

A 100 KB text dataset was tested using the regex patterns
`alpha` and `beta`. Temporary timing instrumentation in
WorkspaceController.java measured scheduling, background
matching, and result application.

| Metric | Initial tests | Additional tests |
|---|---:|---:|
| Recorded updates | 27 | 33 |
| Updates within 250 ms | 23 | 33 |
| Updates exceeding 250 ms | 4 | 0 |
| Minimum response time | 158.85 ms | 154.98 ms |
| Maximum response time | 756.70 ms | 216.60 ms |
| Success rate | 85.19% | 100% |

Original measurements:

- Total successful updates: 56/60 (93.33%).
- Final 53 consecutive updates met the performance target.
- Four updates exceeded the target: 756.70, 353.60,
  366.95, and 302.02 ms.
- A separate restart observation recorded 703.23 ms
  under unconfirmed test conditions.

Final reported retesting:

| Metric | Result |
|---|---:|
| Successful G1 tests | 34/34 |
| Minimum response time | 154.63 ms |
| Maximum response time | 179.35 ms |
| Successful cold-start tests | 17/17 |

**Result: PASS ON RETEST.**

All reported final retests passed. Earlier latency exceptions
remain documented. Individual final retest timings are not
included, and physical rendering latency was not measured.

### Folder Scanning Performance

**Requirement:** Scan 1,000 small source files in under 3 seconds.

A directory containing 1,000 small Java source files was
scanned five times. Temporary timing instrumentation in
FolderScanCoordinator.java recorded scan durations.

| Trial | Files scanned | Duration | Result |
|---|---:|---:|---|
| 1 | 1,000 | 981.75 ms | PASS |
| 2 | 1,000 | 638.54 ms | PASS |
| 3 | 1,000 | 578.27 ms | PASS |
| 4 | 1,000 | 558.91 ms | PASS |
| 5 | 1,000 | 557.46 ms | PASS |

- Average duration: 662.99 ms.
- Maximum duration: 981.75 ms.
- Success rate: 100% (5/5).
- Additional 1,000-file scanning retest: PASS.

**Result: PASS.**

All five instrumented scans completed in less than one second.
Measurements exclude worker queue time and subsequent regex
matching. Individual final retest timings were not recorded.

### Large-File Scrolling Performance

**Requirement:** Smooth scrolling of a 2 MB file.

Files containing 2,097,152 bytes and 2,000,000 bytes were
tested manually in the Workspace.

| Test | Result |
|---|---|
| File loading | PASS |
| Slow scrolling | PASS |
| Rapid downward scrolling | PASS |
| Rapid upward scrolling | PASS |
| Scrollbar dragging | PASS |
| Regex matching during retesting | PASS |
| Application responsiveness | PASS |

**Result: PASS.**

Both large-file scrolling tests passed without reported
freezing or unexpected errors. Scrolling was assessed manually;
frame rates were not measured.

A separate Folder mode selected-match highlighting issue was
identified during initial testing and remains unresolved.

### Runaway Regex Timeout

**Requirement:** Maintain UI responsiveness during the
approximately two-second regex timeout.

Regex pattern:

    (a+)+\1$

Test inputs:

- 30 lowercase a characters followed by b.
- 10,000 lowercase a characters followed by an exclamation mark.

| Test | Result |
|---|---|
| Timeout or complexity warning displayed | PASS |
| User interface remained responsive | PASS |
| No application freezing | PASS |
| No application crashes | PASS |
| Normal matching resumed using a+ | PASS |

The automated catastrophic regex timeout test completed
in 2.099 seconds, including test execution overhead.

**Result: PASS.**

Both manual tests passed. The exact timeout duration of the
final manual retest was not independently measured.

## 4. Automated Testing and Build Verification

| Test class | Tests | Failures | Errors |
|---|---:|---:|---:|
| MatchServiceTest | 60 | 0 | 0 |
| TimeoutCharSequenceTest | 8 | 0 | 0 |
| Total | 68 | 0 | 0 |

Final verification command:

    .\mvnw.cmd verify

| Verification | Result |
|---|---|
| Spotless formatting | PASS |
| Source compilation | PASS |
| Test compilation | PASS |
| RegEz parent project | SUCCESS |
| regez-core | SUCCESS |
| regez-app | SUCCESS |
| Maven verification | BUILD SUCCESS |

An initial clean verification encountered a temporary Java
module initialization error. Subsequent verification succeeded
without skipping tests. The underlying cause was not established.

All temporary performance timing instrumentation was removed.

## 5. Known Issues and Limitations

- Four original G1 highlight updates exceeded 250 ms.
  Final reported retesting passed, but the original cause
  was not established.
- Folder mode selected-match highlighting failed during
  initial testing on both small and large files.
- Scrolling with visible selected-match highlights in Folder
  mode could not be conclusively verified.
- Scrolling and UI responsiveness were evaluated manually.
- Performance measurements were conducted on one machine
  and may vary across different hardware.

Separate follow-up investigation is recommended for initial
highlight latency and Folder mode selected-match highlighting.

## 6. Final Results

| Requirement | Observed performance | Status |
|---|---|---|
| G1 highlight updates within 250 ms | Final reported range: 154.63-179.35 ms | PASS ON RETEST |
| Cold-start performance | 17/17 reported successful tests | PASS ON RETEST |
| Scan 1,000 files in under 3 seconds | Average: 662.99 ms | PASS |
| Smooth scrolling of a 2 MB file | Responsive during manual testing | PASS |
| Runaway regex timeout | Responsive UI; automated test: 2.099 seconds | PASS |
| Targeted automated regression tests | 68/68 passed | PASS |
| Final Maven verification | BUILD SUCCESS | PASS |
| Performance documentation | Recorded in repository | COMPLETE |

## 7. Conclusion

All four primary performance requirements passed during the
reported final retesting. Folder scanning performed well below
the required three-second limit, large-file scrolling remained
responsive, and runaway regex handling did not freeze the UI.

All 68 targeted regression tests passed, temporary instrumentation
was removed, and final Maven verification succeeded.

Earlier highlight latency exceptions and the unresolved Folder
mode highlighting issue remain documented for transparency and
future investigation.

This report records the performance results for issue #95.
