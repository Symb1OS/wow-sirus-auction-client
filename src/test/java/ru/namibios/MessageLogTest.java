package ru.namibios;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageLogTest {

    @Test
    void text_keepsTheMessagesOldestFirst() {
        MessageLog log = new MessageLog(10);

        log.add("first");
        log.add("second");

        assertEquals("first" + System.lineSeparator() + "second", log.text());
    }

    @Test
    void text_isEmpty_beforeTheFirstMessage() {
        assertTrue(new MessageLog(10).text().isEmpty());
    }

    @Test
    void add_dropsTheOldestMessages_whenTheLimitIsReached() {
        MessageLog log = new MessageLog(2);

        log.add("first");
        log.add("second");
        log.add("third");

        assertEquals("second" + System.lineSeparator() + "third", log.text());
    }

    @Test
    void add_dropsWholeMessages_howeverManyRowsTheyTakeInTheView() {
        // The reason the limit counts messages: the view wraps a long message over several rows, so a
        // limit counted in rows would keep fewer messages than asked for and would leave a fragment of
        // the oldest one behind.
        String longMessage = "Цены — ошибка: ".repeat(100);
        MessageLog log = new MessageLog(2);

        log.add(longMessage);
        log.add("second");
        log.add("third");

        assertEquals("second" + System.lineSeparator() + "third", log.text());
        assertFalse(log.text().contains("Цены"));
    }

    @Test
    void constructor_rejectsALimitThatWouldKeepNothing() {
        assertThrows(IllegalArgumentException.class, () -> new MessageLog(0));
    }
}
