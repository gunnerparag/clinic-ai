package com.example.clinicai.chat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ConversationIdTest {

    @Test void fitsColumnAndIsolatesUsers() {
        String a = ChatService.conversationId("patient1", "session-1");
        String b = ChatService.conversationId("patient2", "session-1");
        assertEquals(36, a.length());
        assertNotEquals(a, b);                       // same session id, different users -> different memory
        assertEquals(a, ChatService.conversationId("patient1", "session-1"));
    }
}
