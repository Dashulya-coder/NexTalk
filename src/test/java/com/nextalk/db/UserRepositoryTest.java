package com.nextalk.db;

import com.nextalk.model.User;
import com.nextalk.model.UserRole;
import com.nextalk.model.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class UserRepositoryTest extends BaseDbTest {

    private UserRepository repo;

    @BeforeEach
    void setUp() throws Exception {
        repo = new UserRepository(db);
        var conn = db.acquire();
        try (var st = conn.createStatement()) {
            st.execute("DELETE FROM messages; DELETE FROM chats; DELETE FROM users;");
        } finally {
            db.release(conn);
        }
    }

    @Test
    void create_savesUserAndAssignsId() {
        User user = new User("alice", "alice@test.com", "hash1");
        User saved = repo.create(user);

        assertNotNull(saved.getId());
        assertTrue(saved.getId() > 0);
    }

    @Test
    void findByNickname_returnsUser() {
        repo.create(new User("bob", "bob@test.com", "hash2"));

        Optional<User> found = repo.findByNickname("bob");
        assertTrue(found.isPresent());
        assertEquals("bob@test.com", found.get().getEmail());
        assertEquals(UserRole.USER, found.get().getRole());
        assertEquals(UserStatus.ACTIVE, found.get().getStatus());
    }

    @Test
    void findByNickname_missing_returnsEmpty() {
        assertTrue(repo.findByNickname("nobody").isEmpty());
    }

    @Test
    void findByEmail_returnsUser() {
        repo.create(new User("carol", "carol@test.com", "hash3"));
        assertTrue(repo.findByEmail("carol@test.com").isPresent());
    }

    @Test
    void create_duplicateNickname_throwsException() {
        repo.create(new User("dave", "dave@test.com", "hash4"));
        assertThrows(RuntimeException.class,
                () -> repo.create(new User("dave", "dave2@test.com", "hash5")));
    }

    @Test
    void updateStatus_blocksUser() {
        User user = repo.create(new User("eve", "eve@test.com", "hash6"));
        boolean updated = repo.updateStatus(user.getId(), UserStatus.BLOCKED);

        assertTrue(updated);
        User fetched = repo.findById(user.getId()).orElseThrow();
        assertEquals(UserStatus.BLOCKED, fetched.getStatus());
        assertTrue(fetched.isBlocked());
    }

    @Test
    void updateRole_promotesToAdmin() {
        User user = repo.create(new User("frank", "frank@test.com", "hash7"));
        repo.updateRole(user.getId(), UserRole.ADMIN);

        User fetched = repo.findById(user.getId()).orElseThrow();
        assertEquals(UserRole.ADMIN, fetched.getRole());
        assertTrue(fetched.isAdmin());
    }

    @Test
    void findAll_returnsAllUsers() {
        repo.create(new User("u1", "u1@test.com", "h1"));
        repo.create(new User("u2", "u2@test.com", "h2"));
        repo.create(new User("u3", "u3@test.com", "h3"));

        List<User> all = repo.findAll();
        assertEquals(3, all.size());
    }

    @Test
    void countAll_matchesCreatedCount() {
        repo.create(new User("x1", "x1@test.com", "h"));
        repo.create(new User("x2", "x2@test.com", "h"));
        assertEquals(2, repo.countAll());
    }
}
