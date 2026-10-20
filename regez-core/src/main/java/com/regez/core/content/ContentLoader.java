package com.regez.core.content;

import java.util.List;

public interface ContentLoader {

    List<Lesson> loadLessons();

    List<ReferenceToken> loadReferenceTokens();
}
