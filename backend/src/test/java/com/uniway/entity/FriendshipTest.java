package com.uniway.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Unit tests for the Friendship entity
 * 
 * Tests cover:
 * - Entity construction and field assignment
 * - ID normalization logic (userId1 < userId2)
 * - Helper methods (involvesUser, getOtherUserId, isNormalized)
 * - Equality and hashCode implementation
 */
@DisplayName("Friendship Entity Tests")
class FriendshipTest {
    
    // ==================== CONSTRUCTOR TESTS ====================
    
    @Test
    @DisplayName("Should create friendship with default constructor")
    void testDefaultConstructor() {
        // When
        Friendship friendship = new Friendship();
        
        // Then
        assertNotNull(friendship);
        assertNull(friendship.getId());
        assertNull(friendship.getUserId1());
        assertNull(friendship.getUserId2());
        assertNull(friendship.getCreatedAt());
    }
    
    @Test
    @DisplayName("Should create friendship with parameterized constructor")
    void testParameterizedConstructor() {
        // Given
        String id = UUID.randomUUID().toString();
        String userId1 = "user-aaa";
        String userId2 = "user-bbb";
        
        // When
        Friendship friendship = new Friendship(id, userId1, userId2);
        
        // Then
        assertEquals(id, friendship.getId());
        assertEquals(userId1, friendship.getUserId1());
        assertEquals(userId2, friendship.getUserId2());
    }
    
    @Test
    @DisplayName("Should create normalized friendship when user IDs are in correct order")
    void testCreateNormalizedWithCorrectOrder() {
        // Given
        String id = UUID.randomUUID().toString();
        String userId1 = "user-aaa"; // Smaller alphabetically
        String userId2 = "user-zzz"; // Larger alphabetically
        
        // When
        Friendship friendship = Friendship.createNormalized(id, userId1, userId2);
        
        // Then
        assertEquals(userId1, friendship.getUserId1());
        assertEquals(userId2, friendship.getUserId2());
        assertTrue(friendship.isNormalized());
    }
    
    @Test
    @DisplayName("Should swap user IDs when creating normalized friendship with reverse order")
    void testCreateNormalizedWithReverseOrder() {
        // Given
        String id = UUID.randomUUID().toString();
        String userId1 = "user-zzz"; // Larger alphabetically
        String userId2 = "user-aaa"; // Smaller alphabetically
        
        // When
        Friendship friendship = Friendship.createNormalized(id, userId1, userId2);
        
        // Then
        // IDs should be swapped
        assertEquals(userId2, friendship.getUserId1()); // "user-aaa" becomes userId1
        assertEquals(userId1, friendship.getUserId2()); // "user-zzz" becomes userId2
        assertTrue(friendship.isNormalized());
    }
    
    // ==================== HELPER METHOD TESTS ====================
    
    @Test
    @DisplayName("Should correctly identify if user is involved in friendship")
    void testInvolvesUser() {
        // Given
        String userId1 = "user-123";
        String userId2 = "user-456";
        String userId3 = "user-789";
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), userId1, userId2);
        
        // When & Then
        assertTrue(friendship.involvesUser(userId1));
        assertTrue(friendship.involvesUser(userId2));
        assertFalse(friendship.involvesUser(userId3));
        assertFalse(friendship.involvesUser(null));
    }
    
    @Test
    @DisplayName("Should return the other user ID in the friendship")
    void testGetOtherUserId() {
        // Given
        String userId1 = "user-123";
        String userId2 = "user-456";
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), userId1, userId2);
        
        // When & Then
        assertEquals(userId2, friendship.getOtherUserId(userId1));
        assertEquals(userId1, friendship.getOtherUserId(userId2));
        assertNull(friendship.getOtherUserId("user-789"));
        assertNull(friendship.getOtherUserId(null));
    }
    
    @Test
    @DisplayName("Should correctly detect normalized IDs")
    void testIsNormalized() {
        // Given - Correctly normalized (userId1 < userId2)
        Friendship normalized = new Friendship(
            UUID.randomUUID().toString(), 
            "user-aaa", 
            "user-zzz"
        );
        
        // Given - Incorrectly normalized (userId1 > userId2)
        Friendship notNormalized = new Friendship(
            UUID.randomUUID().toString(), 
            "user-zzz", 
            "user-aaa"
        );
        
        // When & Then
        assertTrue(normalized.isNormalized());
        assertFalse(notNormalized.isNormalized());
    }
    
    // ==================== GETTER/SETTER TESTS ====================
    
    @Test
    @DisplayName("Should correctly set and get all fields")
    void testGettersAndSetters() {
        // Given
        Friendship friendship = new Friendship();
        String id = UUID.randomUUID().toString();
        String userId1 = "user-123";
        String userId2 = "user-456";
        LocalDateTime now = LocalDateTime.now();
        
        // When
        friendship.setId(id);
        friendship.setUserId1(userId1);
        friendship.setUserId2(userId2);
        friendship.setCreatedAt(now);
        
        // Then
        assertEquals(id, friendship.getId());
        assertEquals(userId1, friendship.getUserId1());
        assertEquals(userId2, friendship.getUserId2());
        assertEquals(now, friendship.getCreatedAt());
    }
    
    // ==================== EQUALS AND HASHCODE TESTS ====================
    
    @Test
    @DisplayName("Should be equal when IDs are the same")
    void testEqualsWithSameId() {
        // Given
        String id = UUID.randomUUID().toString();
        Friendship friendship1 = new Friendship(id, "user-123", "user-456");
        Friendship friendship2 = new Friendship(id, "user-123", "user-456");
        
        // When & Then
        assertEquals(friendship1, friendship2);
        assertEquals(friendship1.hashCode(), friendship2.hashCode());
    }
    
    @Test
    @DisplayName("Should not be equal when IDs are different")
    void testEqualsWithDifferentId() {
        // Given
        Friendship friendship1 = new Friendship(UUID.randomUUID().toString(), "user-123", "user-456");
        Friendship friendship2 = new Friendship(UUID.randomUUID().toString(), "user-123", "user-456");
        
        // When & Then
        assertNotEquals(friendship1, friendship2);
    }
    
    @Test
    @DisplayName("Should handle equals with null and different class")
    void testEqualsEdgeCases() {
        // Given
        Friendship friendship = new Friendship(UUID.randomUUID().toString(), "user-123", "user-456");
        
        // When & Then
        assertNotEquals(null, friendship);
        assertNotEquals("not a friendship", friendship);
        assertEquals(friendship, friendship); // Same instance
    }
    
    @Test
    @DisplayName("Should handle hashCode with null ID")
    void testHashCodeWithNullId() {
        // Given
        Friendship friendship = new Friendship();
        
        // When & Then
        assertEquals(0, friendship.hashCode());
    }
    
    // ==================== TOSTRING TEST ====================
    
    @Test
    @DisplayName("Should generate meaningful toString representation")
    void testToString() {
        // Given
        String id = "friendship-123";
        String userId1 = "user-aaa";
        String userId2 = "user-bbb";
        Friendship friendship = new Friendship(id, userId1, userId2);
        
        // When
        String result = friendship.toString();
        
        // Then
        assertNotNull(result);
        assertTrue(result.contains("Friendship"));
        assertTrue(result.contains(id));
        assertTrue(result.contains(userId1));
        assertTrue(result.contains(userId2));
    }
    
    // ==================== EDGE CASE TESTS ====================
    
    @Test
    @DisplayName("Should handle same user IDs in createNormalized (edge case)")
    void testCreateNormalizedWithSameIds() {
        // Note: This should be prevented by database constraint,
        // but entity should handle it gracefully
        
        // Given
        String id = UUID.randomUUID().toString();
        String userId = "user-123";
        
        // When
        Friendship friendship = Friendship.createNormalized(id, userId, userId);
        
        // Then
        assertEquals(userId, friendship.getUserId1());
        assertEquals(userId, friendship.getUserId2());
        // isNormalized would still return true since "user-123" is not less than "user-123"
    }
    
    @Test
    @DisplayName("Should handle UUIDs in createNormalized")
    void testCreateNormalizedWithUUIDs() {
        // Given
        String id = UUID.randomUUID().toString();
        String uuid1 = "0b8e9f4a-1234-5678-9abc-def012345678";
        String uuid2 = "9f8e7d6c-5a4b-3c2d-1e0f-fedcba987654";
        
        // When
        Friendship friendship = Friendship.createNormalized(id, uuid1, uuid2);
        
        // Then
        // UUIDs are compared alphabetically
        assertEquals(uuid1, friendship.getUserId1()); // 0... < 9...
        assertEquals(uuid2, friendship.getUserId2());
        assertTrue(friendship.isNormalized());
    }
}
