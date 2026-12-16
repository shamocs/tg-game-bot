package commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextsTest {

    private final Texts texts = new Texts();

    @Test
    void helpOnKnownCommands() {
        assertEquals(texts.getHelpHelp(), texts.getHelpOn("help"));
        assertEquals(texts.getHelpAbout(), texts.getHelpOn("about"));
        assertEquals(texts.getHelpAuthors(), texts.getHelpOn("authors"));
    }

    @Test
    void helpOnUnknownCommand() {
        assertEquals("Нет справки по команде play", texts.getHelpOn("play"));
    }

    @Test
    void mainTextsAreFilled() {
        assertTrue(texts.getAbout().contains("/help"));
        assertTrue(texts.getAuthors().contains("Кб-202"));
        assertTrue(texts.getHelp().contains("/about"));
    }
}
