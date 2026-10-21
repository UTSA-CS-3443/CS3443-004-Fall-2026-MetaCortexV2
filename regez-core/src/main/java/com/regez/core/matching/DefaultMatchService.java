package com.regez.core.matching;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Purpose: Real implementation of MatchService that compiles
 *          patterns, finds all matches with Matcher.find(),
 *          and enforces the 10,000 stored-match cap.
 */
public class DefaultMatchService implements MatchService {

    private static final String EMPTY_MATCH_LABEL = "(empty match)";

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
        List<MatchInfo> stored = new ArrayList<>();
        long totalCount = 0;
        int maxStored = MatchServiceResult.getMaxStoredMatches();

        while (matcher.find()) {
            totalCount++;
            if (stored.size() < maxStored) {
                int start = matcher.start();
                int end = matcher.end();
                String matched = (start == end) ? EMPTY_MATCH_LABEL : matcher.group();
                stored.add(new MatchInfo(start, end, matched));
            }
        }

        return MatchServiceResult.success(stored, totalCount);
    }
}
