package com.regez.core.matching;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Stub implementation of MatchService that returns
 *          canned data for screens to build against before
 *          the real implementation exists.
 */
public class StubMatchService implements MatchService {

    @Override
    public Pattern compilePattern(String regex, int flags) {
        return Pattern.compile(regex, flags);
    }

    @Override
    public MatchServiceResult findMatches(String regex, String text, int flags) {
        if (regex == null || regex.isEmpty()) {
            return MatchServiceResult.empty();
        }

        Pattern pattern;
        try {
            pattern = compilePattern(regex, flags);
        } catch (PatternSyntaxException e) {
            return MatchServiceResult.error(e.getDescription(), e.getIndex());
        }

        Matcher matcher = pattern.matcher(text);
        List<MatchInfo> matches = new ArrayList<>();

        while (matcher.find()) {
            matches.add(new MatchInfo(matcher.start(), matcher.end(), matcher.group()));
        }

        return MatchServiceResult.success(matches, matches.size());
    }
}
