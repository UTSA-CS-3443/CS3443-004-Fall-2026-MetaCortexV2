package com.regez.core.matching;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

public interface MatchService {

    Pattern compilePattern(String regex, int flags);

    List<MatchResult> findMatches(String regex, String text, int flags);
}
