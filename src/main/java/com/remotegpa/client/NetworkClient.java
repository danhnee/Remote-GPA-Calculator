package com.remotegpa.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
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
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * TCP Socket client speaking NDJSON over a persistent connection.
 * All calculation requests are sent to the Server; NO GPA computation happens locally.
 */
public class NetworkClient implements Closeable {

    private final String host;
    private final int port;
    private final Gson gson = new Gson();

    private Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;

    private String sessionToken;
    private String studentId;
    private String fullName;

    public NetworkClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public NetworkClient() {
        this(ProtocolConstants.DEFAULT_HOST, ProtocolConstants.DEFAULT_PORT);
    }

    public synchronized void connect() throws IOException {
        if (isConnected()) {
            return;
        }
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), 5_000);
        s.setSoTimeout(ProtocolConstants.SOCKET_TIMEOUT_MS);
        this.socket = s;
        this.reader = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        this.writer = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
    }

    public synchronized boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    public synchronized Response sendRequest(Request request) throws IOException {
        if (!isConnected()) {
            connect();
        }
        try {
            writer.write(gson.toJson(request));
            writer.newLine();
            writer.flush();

            String responseLine = reader.readLine();
            if (responseLine == null) {
                close();
                throw new EOFException("Server da dong ket noi dot ngot.");
            }
            return gson.fromJson(responseLine, Response.class);
        } catch (SocketTimeoutException e) {
            throw new IOException("Het thoi gian cho phan hoi tu Server (timeout 30s).", e);
        } catch (SocketException e) {
            close();
            throw new IOException("Mat ket noi mang toi Server: " + e.getMessage(), e);
        } catch (JsonSyntaxException e) {
            throw new IOException("Phan hoi tu Server khong dung dinh dang JSON.", e);
        }
    }

    public Response register(String studentId, String fullName, String password) throws IOException {
        JsonObject payload = new JsonObject();
        payload.addProperty("studentId", studentId);
        payload.addProperty("fullName", fullName);
        payload.addProperty("password", password);
        return sendRequest(new Request(ProtocolConstants.ACTION_REGISTER, null, payload));
    }

    public Response login(String studentId, String password) throws IOException {
        JsonObject payload = new JsonObject();
        payload.addProperty("studentId", studentId);
        payload.addProperty("password", password);

        Response resp = sendRequest(new Request(ProtocolConstants.ACTION_LOGIN, null, payload));
        if (resp != null && resp.isSuccess() && resp.getData() != null && resp.getData().isJsonObject()) {
            JsonObject data = resp.getData().getAsJsonObject();
            this.sessionToken = data.get("sessionToken").getAsString();
            this.studentId = data.get("studentId").getAsString();
            this.fullName = data.get("fullName").getAsString();
        }
        return resp;
    }

    public Response calcGpa(List<CourseDTO> courses) throws IOException {
        JsonObject payload = new JsonObject();
        payload.add("courses", gson.toJsonTree(courses));
        return sendRequest(new Request(ProtocolConstants.ACTION_CALC_GPA, sessionToken, payload));
    }

    public Response saveRecord(String semesterName, List<CourseDTO> courses) throws IOException {
        JsonObject payload = new JsonObject();
        payload.addProperty("semesterName", semesterName);
        payload.add("courses", gson.toJsonTree(courses));
        return sendRequest(new Request(ProtocolConstants.ACTION_SAVE_RECORD, sessionToken, payload));
    }

    public Response getTranscript() throws IOException {
        return sendRequest(new Request(ProtocolConstants.ACTION_GET_TRANSCRIPT, sessionToken, new JsonObject()));
    }

    public Response simulateTarget(double currentCpa, int earnedCredits,
                                   int remainingCredits, double targetCpa) throws IOException {
        JsonObject payload = new JsonObject();
        payload.addProperty("currentCpa", currentCpa);
        payload.addProperty("earnedCredits", earnedCredits);
        payload.addProperty("remainingCredits", remainingCredits);
        payload.addProperty("targetCpa", targetCpa);
        return sendRequest(new Request(ProtocolConstants.ACTION_SIMULATE_TARGET, sessionToken, payload));
    }

    public Response exportCsv() throws IOException {
        return sendRequest(new Request(ProtocolConstants.ACTION_EXPORT_CSV, sessionToken, new JsonObject()));
    }

    public GpaResultDTO parseGpaResult(Response response) {
        return gson.fromJson(response.getData(), GpaResultDTO.class);
    }

    public SemesterRecordDTO parseSemesterRecord(Response response) {
        return gson.fromJson(response.getData(), SemesterRecordDTO.class);
    }

    public TranscriptDTO parseTranscript(Response response) {
        return gson.fromJson(response.getData(), TranscriptDTO.class);
    }

    public SimulationResultDTO parseSimulationResult(Response response) {
        return gson.fromJson(response.getData(), SimulationResultDTO.class);
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getSessionToken() {
        return sessionToken;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getFullName() {
        return fullName;
    }

    public void clearSession() {
        this.sessionToken = null;
        this.studentId = null;
        this.fullName = null;
    }

    @Override
    public synchronized void close() {
        if (reader != null) {
            try {
                reader.close();
            } catch (IOException ignored) {
            }
            reader = null;
        }
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException ignored) {
            }
            writer = null;
        }
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            socket = null;
        }
    }
}
