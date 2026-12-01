package com.canteenease.service;

import com.canteenease.dao.UserDAO;
import com.canteenease.model.User;
import com.canteenease.util.AppException;
import com.canteenease.util.PasswordUtil;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationServiceTest {

    /**
     * Simple in-memory UserDAO stub so business rules can be tested without MySQL.
     */
    private static class InMemoryUserDAO extends UserDAO {
        private final Map<Integer, User> byId = new HashMap<>();
        private final Map<String, User> byEmail = new HashMap<>();
        private int seq = 1;

        @Override
        public Optional<User> findByEmail(String email) {
            return Optional.ofNullable(byEmail.get(email));
        }

        @Override
        public Optional<User> findById(int userId) {
            return Optional.ofNullable(byId.get(userId));
        }

        @Override
        public boolean existsByEmail(String email) {
            return byEmail.containsKey(email);
        }

        @Override
        public User createStudent(User user) {
            user.setUserId(seq++);
            user.setRole("STUDENT");
            user.setAccountStatus("ACTIVE");
            byId.put(user.getUserId(), user);
            byEmail.put(user.getEmail(), user);
            return user;
        }

        void seed(User user) {
            user.setUserId(seq++);
            byId.put(user.getUserId(), user);
            byEmail.put(user.getEmail(), user);
        }
    }

    @Test
    void registerStudentShouldHashPasswordAndForceStudentRole() {
        InMemoryUserDAO dao = new InMemoryUserDAO();
        AuthenticationService service = new AuthenticationService(dao);

        User created = service.registerStudent("Keerthi Kumar", "KEERTHI@College.Edu", "Pass@123", "21CS101", "CSE");

        assertEquals(1, created.getUserId());
        assertEquals("keerthi@college.edu", created.getEmail());
        assertEquals("STUDENT", created.getRole());
        assertNotEquals("Pass@123", created.getPasswordHash());
        assertTrue(PasswordUtil.verifyPassword("Pass@123", created.getPasswordHash()));
    }

    @Test
    void registerDuplicateEmailShouldThrowConflict() {
        InMemoryUserDAO dao = new InMemoryUserDAO();
        AuthenticationService service = new AuthenticationService(dao);

        service.registerStudent("Keerthi", "keerthi@college.edu", "Pass@123", "21CS101", "CSE");

        AppException ex = assertThrows(AppException.class,
                () -> service.registerStudent("Other", "keerthi@college.edu", "Pass@456", "21CS102", "ECE"));
        assertEquals(409, ex.getStatusCode());
    }

    @Test
    void loginShouldVerifyPasswordAndRejectInactiveUsers() {
        InMemoryUserDAO dao = new InMemoryUserDAO();
        AuthenticationService service = new AuthenticationService(dao);

        User staff = new User();
        staff.setFullName("Canteen Manager");
        staff.setEmail("staff@canteenease.edu");
        staff.setPasswordHash(PasswordUtil.hashPassword("Staff@123"));
        staff.setRole("STAFF");
        staff.setAccountStatus("ACTIVE");
        dao.seed(staff);

        User loggedIn = service.login("staff@canteenease.edu", "Staff@123");
        assertEquals("STAFF", loggedIn.getRole());

        AppException badPass = assertThrows(AppException.class,
                () -> service.login("staff@canteenease.edu", "WrongPass"));
        assertEquals(401, badPass.getStatusCode());

        staff.setAccountStatus("INACTIVE");
        AppException inactiveEx = assertThrows(AppException.class,
                () -> service.login("staff@canteenease.edu", "Staff@123"));
        assertEquals(403, inactiveEx.getStatusCode());
    }
}
