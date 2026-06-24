package com.nextalk.db;

import com.nextalk.model.Chat;
import com.nextalk.model.Message;
import com.nextalk.model.MessageStatus;
import com.nextalk.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MessageRepositoryTest extends BaseDbTest {

    private UserRepository userRepo;
    private ChatRepository chatRepo;
    private MessageRepository msgRepo;

    private int aliceId;
    private int bobId;
    private int chatId;

    @BeforeEach
    void setUp() throws Exception {
        userRepo = new UserRepository(db);
        chatRepo = new ChatRepository(db);
        msgRepo  = new MessageRepository(db);

        var conn = db.acquire();
        try (var st = conn.createStatement()) {
            st.execute("DELETE FROM messages; DELETE FROM chats; DELETE FROM users;");
        } finally {
            db.release(conn);
        }

        aliceId = userRepo.create(new User("alice", "a@t.com", "h")).getId();
        bobId   = userRepo.create(new User("bob",   "b@t.com", "h")).getId();
        chatId  = chatRepo.findOrCreate(aliceId, bobId).getId();
    }

    @Test
    void create_savesMessageAndAssignsId() {
        Message msg = new Message(chatId, aliceId, "hello".getBytes());
        Message saved = msgRepo.create(msg);

        assertNotNull(saved.getId());
        assertNotNull(saved.getSentAt());
        assertEquals(MessageStatus.SENT, saved.getStatus());
    }

    @Test
    void findByChatId_returnsMessagesInOrder() {
        msgRepo.create(new Message(chatId, aliceId, "msg1".getBytes()));
        msgRepo.create(new Message(chatId, bobId,   "msg2".getBytes()));
        msgRepo.create(new Message(chatId, aliceId, "msg3".getBytes()));

        List<Message> msgs = msgRepo.findByChatId(chatId, 50);
        assertEquals(3, msgs.size());
        assertTrue(msgs.get(0).getSentAt().compareTo(msgs.get(2).getSentAt()) <= 0);
    }

    @Test
    void findByChatId_respectsLimit() {
        for (int i = 0; i < 10; i++) {
            msgRepo.create(new Message(chatId, aliceId, ("msg" + i).getBytes()));
        }
        assertEquals(5, msgRepo.findByChatId(chatId, 5).size());
    }

    @Test
    void updateStatus_toDelivered_setsTimestamp() {
        Message msg = msgRepo.create(new Message(chatId, aliceId, "hi".getBytes()));
        assertTrue(msgRepo.updateStatus(msg.getId(), MessageStatus.DELIVERED));

        List<Message> msgs = msgRepo.findByChatId(chatId, 10);
        Message updated = msgs.get(0);
        assertEquals(MessageStatus.DELIVERED, updated.getStatus());
        assertNotNull(updated.getDeliveredAt());
    }

    @Test
    void markDelivered_updatesAllSentMessagesForRecipient() {
        msgRepo.create(new Message(chatId, aliceId, "m1".getBytes()));
        msgRepo.create(new Message(chatId, aliceId, "m2".getBytes()));

        int count = msgRepo.markDelivered(chatId, bobId);
        assertEquals(2, count);

        List<Message> msgs = msgRepo.findByChatId(chatId, 10);
        msgs.forEach(m -> assertEquals(MessageStatus.DELIVERED, m.getStatus()));
    }

    @Test
    void markRead_updatesAllDeliveredMessagesForRecipient() {
        msgRepo.create(new Message(chatId, aliceId, "m1".getBytes()));
        msgRepo.markDelivered(chatId, bobId);
        msgRepo.markRead(chatId, bobId);

        List<Message> msgs = msgRepo.findByChatId(chatId, 10);
        msgs.forEach(m -> {
            assertEquals(MessageStatus.READ, m.getStatus());
            assertNotNull(m.getReadAt());
        });
    }

    @Test
    void countUnread_countsCorrectly() {
        msgRepo.create(new Message(chatId, aliceId, "m1".getBytes()));
        msgRepo.create(new Message(chatId, aliceId, "m2".getBytes()));

        assertEquals(2, msgRepo.countUnread(chatId, bobId));
        assertEquals(0, msgRepo.countUnread(chatId, aliceId));
    }

    @Test
    void deleteById_removesMessage() {
        Message msg = msgRepo.create(new Message(chatId, aliceId, "bye".getBytes()));
        assertTrue(msgRepo.deleteById(msg.getId()));
        assertEquals(0, msgRepo.findByChatId(chatId, 10).size());
    }

    @Test
    void deleteById_nonExistent_returnsFalse() {
        assertFalse(msgRepo.deleteById(99999));
    }
}
