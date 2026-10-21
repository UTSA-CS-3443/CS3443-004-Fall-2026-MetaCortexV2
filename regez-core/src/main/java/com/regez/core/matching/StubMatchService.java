package com.regez.core.matching;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

public class StubMatchService implements MatchService {

    @Override
    public Pattern compilePattern(String regex, int flags) {
        return Pattern.compile(regex, flags);
    }

    @Override
    public List<MatchResult> findMatches(String regex, String text, int flags) {

        List<MatchResult> matches = new ArrayList<>();

        Pattern pattern = compilePattern(regex, flags);
        var matcher = pattern.matcher(text);

        while (matcher.find()) {
            matches.add(matcher.toMatchResult());
        }

        return matches;
    }
}
