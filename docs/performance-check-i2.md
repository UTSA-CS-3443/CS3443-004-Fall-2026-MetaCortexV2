# I-2: Performance Check

## Issue Information

- Issue: #95
- Project: RegEz
- Branch: feature/i2-performance-check
- Baseline commit: c4ed913
- Testing dates: December 1-2, 2026

## 1. Objective

The purpose of this performance check is to evaluate RegEz against
the performance requirements specified in issue #95.

Testing focuses on the following requirements:

- G1 highlight updates within 250 milliseconds of the last keystroke.
- Scanning 1,000 small source files in less than three seconds.
- Smooth scrolling of a 2 MB file in the content view.
- Maintaining UI responsiveness during a runaway regex timeout.
- Recording performance measurements and testing environment details.

## 2. Testing Environment

All performance measurements and manual tests were conducted on
the following machine.

| Component | Specification |
|---|---|
| Manufacturer | ASUSTeK COMPUTER INC. |
| Model | ROG Zephyrus G14 GA402RJ |
| Processor | AMD Ryzen 9 6900HS with Radeon Graphics |
| Physical CPU cores | 8 |
| Logical processors | 16 |
| Physical memory reported | 15.23 GiB |
| Operating system | Microsoft Windows 11 Home |
| OS architecture | 64-bit |
| OS version | 10.0.26300 |
| OS build | 26300 |
| Java version | OpenJDK 21.0.2 |
| Maven version | Apache Maven 3.8.5 |

The application was built and executed locally using the Maven
wrapper and IntelliJ IDEA.

## 3. Test Data

The following test datasets were generated locally outside the
project repository.

| Dataset | Size or quantity |
|---|---:|
| Text highlighting dataset | 102,400 bytes |
| Small Java source files | 1,000 files |
| Large text file | 2,097,152 bytes |

The 100 KB text dataset contained repeated text with the words
alpha, beta, and gamma.

The folder scanning dataset contained 1,000 small Java source
files with simple class declarations, integer attributes, and
getter methods.

The 2 MB text file contained repeated text with the words
alpha, beta, and gamma.

All dataset sizes and file counts were verified using PowerShell
before testing.

## 4. G1: Highlight Update Performance

### Requirement

Highlight updates should complete within 250 milliseconds of
the last keystroke, including the 150-millisecond debounce period
and approximately 100 milliseconds for processing and updating
the results.

### Methodology

A 100 KB text dataset was loaded into the Workspace in Text mode.

Temporary timing instrumentation was added to
WorkspaceController.java using System.nanoTime().

Timing began when a match was scheduled and ended after
the matching result was applied to the interface.

The regex patterns alpha and beta were used to exercise
highlight updates.

The measurements include debounce, background matching, and
result application. Physical screen rendering latency was not
independently measured.

### Initial Measurements

All values are in milliseconds.

| Update | Time | Update | Time | Update | Time |
|---:|---:|---:|---:|---:|---:|
| 1 | 756.70 | 10 | 169.70 | 19 | 164.44 |
| 2 | 353.60 | 11 | 244.94 | 20 | 231.64 |
| 3 | 366.95 | 12 | 172.27 | 21 | 165.93 |
| 4 | 183.90 | 13 | 165.02 | 22 | 181.49 |
| 5 | 172.42 | 14 | 162.13 | 23 | 171.82 |
| 6 | 180.11 | 15 | 181.30 | 24 | 160.31 |
| 7 | 302.02 | 16 | 158.85 | 25 | 166.27 |
| 8 | 167.48 | 17 | 249.69 | 26 | 162.31 |
| 9 | 171.31 | 18 | 166.56 | 27 | 205.67 |

### Additional Measurements

All values are in milliseconds.

| Update | Time | Update | Time | Update | Time |
|---:|---:|---:|---:|---:|---:|
| 28 | 155.60 | 39 | 167.71 | 50 | 154.98 |
| 29 | 216.60 | 40 | 160.94 | 51 | 164.30 |
| 30 | 157.76 | 41 | 162.21 | 52 | 169.81 |
| 31 | 165.73 | 42 | 166.12 | 53 | 167.98 |
| 32 | 159.44 | 43 | 170.09 | 54 | 158.27 |
| 33 | 163.87 | 44 | 170.37 | 55 | 159.21 |
| 34 | 167.43 | 45 | 169.33 | 56 | 170.00 |
| 35 | 195.62 | 46 | 162.40 | 57 | 166.83 |
| 36 | 168.36 | 47 | 158.36 | 58 | 156.70 |
| 37 | 167.54 | 48 | 165.00 | 59 | 165.88 |
| 38 | 174.65 | 49 | 160.29 | 60 | 169.08 |

### Results

| Metric | Initial measurements | Additional measurements |
|---|---:|---:|
| Recorded updates | 27 | 33 |
| Updates within 250 ms | 23 | 33 |
| Updates exceeding 250 ms | 4 | 0 |
| Minimum | 158.85 ms | 154.98 ms |
| Maximum | 756.70 ms | 216.60 ms |
| Success rate | 85.19% | 100% |

Across the 60 recorded updates, 56 completed within the required
250 milliseconds, resulting in an overall success rate of 93.33%.

The final 53 consecutive updates in these two measurement sets
completed within the performance target.

An additional highlight update of 703.23 milliseconds was
observed after restarting the application for folder scanning
tests. This observation is recorded separately because the same
controlled 100 KB test conditions were not confirmed.

### Assessment

PARTIALLY MET - PERFORMANCE EXCEPTIONS IDENTIFIED.

The warmed-up application consistently met the 250-millisecond
requirement. However, several initial-session updates exceeded
the target.

Application initialization, JVM warm-up, or initial content
processing may contribute to these delays, but their exact
cause was not established.

The strict 250-millisecond requirement was therefore not met
for every recorded update.

Further investigation of initial-session highlight latency
is recommended.

## 5. Folder Scanning Performance

### Requirement

Scan 1,000 small source files in less than three seconds.

### Methodology

A directory containing 1,000 small Java source files was
generated locally.

Temporary timing instrumentation was added to
FolderScanCoordinator.java using System.nanoTime().

Timing began when the background scan started and ended after
the scan-finished callback completed.

The test was performed five times, including the initial scan
and four subsequent scans.

### Results

| Trial | Files scanned | Duration (ms) | Result |
|---:|---:|---:|---|
| 1 | 1,000 | 981.75 | PASS |
| 2 | 1,000 | 638.54 | PASS |
| 3 | 1,000 | 578.27 | PASS |
| 4 | 1,000 | 558.91 | PASS |
| 5 | 1,000 | 557.46 | PASS |

| Metric | Result |
|---|---:|
| Required maximum | 3,000 ms |
| Minimum | 557.46 ms |
| Maximum | 981.75 ms |
| Average | 662.99 ms |
| Successful trials | 5/5 |
| Success rate | 100% |

### Assessment

PASS.

All five instrumented folder scans completed in less than
one second.

The average scan duration was approximately 0.663 seconds,
which is approximately 22.1% of the allowed three-second
time limit.

The measurement includes scanning and the scan-finished
callback but excludes background worker queue time and
subsequent regex matching.

## 6. Large-File Scrolling Performance

### Requirement

A 2 MB file should scroll smoothly in the content view.

### Methodology

A text file containing exactly 2,097,152 bytes was opened
in Workspace Folder mode.

Scrolling responsiveness and regex highlighting were
evaluated manually.

Additional diagnostic testing was performed using a small
Java source file to determine whether the observed highlighting
issue was specific to large files.

### Basic Scrolling Results

| Test | Result |
|---|---|
| File loaded successfully | PASS |
| Slow scrolling | PASS |
| Rapid downward scrolling | PASS |
| Rapid upward scrolling | PASS |
| Scrollbar dragging | PASS |

### Additional Highlighting Tests

| Test | Result |
|---|---|
| Automatic visible highlighting using alpha | Not observed |
| Automatic visible highlighting using beta | Not observed |
| Selected-match highlighting on a small Java file | FAIL |
| Selected-match highlighting on the 2 MB file | FAIL |
| Moving between highlighted matches | BLOCKED |
| Scrolling with highlights enabled | BLOCKED |

### Additional Finding: Folder Mode Highlighting

During large-file testing, the regex patterns alpha and beta
did not produce visible highlights in the content view.

Additional testing was performed using TestFile1.java from
the 1,000-file scanning dataset.

The regex patterns public and class were used to determine
whether the same behavior occurred with a smaller file.

The following results were observed:

| Small-file diagnostic test | Result |
|---|---|
| Folder match counts appeared | PASS |
| Automatic visible highlighting of public | Not observed |
| Automatic visible highlighting of class | Not observed |
| Match rows appeared for the selected file | PASS |

The FileViewPane implementation is designed to mark one
selected match at a time rather than automatically highlight
every match in the file.

Therefore, the absence of automatic highlighting alone
does not establish a functional defect.

Additional selected-match testing was performed to verify
the intended behavior.

| Selected-match diagnostic test | Result |
|---|---|
| Small-file selected match visibly highlighted | FAIL |
| Small-file highlight moves to another selected match | BLOCKED |
| 2 MB file selected match visibly highlighted | FAIL |
| 2 MB file scrolling with visible highlights | BLOCKED |

Selecting individual match rows did not produce visible
highlighting in either the small Java source file or the
2 MB text file.

The observed issue is therefore not limited to large files.

The underlying cause has not been established.

### Assessment

PASS FOR BASIC SCROLLING.

The 2 MB file loaded successfully and remained responsive
during all basic scrolling operations. No scrolling issues
were reported.

However, a separate Folder mode selected-match highlighting
issue was discovered.

Scrolling performance with visible highlights could not be
evaluated because selected-match highlighting did not work
during testing.

Scrolling responsiveness was assessed manually. Frame rates
and rendering latency were not independently measured.

A separate GitHub issue is recommended to investigate and
resolve Folder mode selected-match highlighting.

## 7. Runaway Regex Timeout

### Requirement

The user interface should remain responsive while a runaway
regular expression executes until the approximately
two-second timeout.

### Methodology

The following regular expression was entered into Workspace
Text mode:

`(a+)+\1$`

The input consisted of 30 lowercase a characters followed
by one lowercase b character.

The backreference-based pattern was selected because Java 21
can optimize the original nested repetition example `(a+)+$`,
preventing it from reliably triggering the timeout.

Application responsiveness, timeout warning behavior, and
recovery were evaluated manually.

### Manual Results

| Test | Result |
|---|---|
| Timeout warning displayed | PASS |
| Timeout occurred after approximately two seconds | PASS |
| User interface remained responsive | PASS |
| Application did not crash | PASS |
| Normal matching resumed afterward | PASS |

After the timeout warning appeared, the regex was replaced
with `a+` to verify that normal matching resumed.

The application continued functioning normally.

### Automated Verification

The existing catastrophic regex timeout test was executed
using the following command:

    .\mvnw.cmd -pl regez-core "-Dtest=MatchServiceTest#catastrophicPatternStopsAtTimeoutWithWarning" test

Results:

- Tests run: 1
- Failures: 0
- Errors: 0
- Skipped: 0
- Test execution duration: 2.099 seconds
- Build result: SUCCESS

The broader matching and timeout test classes were executed
using the following command:

    .\mvnw.cmd -pl regez-core "-Dtest=MatchServiceTest,TimeoutCharSequenceTest" test

### Automated Test Results

| Test class | Tests | Failures | Errors | Skipped |
|---|---:|---:|---:|---:|
| MatchServiceTest | 60 | 0 | 0 | 0 |
| TimeoutCharSequenceTest | 8 | 0 | 0 | 0 |
| Total | 68 | 0 | 0 | 0 |

Additional execution results:

- MatchServiceTest execution duration: 3.072 seconds
- TimeoutCharSequenceTest execution duration: 0.078 seconds
- Maven build result: SUCCESS

### Assessment

PASS.

The application displayed the timeout warning, remained
responsive, and successfully resumed normal matching afterward.

The individual automated timeout test completed in
2.099 seconds, including test execution overhead.

This supports the expected approximately two-second timeout
behavior.

UI responsiveness was evaluated manually and was not measured
using an automated JavaFX responsiveness monitor.

## 8. Overall Performance Results

| Requirement | Observed performance | Status |
|---|---|---|
| G1 highlight updates within 250 ms | 154.98-216.60 ms during additional testing | PARTIALLY MET |
| Scan 1,000 files in under 3 seconds | Average of 662.99 ms | PASS |
| Smooth scrolling of a 2 MB file | Responsive during basic manual scrolling tests | PASS |
| Runaway regex timeout and UI responsiveness | Approximately 2 seconds; UI remained responsive | PASS |
| Machine and OS documentation | Fully recorded | COMPLETE |
| Additional finding: Folder mode selected-match highlighting | No visible highlighting on small or large files | FAIL |

### Summary

- Performance requirements fully met: 3 of 4.
- Performance requirements partially met: 1 of 4.
- Additional functional issues identified: 1.
- Automated regression tests passed: 68 of 68.
- Automated test failures: 0.
- Automated test errors: 0.

## 9. Limitations and Recommendations

The following limitations were identified during testing:

- Initial-session highlight updates occasionally exceeded
  the 250-millisecond target.

- The cause of the initial-session delays was not independently
  established.

- Highlight measurements represent recorded update events
  rather than necessarily one event per manual trial.

- Highlight timing used a shared scheduling timestamp.
  Overlapping updates may affect individual measurements.

- Physical display rendering latency was not measured.

- Folder scan measurements exclude background worker queue
  time and subsequent regex matching.

- Large-file scrolling and UI responsiveness were assessed
  manually.

- Folder mode selected-match highlighting failed on both
  small and large files.

- Scrolling performance with visible highlights could not
  be evaluated because of the highlighting failure.

- The underlying cause of the Folder mode highlighting issue
  has not been established.

- All measurements were conducted on one laptop and may
  differ on other hardware.

### Recommendations

1. Investigate initial-session highlight latency to determine
   why some updates exceed the 250-millisecond requirement.

2. Create a separate GitHub issue to investigate Folder mode
   selected-match highlighting.

3. Repeat large-file scrolling tests with visible highlights
   after the highlighting issue has been resolved.

4. Consider repeating performance measurements on additional
   machines to establish a broader performance baseline.

5. Consider adding automated performance measurements to
   future regression testing.

## 10. Conclusion

RegEz demonstrated strong performance during the I-2
performance evaluation.

Folder scanning, basic large-file scrolling, and runaway
regex timeout handling met their respective requirements
under the tested conditions.

All five folder scans completed in less than one second,
significantly outperforming the required three-second limit.

Highlight update performance in Text mode consistently met
the target during warmed-up testing, although the strict
250-millisecond requirement was not satisfied by every
recorded update.

An additional functional issue was discovered in Folder mode.
Match counts and match rows appeared, but selected matches
were not visibly highlighted in the content view.

This behavior was reproduced using both small and large files.

All 68 automated matching and timeout regression tests
passed without failures or errors.

Further investigation is recommended for initial-session
highlight latency and Folder mode selected-match highlighting.

These findings provide a documented performance baseline
and identify opportunities for future improvements.

This performance report records the results of issue #95.
The identified functional and performance issues are
recommended for separate follow-up investigation.