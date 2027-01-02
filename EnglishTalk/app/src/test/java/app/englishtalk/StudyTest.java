package app.englishtalk;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class StudyTest {
    @Test public void everyLevelAndDayHasFiveCards() {
        assertEquals(6, Study.lastDay());
        for (int level = 0; level < Expressions.LEVELS.length; level++) {
            for (int day = 1; day <= 6; day++) {
                assertEquals(5, Study.cards(level, day, Collections.emptySet()).size());
            }
        }
    }

    @Test public void reviewIncludesEveryLevel() {
        Set<String> marks = new HashSet<>(Arrays.asList("My bad.", "It slipped my mind."));
        assertEquals(2, Study.cards(0, Study.REVIEW, marks).size());
    }

    @Test public void expandedContractionsStillMatch() {
        assertTrue(Study.matches("I don't feel well.", Arrays.asList("I do not feel well")));
        assertTrue(Study.matches("We're on the same page.", Arrays.asList("we are on the same page")));
        assertTrue(Study.matches("I've been there.", Arrays.asList("I have been there")));
        assertTrue(Study.matches("I'll take it.", Arrays.asList("I will take it")));
    }

    @Test public void expressionsAreUnique() {
        Set<String> seen = new HashSet<>();
        for (Expression e : Expressions.ALL) assertTrue(e.english, seen.add(e.english));
    }

    @Test public void reviewShowsOnlyMarked() {
        Set<String> marks = Collections.singleton("My bad.");
        assertEquals("My bad.", Study.cards(0, Study.REVIEW, marks).get(0).english);
        assertEquals(1, Study.cards(0, Study.REVIEW, marks).size());
    }

    @Test public void matchingIgnoresPunctuationAndContractions() {
        assertTrue(Study.matches("How's it going?", Arrays.asList("how is it going")));
        assertTrue(Study.matches("I'd love to, but I can't.", Arrays.asList("I would love to but I cannot")));
        assertTrue(Study.matches("I’m good.", Arrays.asList("nope", "I'm good")));
        assertFalse(Study.matches("I'm not sure.", Arrays.asList("I'm sure")));
    }
}
