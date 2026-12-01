package com.canteenease.servlet;

import com.canteenease.filter.AuthFilter;
import com.canteenease.model.User;
import com.canteenease.service.AuthenticationService;
import com.canteenease.util.AppException;
import com.canteenease.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles authentication endpoints:
 * - POST /api/auth/register
 * - POST /api/auth/login
 * - POST /api/auth/logout
 * - GET  /api/auth/me
 */
@WebServlet(urlPatterns = "/api/auth/*")
public class AuthServlet extends HttpServlet {

    private final AuthenticationService authService = new AuthenticationService();

    private static class RegisterRequest {
        String fullName;
        String email;
        String password;
        String studentRegistrationNumber;
        String department;
    }

    private static class LoginRequest {
        String email;
        String password;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String pathInfo = request.getPathInfo();
        if ("/me".equals(pathInfo)) {
            handleCurrentUser(request, response);
            return;
        }
        JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String pathInfo = request.getPathInfo();
        try {
            if ("/register".equals(pathInfo)) {
                handleRegister(request, response);
            } else if ("/login".equals(pathInfo)) {
                handleLogin(request, response);
            } else if ("/logout".equals(pathInfo)) {
                handleLogout(request, response);
            } else {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unexpected authentication error.");
        }
    }

    private void handleRegister(HttpServletRequest request, HttpServletResponse response) throws IOException {
        RegisterRequest body = JsonUtil.parseRequest(request, RegisterRequest.class);
        User createdUser = authService.registerStudent(
                body.fullName,
                body.email,
                body.password,
                body.studentRegistrationNumber,
                body.department
        );

        establishSession(request, createdUser);
        JsonUtil.sendSuccess(response, HttpServletResponse.SC_CREATED,
                "Registration successful.", createdUser);
    }

    private void handleLogin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        LoginRequest body = JsonUtil.parseRequest(request, LoginRequest.class);
        User user = authService.login(body.email, body.password);

        // Invalidate any pre-existing session to prevent session fixation
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        establishSession(request, user);

        JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                "Login successful.", user);
    }

    private void handleLogout(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        Cookie cookie = new Cookie("JSESSIONID", "");
        cookie.setMaxAge(0);
        cookie.setPath(request.getContextPath().isEmpty() ? "/" : request.getContextPath());
        cookie.setHttpOnly(true);
        response.addCookie(cookie);

        JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, "Logged out successfully.", null);
    }

    private void handleCurrentUser(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        Map<String, Object> result = new LinkedHashMap<>();

        if (session == null || session.getAttribute(AuthFilter.SESSION_USER_ID) == null) {
            result.put("authenticated", false);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, result);
            return;
        }

        int userId = (Integer) session.getAttribute(AuthFilter.SESSION_USER_ID);
        try {
            User user = authService.getUserById(userId);
            result.put("authenticated", true);
            result.put("user", user);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, result);
        } catch (AppException e) {
            session.invalidate();
            result.put("authenticated", false);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, result);
        }
    }

    private void establishSession(HttpServletRequest request, User user) {
        HttpSession session = request.getSession(true);
        session.setAttribute(AuthFilter.SESSION_USER_ID, user.getUserId());
        session.setAttribute(AuthFilter.SESSION_USER_ROLE, user.getRole());
        session.setAttribute(AuthFilter.SESSION_USER_NAME, user.getFullName());
        session.setAttribute(AuthFilter.SESSION_USER_EMAIL, user.getEmail());
        session.setMaxInactiveInterval(60 * 60); // 60 minutes
    }
}
