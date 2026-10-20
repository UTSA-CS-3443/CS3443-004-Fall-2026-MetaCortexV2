# RegEz F-5

A benchmark for RichTextFX using 100KB and 2MB sample files for sampling regex time to complete and recolor time to complete.
Written by Jacob Hauck on 10/20/2026.

## Writeup
### Go
* The times were far within the acceptable range
* The felt-lag was minimal for the 100KB file, and moderate for the 2MB file.
* Visible-only-line-coloring was not required to stay within the proposed times for both the 100KB and 2MB file.
* Changes (using visible-only-coloring or limits to file size) may be needed once the project has to handle multiple windows and more complex coloring

### Benchmark Info
* All files were excerpts from Alice in Wonderland from [Project Gutenberg](https://www.gutenberg.org/files/11/11-h/11-h.htm)
* Parts of the text were copied until the size on disk for the text files was within a small error range of desired
    * 100KB Bench File: 99.8 KB (102,282 bytes)
    * 2MB Bench File  : 1.95 MB (2,048,484 bytes)

### Times
Times were collected using the regex pattern ```\bthe\b``` to search for the word "the" with word-breaks on either side\

#### 100KB from scratch (no highlighting applied yet)
| Iteration | Regex Time (ms) | Recolor Time (ms) |
  |---|---|---|
| 1 | 0.003 | 15.466 |
| 2 | 0.003 | 10.390 |
| 3 | 0.003 | 14.212 |


#### 100KB from highlighting (previous highlighting applied, pattern changed. Achieved by removing ```\b``` from the end of the pattern or removing characters)
| Iteration | Regex Time (ms) | Recolor Time (ms) |
  |---|---|---|
| 1 | 0.003 | 9.081 |
| 2 | 0.003 | 8.306 |
| 3 | 0.003 | 5.171 |

#### 2MB from scratch (no highlighting applied yet)
| Iteration | Regex Time (ms) | Recolor Time (ms) |
  |---|---|---|
| 1 | 0.006 | 43.864 |
| 2 | 0.002 | 46.854 |
| 3 | 0.003 | 57.093 |


#### 2MB from highlighting (previous highlighting applied, pattern changed. Achieved by removing ```\b``` from the end of the pattern or removing characters)
| Iteration | Regex Time (ms) | Recolor Time (ms) |
  |---|---|---|
| 1 | 0.008 | 34.899 |
| 2 | 0.002 | 48.395 |
| 3 | 0.002 | 29.702 |