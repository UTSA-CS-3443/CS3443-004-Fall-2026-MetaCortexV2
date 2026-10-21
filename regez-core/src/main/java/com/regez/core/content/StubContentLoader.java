package com.regez.core.content;

import java.util.List;

public class StubContentLoader implements ContentLoader {

    @Override
    public List<Lesson> loadLessons() {
        return List.of(
                new Lesson("lesson-1", "Introduction to Regex", "Learn how regular expressions match text.", "\\d+"),
                new Lesson(
                        "lesson-2", "Character Classes", "Learn how to match different character types.", "[a-zA-Z]+"),
                new Lesson("lesson-3", "Quantifiers", "Learn how to match repeated characters.", "a+"));
    }

    @Override
    public List<ReferenceToken> loadReferenceTokens() {
        return List.of(
                new ReferenceToken("\\d", "Matches a digit.", "\\d+"),
                new ReferenceToken("\\w", "Matches a word character.", "\\w+"),
                new ReferenceToken(".", "Matches any character except line terminators by default.", "a.b"));
    }
}
