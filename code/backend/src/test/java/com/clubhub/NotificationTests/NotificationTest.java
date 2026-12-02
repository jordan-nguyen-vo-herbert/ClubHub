package com.clubhub.NotificationTests;

import com.clubhub.StudentTests.SampleStudents;
import com.clubhub.StudentTests.SampleStudents.StudentData;
import com.clubhub.entities.Notification;
import com.clubhub.entities.NotificationType;
import com.clubhub.entities.Student;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the message limit in the Notification constructor (FR-005-06): a message longer than
 * Notification.MAX_MESSAGE_LENGTH (500) is cut to fit the database column, and one at or under the limit is kept whole.
 * Boundary values: one character over the limit, exactly at it, and one character under it.
 * Plain JUnit with no Spring or database, because the constructor doesn't need either.
 */
public class NotificationTest {

    private static final int LIMIT = Notification.MAX_MESSAGE_LENGTH;

    private Student recipient;

    @BeforeEach
    public void createRecipient() {
        // Butch from the shared sample students. The constructor only stores the recipient, so it isn't saved
        StudentData butch = SampleStudents.ALL.get(0);
        recipient = new Student(butch.studentNumber(), butch.firstName(), butch.lastName(), butch.email(),
                butch.major(), null, null, butch.password());
    }

    @Test
    public void messageOverTheLimitIsCutTo500() {
        // The test only proves something if the message really is one character over the limit
        assertEquals(LIMIT + 1, HAMLET_OPENING.length(), "HAMLET_OPENING should be 501 characters");

        Notification notification = new Notification(recipient, NotificationType.EVENT_CREATED, HAMLET_OPENING, "/clubs/1");

        assertEquals(LIMIT, notification.getMessage().length());
        // The start is kept and character 501 is dropped. Keeping the end instead would start at "CT I" and fail here
        assertEquals(HAMLET_OPENING.substring(0, LIMIT), notification.getMessage());
    }

    @Test
    public void messageAtTheLimitIsKeptWhole() {
        assertKeptWhole("a".repeat(LIMIT));
    }

    @Test
    public void messageUnderTheLimitIsKeptWhole() {
        assertKeptWhole("a".repeat(LIMIT - 1));
    }

    // Creates a notification with this message and checks the message comes back unchanged
    private void assertKeptWhole(String message) {
        Notification notification = new Notification(recipient, NotificationType.EVENT_CREATED, message, "/clubs/1");
        assertEquals(message, notification.getMessage());
    }

    // The first 501 characters of the play, from "ACT I", in Project Gutenberg eBook #1524 (public domain):
    // https://www.gutenberg.org/ebooks/1524. Each line break counts as one character. Character 501 is the space
    // after "Not": a text block deletes spaces at the end of a line, so it's written as \s, which is kept
    private static final String HAMLET_OPENING = """
            ACT I

            SCENE I. Elsinore. A platform before the Castle.


            Enter Francisco and Barnardo, two sentinels.

            BARNARDO.
            Who’s there?

            FRANCISCO.
            Nay, answer me. Stand and unfold yourself.

            BARNARDO.
            Long live the King!

            FRANCISCO.
            Barnardo?

            BARNARDO.
            He.

            FRANCISCO.
            You come most carefully upon your hour.

            BARNARDO.
            ’Tis now struck twelve. Get thee to bed, Francisco.

            FRANCISCO.
            For this relief much thanks. ’Tis bitter cold,
            And I am sick at heart.

            BARNARDO.
            Have you had quiet guard?

            FRANCISCO.
            Not\s""";
}
