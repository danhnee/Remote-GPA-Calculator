package com.remotegpa.server;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import com.remotegpa.common.CourseDTO;
import com.remotegpa.common.GpaResultDTO;
import com.remotegpa.common.ProtocolConstants;
import com.remotegpa.common.Request;
import com.remotegpa.common.Response;
import com.remotegpa.common.SemesterRecordDTO;
import com.remotegpa.common.SimulationResultDTO;
import com.remotegpa.common.TranscriptDTO;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Type;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Handles one TCP Client session using NDJSON over TCP Socket.
 * Catches network and JSON exceptions safely so bad clients never crash the Server.
 */
public class ClientHandler implements Runnable {

    private static final Type COURSE_LIST_TYPE = new TypeToken<List<CourseDTO>>() { }.getType();

    private final Socket socket;
    private final DatabaseManager dbManager;
    private final GpaService gpaService;
    private final Map<String, String> activeSessions;
    private final Gson gson = new Gson();

    public ClientHandler(Socket socket, DatabaseManager dbManager,
                         GpaService gpaService, Map<String, String> activeSessions) {
        this.socket = socket;
        this.dbManager = dbManager;
        this.gpaService = gpaService;
        this.activeSessions = activeSessions;
    }

    @Override
    public void run() {
        String clientAddr = socket.getRemoteSocketAddress().toString();
        ServerLogger.info("Client connected: " + clientAddr);

        try (Socket clientSocket = this.socket) {
            clientSocket.setSoTimeout(ProtocolConstants.SOCKET_TIMEOUT_MS);

            try (
                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(clientSocket.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(clientSocket.getOutputStream(), StandardCharsets.UTF_8))
            ) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.trim().isEmpty()) {
                        continue;
                    }
                    Response response = processRawLine(line, clientAddr);
                    sendResponse(writer, response);
                }
                ServerLogger.info("Client disconnected cleanly: " + clientAddr);
            }
        } catch (SocketTimeoutException e) {
            ServerLogger.warn("Client timed out (" + ProtocolConstants.SOCKET_TIMEOUT_MS + "ms): " + clientAddr);
        } catch (EOFException e) {
            ServerLogger.warn("Client closed stream unexpectedly (EOF): " + clientAddr);
        } catch (SocketException e) {
            ServerLogger.warn("Client connection reset/aborted (" + e.getMessage() + "): " + clientAddr);
        } catch (IOException e) {
            ServerLogger.error("I/O error communicating with client " + clientAddr, e);
        } catch (Exception e) {
            ServerLogger.error("Unexpected error handling client " + clientAddr, e);
        }
    }

    private Response processRawLine(String rawJson, String clientAddr) {
        Request request;
        try {
            request = gson.fromJson(rawJson, Request.class);
        } catch (JsonSyntaxException e) {
            ServerLogger.warn("Malformed JSON from " + clientAddr + ": " + e.getMessage());
            return Response.error(ProtocolConstants.CODE_BAD_REQUEST, "Goi tin JSON sai dinh dang: " + e.getMessage());
        } catch (JsonParseException e) {
            ServerLogger.warn("Invalid JSON structure from " + clientAddr + ": " + e.getMessage());
            return Response.error(ProtocolConstants.CODE_BAD_REQUEST, "Cau truc JSON khong hop le.");
        }

        if (request == null || request.getAction() == null || request.getAction().trim().isEmpty()) {
            return Response.error(ProtocolConstants.CODE_BAD_REQUEST, "Thieu truong 'action' trong yeu cau.");
        }

        String action = request.getAction().trim().toUpperCase();
        JsonObject payload = request.getPayload() != null ? request.getPayload() : new JsonObject();

        ServerLogger.info("Action [" + action + "] from " + clientAddr);

        try {
            return switch (action) {
                case ProtocolConstants.ACTION_REGISTER -> handleRegister(payload);
                case ProtocolConstants.ACTION_LOGIN -> handleLogin(payload);
                case ProtocolConstants.ACTION_CALC_GPA -> {
                    String studentId = requireAuthenticated(request.getToken());
                    if (studentId == null) {
                        yield Response.error(ProtocolConstants.CODE_UNAUTHORIZED, "Phien dang nhap khong hop le hoac da het han.");
                    }
                    yield handleCalcGpa(payload);
                }
                case ProtocolConstants.ACTION_SAVE_RECORD -> {
                    String studentId = requireAuthenticated(request.getToken());
                    if (studentId == null) {
                        yield Response.error(ProtocolConstants.CODE_UNAUTHORIZED, "Phien dang nhap khong hop le hoac da het han.");
                    }
                    yield handleSaveRecord(studentId, payload);
                }
                case ProtocolConstants.ACTION_GET_TRANSCRIPT -> {
                    String studentId = requireAuthenticated(request.getToken());
                    if (studentId == null) {
                        yield Response.error(ProtocolConstants.CODE_UNAUTHORIZED, "Phien dang nhap khong hop le hoac da het han.");
                    }
                    yield handleGetTranscript(studentId);
                }
                case ProtocolConstants.ACTION_SIMULATE_TARGET -> {
                    String studentId = requireAuthenticated(request.getToken());
                    if (studentId == null) {
                        yield Response.error(ProtocolConstants.CODE_UNAUTHORIZED, "Phien dang nhap khong hop le hoac da het han.");
                    }
                    yield handleSimulateTarget(payload);
                }
                case ProtocolConstants.ACTION_EXPORT_CSV -> {
                    String studentId = requireAuthenticated(request.getToken());
                    if (studentId == null) {
                        yield Response.error(ProtocolConstants.CODE_UNAUTHORIZED, "Phien dang nhap khong hop le hoac da het han.");
                    }
                    yield handleExportCsv(studentId);
                }
                default -> Response.error(ProtocolConstants.CODE_BAD_REQUEST, "Lenh khong duoc ho tro: " + action);
            };
        } catch (IllegalArgumentException e) {
            return Response.error(ProtocolConstants.CODE_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            ServerLogger.error("Database error during action " + action, e);
            return Response.error(ProtocolConstants.CODE_INTERNAL_ERROR, "Loi co so du lieu: " + e.getMessage());
        } catch (Exception e) {
            ServerLogger.error("Server error during action " + action, e);
            return Response.error(ProtocolConstants.CODE_INTERNAL_ERROR, "Loi xu ly tren Server: " + e.getMessage());
        }
    }

    private String requireAuthenticated(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        return activeSessions.get(token.trim());
    }

    private Response handleRegister(JsonObject payload) throws SQLException {
        String studentId = getRequiredString(payload, "studentId");
        String fullName = getRequiredString(payload, "fullName");
        String password = getRequiredString(payload, "password");

        if (password.length() < 4) {
            return Response.error(ProtocolConstants.CODE_BAD_REQUEST, "Mat khau phai co it nhat 4 ky tu.");
        }

        boolean created = dbManager.registerStudent(studentId, fullName, password);
        if (!created) {
            return Response.error(ProtocolConstants.CODE_CONFLICT, "MSSV '" + studentId + "' da ton tai trong he thong.");
        }

        JsonObject data = new JsonObject();
        data.addProperty("studentId", studentId);
        data.addProperty("fullName", fullName);
        return Response.success(ProtocolConstants.CODE_CREATED, "Dang ky tai khoan sinh vien thanh cong.", data);
    }

    private Response handleLogin(JsonObject payload) throws SQLException {
        String studentId = getRequiredString(payload, "studentId");
        String password = getRequiredString(payload, "password");

        String fullName = dbManager.authenticateStudent(studentId, password);
        if (fullName == null) {
            return Response.error(ProtocolConstants.CODE_UNAUTHORIZED, "Sai MSSV hoac mat khau.");
        }

        String token = UUID.randomUUID().toString();
        activeSessions.put(token, studentId);

        JsonObject data = new JsonObject();
        data.addProperty("sessionToken", token);
        data.addProperty("studentId", studentId);
        data.addProperty("fullName", fullName);
        return Response.ok("Dang nhap thanh cong.", data);
    }

    private Response handleCalcGpa(JsonObject payload) {
        List<CourseDTO> courses = extractCourses(payload);
        GpaResultDTO result = gpaService.calculateGpa(courses);
        return Response.ok("Tinh diem GPA thanh cong.", gson.toJsonTree(result));
    }

    private Response handleSaveRecord(String studentId, JsonObject payload) throws SQLException {
        String semesterName = getRequiredString(payload, "semesterName");
        List<CourseDTO> courses = extractCourses(payload);

        // Server always computes GPA itself before persisting
        GpaResultDTO result = gpaService.calculateGpa(courses);
        SemesterRecordDTO saved = dbManager.saveSemesterRecord(studentId, semesterName, result);
        return Response.ok("Da luu bang diem hoc ky '" + semesterName + "' vao CSDL.", gson.toJsonTree(saved));
    }

    private Response handleGetTranscript(String studentId) throws SQLException {
        String fullName = dbManager.getStudentFullName(studentId);
        List<SemesterRecordDTO> semesters = dbManager.getStudentSemesters(studentId);
        TranscriptDTO transcript = gpaService.buildTranscript(studentId, fullName, semesters);
        return Response.ok("Truy van bang diem va CPA thanh cong.", gson.toJsonTree(transcript));
    }

    private Response handleSimulateTarget(JsonObject payload) {
        double currentCpa = getRequiredDouble(payload, "currentCpa");
        int earnedCredits = getRequiredInt(payload, "earnedCredits");
        int remainingCredits = getRequiredInt(payload, "remainingCredits");
        double targetCpa = getRequiredDouble(payload, "targetCpa");

        SimulationResultDTO sim = gpaService.simulateTarget(currentCpa, earnedCredits, remainingCredits, targetCpa);
        String msg = sim.isAchievable()
            ? "Mo phong muc tieu CPA thanh cong."
            : "Muc tieu CPA vuot qua thang diem toi da 4.0.";
        return Response.ok(msg, gson.toJsonTree(sim));
    }

    private Response handleExportCsv(String studentId) throws SQLException {
        String fullName = dbManager.getStudentFullName(studentId);
        List<SemesterRecordDTO> semesters = dbManager.getStudentSemesters(studentId);
        TranscriptDTO transcript = gpaService.buildTranscript(studentId, fullName, semesters);
        String csvContent = gpaService.generateCsv(transcript);

        JsonObject data = new JsonObject();
        data.addProperty("fileName", "bang_diem_" + studentId + ".csv");
        data.addProperty("csvContent", csvContent);
        return Response.ok("Tong hop noi dung CSV thanh cong.", data);
    }

    private List<CourseDTO> extractCourses(JsonObject payload) {
        JsonElement coursesEl = payload.get("courses");
        if (coursesEl == null || !coursesEl.isJsonArray()) {
            throw new IllegalArgumentException("Thieu danh sach mon hoc ('courses').");
        }
        return gson.fromJson(coursesEl, COURSE_LIST_TYPE);
    }

    private String getRequiredString(JsonObject payload, String field) {
        JsonElement el = payload.get(field);
        if (el == null || el.isJsonNull() || el.getAsString().trim().isEmpty()) {
            throw new IllegalArgumentException("Thieu truong bat buoc: " + field);
        }
        return el.getAsString().trim();
    }

    private double getRequiredDouble(JsonObject payload, String field) {
        JsonElement el = payload.get(field);
        if (el == null || el.isJsonNull()) {
            throw new IllegalArgumentException("Thieu truong so thuc: " + field);
        }
        try {
            return el.getAsDouble();
        } catch (NumberFormatException | UnsupportedOperationException e) {
            throw new IllegalArgumentException("Truong '" + field + "' phai la so thuc hop le.");
        }
    }

    private int getRequiredInt(JsonObject payload, String field) {
        JsonElement el = payload.get(field);
        if (el == null || el.isJsonNull()) {
            throw new IllegalArgumentException("Thieu truong so nguyen: " + field);
        }
        try {
            return el.getAsInt();
        } catch (NumberFormatException | UnsupportedOperationException e) {
            throw new IllegalArgumentException("Truong '" + field + "' phai la so nguyen hop le.");
        }
    }

    private void sendResponse(BufferedWriter writer, Response response) throws IOException {
        writer.write(gson.toJson(response));
        writer.newLine();
        writer.flush();
    }
}
