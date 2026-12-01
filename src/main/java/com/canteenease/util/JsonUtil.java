package com.canteenease.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Utility class for reading JSON request bodies and writing standardized JSON responses.
 */
public final class JsonUtil {

    private static final Gson GSON = new GsonBuilder()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss")
            .create();

    private JsonUtil() {
    }

    public static Gson gson() {
        return GSON;
    }

    /**
     * Reads and parses the JSON body of an HTTP request into the target class.
     */
    public static <T> T parseRequest(HttpServletRequest request, Class<T> clazz) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        String body = sb.toString().trim();
        if (body.isEmpty()) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Request body cannot be empty.");
        }
        try {
            T result = GSON.fromJson(body, clazz);
            if (result == null) {
                throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON payload.");
            }
            return result;
        } catch (JsonParseException e) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Malformed JSON request body.");
        }
    }

    /**
     * Sends a standard success JSON envelope: {"success": true, "message": ..., "data": ...}
     */
    public static void sendSuccess(HttpServletResponse response, int statusCode, String message, Object data)
            throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        if (message != null && !message.isEmpty()) {
            payload.put("message", message);
        }
        if (data != null) {
            payload.put("data", data);
        }
        writeJson(response, statusCode, payload);
    }

    /**
     * Sends a standard error JSON envelope: {"success": false, "error": ...}
     */
    public static void sendError(HttpServletResponse response, int statusCode, String errorMessage)
            throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("error", errorMessage);
        writeJson(response, statusCode, payload);
    }

    public static void writeJson(HttpServletResponse response, int statusCode, Object body) throws IOException {
        response.setStatus(statusCode);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter writer = response.getWriter();
        writer.print(GSON.toJson(body));
        writer.flush();
    }
}
