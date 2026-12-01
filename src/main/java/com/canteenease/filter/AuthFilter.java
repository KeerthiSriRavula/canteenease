package com.canteenease.filter;

import com.canteenease.util.JsonUtil;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Enforces session-based authentication and role-based access control (STUDENT vs STAFF)
 * on protected API routes and staff web pages.
 */
@WebFilter(urlPatterns = {"/api/*", "/staff/*"})
public class AuthFilter implements Filter {

    public static final String SESSION_USER_ID = "userId";
    public static final String SESSION_USER_ROLE = "userRole";
    public static final String SESSION_USER_NAME = "userName";
    public static final String SESSION_USER_EMAIL = "userEmail";

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String contextPath = request.getContextPath();
        String uri = request.getRequestURI();
        String path = uri.substring(contextPath.length());
        String method = request.getMethod();

        // Ensure API responses are never cached by browsers
        if (path.startsWith("/api/")) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
        }

        // Public endpoints that do not require an authenticated session
        if (isPublicEndpoint(path, method)) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = request.getSession(false);
        Integer userId = (session != null) ? (Integer) session.getAttribute(SESSION_USER_ID) : null;
        String role = (session != null) ? (String) session.getAttribute(SESSION_USER_ROLE) : null;

        // Staff HTML pages protection: redirect unauthenticated or non-staff users
        if (path.startsWith("/staff/")) {
            if (userId == null) {
                response.sendRedirect(contextPath + "/login.html?redirect=staff");
                return;
            }
            if (!"STAFF".equals(role)) {
                response.sendRedirect(contextPath + "/index.html?error=forbidden");
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        // Protected API routes require valid session
        if (userId == null || role == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Authentication required. Please log in.");
            return;
        }

        // Staff-only API endpoints
        if (path.startsWith("/api/staff/")) {
            if (!"STAFF".equals(role)) {
                JsonUtil.sendError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Access denied. Staff privileges required.");
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        // Student-only order API endpoints
        if (path.startsWith("/api/orders")) {
            if (!"STUDENT".equals(role)) {
                JsonUtil.sendError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Only registered students can place or manage student orders.");
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        chain.doFilter(request, response);
    }

    private boolean isPublicEndpoint(String path, String method) {
        if (path.startsWith("/api/auth/")) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method) &&
                (path.equals("/api/categories") || path.equals("/api/menu") || path.startsWith("/api/menu/"))) {
            return true;
        }
        return false;
    }
}
