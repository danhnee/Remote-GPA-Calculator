# Remote GPA Calculator — Dịch vụ Tính Điểm Trung Bình Học Tập Từ Xa (TCP Socket Đa Luồng)

Đồ án môn học **Lập Trình Mạng Máy Tính** xây dựng hệ thống Client–Server sử dụng **TCP Socket thuần (`ServerSocket` / `Socket`)**, xử lý đa luồng bằng `ExecutorService` (`FixedThreadPool`), giao tiếp bằng giao thức tầng ứng dụng **NDJSON (Newline-Delimited JSON)** với thư viện `Gson`, lưu trữ bằng **SQLite**, và giao diện người dùng **Java Swing (`SwingWorker`)**.

---

## 1. Công nghệ & Kiến trúc

- **Ngôn ngữ & Build:** Java 17+, Apache Maven
- **Giao thức mạng:** TCP Socket thuần (KHÔNG dùng HTTP/REST/Spring Boot), cổng mặc định `8888`, timeout `30000ms`
- **Đa luồng Server:** `ExecutorService` (`FixedThreadPool`), quản lý phiên bằng `ConcurrentHashMap<String, String>`
- **Định dạng gói tin:** NDJSON (mỗi gói tin là 1 dòng JSON kết thúc bởi `\n`, mã hóa UTF-8) dùng `Gson`
- **Cơ sở dữ liệu:** SQLite (`sqlite-jdbc`, bật chế độ `WAL` & `PRAGMA foreign_keys = ON`, tự khởi tạo file `gpa_system.db` và dữ liệu mẫu khi chạy lần đầu; tầng DAO `DatabaseManager` tách biệt sẵn sàng chuyển đổi sang MySQL)
- **Giao diện Client:** Java Swing hiện đại, mọi thao tác mạng chạy trên `SwingWorker` để không đơ giao diện; **100% logic tính toán GPA/CPA nằm ở Server**

---

## 2. Cấu trúc Thư mục

```text
remote-gpa-calculator/
├── pom.xml
├── README.md
└── src/
    ├── main/java/com/remotegpa/
    │   ├── common/
    │   │   ├── ProtocolConstants.java      # Hằng số cổng, timeout, 7 lệnh giao thức, mã trạng thái
    │   │   ├── Request.java                # Gói tin yêu cầu {action, token, payload}
    │   │   ├── Response.java               # Gói tin phản hồi {status, code, message, data}
    │   │   ├── CourseDTO.java              # Thông tin môn học (tín chỉ, điểm 10, excluded, điểm 4, chữ)
    │   │   ├── GpaResultDTO.java           # Kết quả tính GPA học kỳ
    │   │   ├── SemesterRecordDTO.java      # Bản ghi 1 học kỳ đã lưu
    │   │   ├── TranscriptDTO.java          # Bảng điểm toàn khóa + CPA tích lũy
    │   │   └── SimulationResultDTO.java    # Kết quả mô phỏng điểm mục tiêu
    │   ├── server/
    │   │   ├── GpaServer.java              # ServerSocket cổng 8888, FixedThreadPool, graceful shutdown
    │   │   ├── ClientHandler.java          # Xử lý từng kết nối Client (NDJSON, bắt ngoại lệ mạng & JSON)
    │   │   ├── GpaService.java             # Nghiệp vụ tính GPA/CPA, mô phỏng mục tiêu, sinh CSV
    │   │   ├── DatabaseManager.java        # Tầng DAO SQLite (tạo bảng, SHA-256 + salt, seed mẫu, CRUD)
    │   │   └── ServerLogger.java           # Ghi log thời gian thực an toàn đa luồng (console + server.log)
    │   └── client/
    │       ├── NetworkClient.java          # Quản lý TCP Socket, timeout, gửi/nhận NDJSON
    │       ├── LoginFrame.java             # Giao diện Đăng nhập / Đăng ký (Swing + SwingWorker)
    │       └── MainDashboardFrame.java     # Bảng điều khiển 3 tab: Tính/Lưu GPA, Bảng điểm & CSV, Mô phỏng
    └── test/java/com/remotegpa/
        └── ConcurrencyIntegrationTest.java # Kiểm thử 5 Client song song + JSON lỗi + ngắt kết nối đột ngột
```

---

## 3. Hướng dẫn Cài đặt & Chạy Hệ thống

### Yêu cầu môi trường
- **JDK 17+** (`java -version` và `javac -version`)
- **Apache Maven 3.8+** (`mvn -version`)

Trên Ubuntu/Debian, cài đặt nhanh bằng lệnh:
```bash
sudo apt update && sudo apt install -y openjdk-17-jdk maven
```

### Bước 1: Di chuyển vào thư mục dự án & Biên dịch
> **Lưu ý quan trọng:** Phải chạy lệnh `mvn` bên trong thư mục chứa file `pom.xml`.

```bash
cd "/home/danh/Documents/Lap Trinh Mang May Tinh/remote-gpa-calculator"
mvn clean compile
```

### Bước 2: Chạy bộ Kiểm thử tự động (5 Client song song + Kiểm thử lỗi)
```bash
mvn test
```

### Bước 3: Khởi chạy Server và nhiều Client cùng lúc

1. **Terminal 1 — Khởi chạy TCP Server (cổng `8888`):**
   ```bash
   cd "/home/danh/Documents/Lap Trinh Mang May Tinh/remote-gpa-calculator"
   mvn exec:java -Dexec.mainClass="com.remotegpa.server.GpaServer"
   ```
   Khi chạy lần đầu, Server tự tạo `gpa_system.db` và tài khoản mẫu:
   - **MSSV:** `2180600001`
   - **Mật khẩu:** `123456`
   - **Dữ liệu sẵn có:** 2 học kỳ mẫu (`HK1 2024-2025` và `HK2 2024-2025`) để đăng nhập xem bảng điểm và CPA ngay lập tức.

2. **Terminal 2, 3, 4... — Mở đồng thời nhiều Client Java Swing:**
   ```bash
   cd "/home/danh/Documents/Lap Trinh Mang May Tinh/remote-gpa-calculator"
   mvn exec:java -Dexec.mainClass="com.remotegpa.client.LoginFrame"
   ```
   Bạn có thể mở nhiều cửa sổ `LoginFrame` trên các Terminal khác nhau cùng kết nối tới `127.0.0.1:8888` (hoặc IP LAN của máy chạy Server) để kiểm chứng khả năng phục vụ đồng thời đa luồng.

---

## 4. Đặc tả Giao thức Tầng Ứng dụng (NDJSON over TCP)

Mọi thông điệp truyền trên TCP là **1 chuỗi JSON trên 1 dòng duy nhất kết thúc bằng `\n`** (UTF-8):

- **Yêu cầu (Client $\rightarrow$ Server):**
  ```json
  {"action": "COMMAND_NAME", "token": "session_token", "payload": {...}}
  ```
- **Phản hồi (Server $\rightarrow$ Client):**
  ```json
  {"status": "SUCCESS", "code": 200, "message": "...", "data": {...}}
  ```

### Bảng đặc tả 7 lệnh giao thức

| STT | Action | Yêu cầu Token | Payload từ Client | Data trả về từ Server | Mã trạng thái |
| :-: | :--- | :-: | :--- | :--- | :--- |
| 1 | `REGISTER` | Không | `studentId`, `fullName`, `password` | `studentId`, `fullName` | `201`, `400`, `409` |
| 2 | `LOGIN` | Không | `studentId`, `password` | `sessionToken`, `studentId`, `fullName` | `200`, `400`, `401` |
| 3 | `CALC_GPA` | Có | `courses[]` (`courseName`, `credits`, `score10`, `excluded`) | `gpa10`, `gpa4`, `countedCredits`, `earnedCredits`, `totalCredits`, `classification`, `courses[]` | `200`, `400`, `401` |
| 4 | `SAVE_RECORD` | Có | `semesterName`, `courses[]` | `SemesterRecordDTO` (Server tự tính lại GPA trước khi lưu vào SQLite) | `200`, `400`, `401` |
| 5 | `GET_TRANSCRIPT` | Có | `{}` | `TranscriptDTO` (toàn bộ học kỳ, `cpa10`, `cpa4`, `totalCountedCredits`, `totalEarnedCredits`, `classification`) | `200`, `401` |
| 6 | `SIMULATE_TARGET` | Có | `currentCpa`, `earnedCredits`, `remainingCredits`, `targetCpa` | `requiredGpa4`, `maxPossibleCpa`, `achievable`, `suggestedGrade`, `warning` | `200`, `400`, `401` |
| 7 | `EXPORT_CSV` | Có | `{}` | `fileName`, `csvContent` | `200`, `401` |

### Quy tắc nghiệp vụ quy đổi điểm (Thực thi hoàn toàn trên Server)
- **Thang 10 $\rightarrow$ Thang 4:** `8.5–10.0` $\rightarrow$ `A (4.0)` | `7.0–8.4` $\rightarrow$ `B (3.0)` | `5.5–6.9` $\rightarrow$ `C (2.0)` | `4.0–5.4` $\rightarrow$ `D (1.0)` | `< 4.0` $\rightarrow$ `F (0.0)` (tính vào mẫu số GPA nhưng **không** cộng vào tín chỉ tích lũy).
- **Môn loại trừ (`excluded = true`):** GDTC, GDQP, Kỹ năng mềm bị loại hoàn toàn khỏi công thức GPA/CPA.
- **Xếp loại theo hệ 4:** `3.60–4.00` Xuất sắc | `3.20–3.59` Giỏi | `2.50–3.19` Khá | `2.00–2.49` Trung bình | `< 2.00` Yếu.

---

## 5. Các Sơ đồ Thiết kế (Mermaid)

### 5.1. Sơ đồ Kiến trúc Hệ thống (System Architecture)

```mermaid
flowchart LR
    subgraph Clients["Tầng Client (Java Swing + SwingWorker)"]
        C1["Client 1: LoginFrame / MainDashboardFrame"]
        C2["Client 2: LoginFrame / MainDashboardFrame"]
        CN["Client N: NetworkClient"]
    end

    subgraph Server["TCP Server (GpaServer - Port 8888)"]
        SS["ServerSocket (accept loop)"]
        POOL["ExecutorService (FixedThreadPool)"]
        H1["ClientHandler Thread 1"]
        H2["ClientHandler Thread 2"]
        SESS["ConcurrentHashMap (Session Tokens)"]
        SVC["GpaService (GPA / CPA / Simulation / CSV)"]
        DAO["DatabaseManager (DAO Layer)"]
        LOG["ServerLogger (Console + server.log)"]
    end

    DB[("SQLite Database: gpa_system.db")]

    C1 <-->|"TCP Socket (NDJSON)"| SS
    C2 <-->|"TCP Socket (NDJSON)"| SS
    CN <-->|"TCP Socket (NDJSON)"| SS

    SS --> POOL
    POOL --> H1
    POOL --> H2
    H1 --> SESS
    H2 --> SESS
    H1 --> SVC
    H2 --> SVC
    H1 --> DAO
    H2 --> DAO
    H1 --> LOG
    H2 --> LOG
    DAO <-->|"JDBC (WAL Mode)"| DB
```

### 5.2. Sơ đồ Tuần tự luồng `CALC_GPA` (Sequence Diagram)

```mermaid
sequenceDiagram
    actor User as Sinh viên
    participant UI as MainDashboardFrame (EDT)
    participant Worker as SwingWorker (Background)
    participant Net as NetworkClient (TCP Socket)
    participant Handler as ClientHandler (Server Thread)
    participant Session as ConcurrentHashMap
    participant Service as GpaService

    User->>UI: Nhập danh sách môn học & bấm "Tính GPA"
    UI->>Worker: Khởi chạy SwingWorker (không đơ UI)
    Worker->>Net: calcGpa(courses)
    Net->>Handler: Gửi 1 dòng NDJSON: {"action":"CALC_GPA","token":"...","payload":{"courses":[...]}}\n
    Handler->>Handler: Parse JSON bằng Gson (bắt JsonSyntaxException)
    Handler->>Session: Kiểm tra token hợp lệ
    alt Token không hợp lệ
        Handler-->>Net: {"status":"ERROR","code":401,"message":"Phiên đăng nhập không hợp lệ"}\n
    else Token hợp lệ
        Handler->>Service: calculateGpa(courses)
        Service->>Service: Loại môn excluded, quy đổi thang 4, tính GPA & xếp loại
        Service-->>Handler: GpaResultDTO
        Handler-->>Net: {"status":"SUCCESS","code":200,"data":{gpa10,gpa4,countedCredits,earnedCredits,classification}}\n
    end
    Net-->>Worker: Response (GpaResultDTO)
    Worker-->>UI: done() cập nhật thẻ kết quả & cột điểm chữ trên EDT
    UI-->>User: Hiển thị GPA hệ 10, hệ 4 và xếp loại
```

### 5.3. Sơ đồ Thực thể Kết hợp Cơ sở dữ liệu (ERD)

```mermaid
erDiagram
    STUDENTS {
        TEXT student_id PK "Mã số sinh viên"
        TEXT full_name "Họ và tên"
        TEXT password_hash "SHA-256(salt + password)"
        TEXT salt "Muối ngẫu nhiên 16 byte"
        TEXT created_at "Thời điểm tạo"
    }

    SEMESTERS {
        INTEGER id PK "ID học kỳ tự tăng"
        TEXT student_id FK "Khóa ngoại tới STUDENTS"
        TEXT semester_name "Tên học kỳ"
        REAL gpa10 "GPA thang 10"
        REAL gpa4 "GPA thang 4"
        INTEGER counted_credits "Tín chỉ tính mẫu số GPA"
        INTEGER earned_credits "Tín chỉ tích lũy đạt"
        TEXT classification "Xếp loại học lực"
        TEXT created_at "Thời điểm lưu"
    }

    COURSES {
        INTEGER id PK "ID môn học tự tăng"
        INTEGER semester_id FK "Khóa ngoại tới SEMESTERS"
        TEXT course_name "Tên môn học"
        INTEGER credits "Số tín chỉ"
        REAL score10 "Điểm hệ 10"
        REAL score4 "Điểm hệ 4"
        TEXT letter_grade "Điểm chữ (A/B/C/D/F)"
        INTEGER excluded "1: Loại khỏi GPA, 0: Tính GPA"
    }

    STUDENTS ||--o{ SEMESTERS : "sở hữu nhiều học kỳ"
    SEMESTERS ||--o{ COURSES : "gồm nhiều môn học"
```
