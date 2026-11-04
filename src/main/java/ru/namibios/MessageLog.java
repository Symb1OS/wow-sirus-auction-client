package ru.namibios;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The status log of the client window: the messages that were reported, oldest first, capped so that a
 * long session cannot grow the view without bound.
 *
 * The cap counts messages, not display rows. The view wraps a long message to the width of the window,
 * whereas a {@code JTextArea} reports the rows it is displayed in - counting those would drop more
 * messages than intended on a narrow window and would cut the oldest one in half mid-sentence.
 */
public class MessageLog {

    private final int limit;
    private final Deque<String> messages = new ArrayDeque<>();

    public MessageLog(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("A log keeps at least one message, got limit " + limit);
        }
        this.limit = limit;
    }

    /** Adds a message, dropping the oldest ones once the limit is reached. */
    public void add(String message) {
        messages.addLast(message);
        while (messages.size() > limit) {
            messages.removeFirst();
        }
    }

    /** The messages kept, oldest first, one per line; empty before the first one. */
    public String text() {
        return String.join(System.lineSeparator(), messages);
    }
}
