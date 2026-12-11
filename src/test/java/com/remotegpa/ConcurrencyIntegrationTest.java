package com.remotegpa;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.remotegpa.client.NetworkClient;
import com.remotegpa.common.CourseDTO;
import com.remotegpa.common.GpaResultDTO;
import com.remotegpa.common.ProtocolConstants;
import com.remotegpa.common.Request;
import com.remotegpa.common.Response;
import com.remotegpa.common.SimulationResultDTO;
import com.remotegpa.common.TranscriptDTO;
import com.remotegpa.server.GpaServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated end-to-end TCP concurrency & resilience test suite.
 * Verifies 5 concurrent Clients executing the full 7-command protocol simultaneously,
 * plus malformed JSON and abrupt disconnect fault tolerance.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class ConcurrencyIntegrationTest {

    private static final String TEST_DB = "target/test-gpa-system.db";
    private static GpaServer server;
    private static int serverPort;
    private static final Gson GSON = new Gson();

    @BeforeAll
    static void startServer() throws Exception {
        deleteIfExists(TEST_DB);
        deleteIfExists(TEST_DB + "-wal");
        deleteIfExists(TEST_DB + "-shm");

        // Port 0 lets the OS assign a free ephemeral port cleanly
        server = new GpaServer(0, TEST_DB, 10);
        server.startAsync();
        serverPort = server.getActualPort();
        assertTrue(server.isRunning(), "GpaServer must be running");
        assertTrue(serverPort > 0, "GpaServer must bind to a valid port");
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop();
        }
        deleteIfExists(TEST_DB);
        deleteIfExists(TEST_DB + "-wal");
        deleteIfExists(TEST_DB + "-shm");
    }

    private static void deleteIfExists(String path) {
        File f = new File(path);
        if (f.exists()) {
            f.delete();
        }
    }

    @Test
    @Order(1)
    @DisplayName("1. Verify 5 concurrent Clients running full chain: LOGIN -> CALC_GPA -> SAVE_RECORD -> GET_TRANSCRIPT -> SIMULATE_TARGET -> EXPORT_CSV")
    void testFiveConcurrentClientsFullWorkflow() throws Exception {
        int clientCount = 5;
        ExecutorService clientPool = Executors.newFixedThreadPool(clientCount);
        CountDownLatch readyLatch = new CountDownLatch(clientCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < clientCount; i++) {
            final int clientIdx = i;
            futures.add(clientPool.submit(() -> {
                readyLatch.countDown();
                assertTrue(startLatch.await(5, TimeUnit.SECONDS), "Start barrier timed out");

                try (NetworkClient client = new NetworkClient("127.0.0.1", serverPort)) {
                    client.connect();

                    String studentId;
                    String password;

                    if (clientIdx == 0) {
                        // Client 0 uses the pre-seeded demo account (2180600001 / 123456)
                        studentId = "2180600001";
                        password = "123456";
                    } else {
                        // Clients 1..4 register fresh accounts concurrently
                        studentId = "218060090" + clientIdx;
                        password = "pass" + clientIdx + "234";
                        Response regResp = client.register(studentId, "Sinh Vien Test " + clientIdx, password);
                        assertTrue(regResp.isSuccess(), "REGISTER failed for " + studentId + ": " + regResp.getMessage());
                        assertEquals(ProtocolConstants.CODE_CREATED, regResp.getCode());
                    }

                    // 1. LOGIN
                    Response loginResp = client.login(studentId, password);
                    assertTrue(loginResp.isSuccess(), "LOGIN failed for " + studentId + ": " + loginResp.getMessage());
                    assertEquals(ProtocolConstants.CODE_OK, loginResp.getCode());
                    assertNotNull(client.getSessionToken(), "Session token must be issued");

                    // 2. CALC_GPA (includes A, B, F grade and an excluded PE course to verify business rules)
                    // Non-excluded: 3cr*8.5(4.0) + 3cr*7.5(3.0) + 2cr*3.5(0.0 F)
                    // countedCredits = 3 + 3 + 2 = 8; earnedCredits = 3 + 3 = 6 (F not earned!)
                    // gpa10 = (25.5 + 22.5 + 7.0) / 8 = 55.0 / 8 = 6.875 -> 6.88
                    // gpa4  = (12.0 + 9.0 + 0.0) / 8 = 21.0 / 8 = 2.625 -> 2.63 (Khá)
                    List<CourseDTO> courses = List.of(
                        new CourseDTO("Lap trinh mang " + clientIdx, 3, 8.5, false),
                        new CourseDTO("Co so du lieu " + clientIdx, 3, 7.5, false),
                        new CourseDTO("Toan roi rac " + clientIdx, 2, 3.5, false), // F grade
                        new CourseDTO("Giao duc the chat", 2, 9.0, true)           // Excluded
                    );

                    Response calcResp = client.calcGpa(courses);
                    assertTrue(calcResp.isSuccess(), "CALC_GPA failed: " + calcResp.getMessage());
                    GpaResultDTO gpaRes = client.parseGpaResult(calcResp);
                    assertEquals(8, gpaRes.getCountedCredits(), "F must be in denominator, excluded must be omitted");
                    assertEquals(6, gpaRes.getEarnedCredits(), "F must NOT be counted in earnedCredits");
                    assertEquals(6.88, gpaRes.getGpa10(), 0.01);
                    assertEquals(2.63, gpaRes.getGpa4(), 0.01);
                    assertEquals("Khá", gpaRes.getClassification());

                    // 3. SAVE_RECORD
                    Response saveResp = client.saveRecord("HK_Test_" + clientIdx, courses);
                    assertTrue(saveResp.isSuccess(), "SAVE_RECORD failed: " + saveResp.getMessage());
                    assertEquals(ProtocolConstants.CODE_OK, saveResp.getCode());

                    // 4. GET_TRANSCRIPT
                    Response transResp = client.getTranscript();
                    assertTrue(transResp.isSuccess(), "GET_TRANSCRIPT failed: " + transResp.getMessage());
                    TranscriptDTO transcript = client.parseTranscript(transResp);
                    assertEquals(studentId, transcript.getStudentId());
                    if (clientIdx == 0) {
                        // 2 pre-seeded semesters + 1 newly saved semester = 3
                        assertEquals(3, transcript.getSemesters().size(), "Demo student should have 3 semesters");
                    } else {
                        assertEquals(1, transcript.getSemesters().size());
                        assertEquals(2.63, transcript.getCpa4(), 0.01);
                    }

                    // 5. SIMULATE_TARGET (both achievable and > 4.0 warning case)
                    Response simOkResp = client.simulateTarget(3.00, 60, 30, 3.20);
                    assertTrue(simOkResp.isSuccess());
                    SimulationResultDTO simOk = client.parseSimulationResult(simOkResp);
                    assertTrue(simOk.isAchievable());
                    assertEquals(3.60, simOk.getRequiredGpa4(), 0.01);

                    Response simWarnResp = client.simulateTarget(2.50, 80, 10, 3.80);
                    assertTrue(simWarnResp.isSuccess());
                    SimulationResultDTO simWarn = client.parseSimulationResult(simWarnResp);
                    assertFalse(simWarn.isAchievable(), "Target requiring > 4.0 must be flagged unachievable");
                    assertTrue(simWarn.getRequiredGpa4() > 4.0);
                    assertFalse(simWarn.getWarning().isEmpty(), "Warning message must be populated");

                    // 6. EXPORT_CSV
                    Response csvResp = client.exportCsv();
                    assertTrue(csvResp.isSuccess(), "EXPORT_CSV failed: " + csvResp.getMessage());
                    JsonObject csvData = csvResp.getData().getAsJsonObject();
                    String csvContent = csvData.get("csvContent").getAsString();
                    assertTrue(csvContent.contains(studentId), "CSV must include studentId");
                    assertTrue(csvContent.contains("HK_Test_" + clientIdx), "CSV must include saved semester");
                    assertTrue(csvContent.contains("Lap trinh mang " + clientIdx), "CSV must include course name");

                    return "OK:" + studentId;
                }
            }));
        }

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "All 5 client threads should be ready");
        startLatch.countDown(); // Release all 5 threads simultaneously

        for (Future<String> f : futures) {
            String outcome = f.get(20, TimeUnit.SECONDS);
            assertTrue(outcome.startsWith("OK:"), "Client thread failed: " + outcome);
        }

        clientPool.shutdownNow();
    }

    @Test
    @Order(2)
    @DisplayName("2. Verify Server handles malformed JSON gracefully and keeps serving")
    void testMalformedJsonResilience() throws Exception {
        try (Socket rawSocket = new Socket("127.0.0.1", serverPort);
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(rawSocket.getOutputStream(), StandardCharsets.UTF_8));
             BufferedReader in = new BufferedReader(new InputStreamReader(rawSocket.getInputStream(), StandardCharsets.UTF_8))) {

            rawSocket.setSoTimeout(5000);

            // Send broken JSON
            out.write("{invalid-json-payload-without-closing-brace");
            out.newLine();
            out.flush();

            String respLine = in.readLine();
            assertNotNull(respLine, "Server should respond with JSON error instead of dropping silently");
            Response errResp = GSON.fromJson(respLine, Response.class);
            assertFalse(errResp.isSuccess());
            assertEquals(ProtocolConstants.CODE_BAD_REQUEST, errResp.getCode());

            // Verify unauthorized action on the same socket returns 401
            Request unauthReq = new Request(ProtocolConstants.ACTION_GET_TRANSCRIPT, "invalid-token", new JsonObject());
            out.write(GSON.toJson(unauthReq));
            out.newLine();
            out.flush();

            Response unauthResp = GSON.fromJson(in.readLine(), Response.class);
            assertFalse(unauthResp.isSuccess());
            assertEquals(ProtocolConstants.CODE_UNAUTHORIZED, unauthResp.getCode());
        }
    }

    @Test
    @Order(3)
    @DisplayName("3. Verify Server survives abrupt client disconnect (RST/EOF) and serves subsequent clients")
    void testAbruptDisconnectResilience() throws Exception {
        // Abruptly disconnect mid-stream with TCP RST (SO_LINGER = 0)
        Socket badSocket = new Socket("127.0.0.1", serverPort);
        badSocket.setSoLinger(true, 0);
        badSocket.getOutputStream().write("{\"action\":\"LOGIN\"".getBytes(StandardCharsets.UTF_8));
        badSocket.getOutputStream().flush();
        badSocket.close();

        // Give server thread a brief moment to log the disconnect
        Thread.sleep(200);
        assertTrue(server.isRunning(), "Server must remain running after abrupt client disconnect");

        // Fresh client must connect and authenticate cleanly right after
        try (NetworkClient healthyClient = new NetworkClient("127.0.0.1", serverPort)) {
            healthyClient.connect();
            Response loginResp = healthyClient.login("2180600001", "123456");
            assertTrue(loginResp.isSuccess(), "Healthy client must succeed after abrupt disconnect test");
            assertEquals(ProtocolConstants.CODE_OK, loginResp.getCode());
        }
    }
}
