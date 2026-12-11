package com.remotegpa.server;

import com.remotegpa.common.CourseDTO;
import com.remotegpa.common.GpaResultDTO;
import com.remotegpa.common.SemesterRecordDTO;
import com.remotegpa.common.SimulationResultDTO;
import com.remotegpa.common.TranscriptDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Core academic calculation service executed EXCLUSIVELY on the Server.
 * Handles 10-to-4 scale conversion, GPA/CPA aggregation, target simulation, and CSV generation.
 */
public class GpaService {

    public double convertScore10To4(double score10) {
        if (score10 < 0.0 || score10 > 10.0 || Double.isNaN(score10)) {
            throw new IllegalArgumentException("Diem he 10 phai nam trong khoang [0.0, 10.0]: " + score10);
        }
        if (score10 >= 8.5) {
            return 4.0;
        } else if (score10 >= 7.0) {
            return 3.0;
        } else if (score10 >= 5.5) {
            return 2.0;
        } else if (score10 >= 4.0) {
            return 1.0;
        } else {
            return 0.0;
        }
    }

    public String convertScore10ToLetter(double score10) {
        if (score10 >= 8.5) {
            return "A";
        } else if (score10 >= 7.0) {
            return "B";
        } else if (score10 >= 5.5) {
            return "C";
        } else if (score10 >= 4.0) {
            return "D";
        } else {
            return "F";
        }
    }

    public String classifyGpa4(double gpa4) {
        if (gpa4 >= 3.60) {
            return "Xuất sắc";
        } else if (gpa4 >= 3.20) {
            return "Giỏi";
        } else if (gpa4 >= 2.50) {
            return "Khá";
        } else if (gpa4 >= 2.00) {
            return "Trung bình";
        } else {
            return "Yếu";
        }
    }

    /**
     * Calculates semester GPA on both 10-point and 4-point scales.
     * Rules:
     * - Courses with excluded=true are omitted from GPA/CPA calculation.
     * - Courses with F (< 4.0) are included in countedCredits (GPA denominator)
     *   but NOT added to earnedCredits (accumulated credits).
     */
    public GpaResultDTO calculateGpa(List<CourseDTO> inputCourses) {
        if (inputCourses == null || inputCourses.isEmpty()) {
            throw new IllegalArgumentException("Danh sach mon hoc khong duoc rong.");
        }

        double sumScore10 = 0.0;
        double sumScore4 = 0.0;
        int countedCredits = 0;
        int earnedCredits = 0;
        int totalCredits = 0;

        List<CourseDTO> computedCourses = new ArrayList<>();
        for (CourseDTO raw : inputCourses) {
            if (raw == null) {
                throw new IllegalArgumentException("Thong tin mon hoc khong hop le.");
            }
            String name = raw.getCourseName() != null ? raw.getCourseName().trim() : "";
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Ten mon hoc khong duoc de trong.");
            }
            if (raw.getCredits() <= 0 || raw.getCredits() > 20) {
                throw new IllegalArgumentException("So tin chi khong hop le cho mon '" + name + "': " + raw.getCredits());
            }

            double score10 = round2(raw.getScore10());
            double score4 = convertScore10To4(score10);
            String letter = convertScore10ToLetter(score10);

            CourseDTO computed = new CourseDTO(name, raw.getCredits(), score10, raw.isExcluded(), score4, letter);
            computedCourses.add(computed);

            totalCredits += raw.getCredits();
            if (!raw.isExcluded()) {
                sumScore10 += score10 * raw.getCredits();
                sumScore4 += score4 * raw.getCredits();
                countedCredits += raw.getCredits();
                if (score10 >= 4.0) {
                    earnedCredits += raw.getCredits();
                }
            }
        }

        double gpa10 = countedCredits > 0 ? round2(sumScore10 / countedCredits) : 0.0;
        double gpa4 = countedCredits > 0 ? round2(sumScore4 / countedCredits) : 0.0;
        String classification = classifyGpa4(gpa4);

        return new GpaResultDTO(gpa10, gpa4, countedCredits, earnedCredits, totalCredits, classification, computedCourses);
    }

    /**
     * Aggregates all non-excluded courses across all semesters to compute exact cumulative CPA.
     */
    public TranscriptDTO buildTranscript(String studentId, String fullName, List<SemesterRecordDTO> semesters) {
        double totalWeighted10 = 0.0;
        double totalWeighted4 = 0.0;
        int totalCountedCredits = 0;
        int totalEarnedCredits = 0;

        if (semesters != null) {
            for (SemesterRecordDTO sem : semesters) {
                for (CourseDTO c : sem.getCourses()) {
                    if (!c.isExcluded()) {
                        totalWeighted10 += c.getScore10() * c.getCredits();
                        totalWeighted4 += c.getScore4() * c.getCredits();
                        totalCountedCredits += c.getCredits();
                        if (c.getScore10() >= 4.0) {
                            totalEarnedCredits += c.getCredits();
                        }
                    }
                }
            }
        }

        double cpa10 = totalCountedCredits > 0 ? round2(totalWeighted10 / totalCountedCredits) : 0.0;
        double cpa4 = totalCountedCredits > 0 ? round2(totalWeighted4 / totalCountedCredits) : 0.0;
        String classification = classifyGpa4(cpa4);

        return new TranscriptDTO(
            studentId, fullName, cpa10, cpa4,
            totalCountedCredits, totalEarnedCredits, classification,
            semesters != null ? semesters : new ArrayList<>()
        );
    }

    /**
     * Simulates minimum average 4.0-scale GPA needed in remaining credits to reach target CPA.
     */
    public SimulationResultDTO simulateTarget(double currentCpa, int earnedCredits,
                                              int remainingCredits, double targetCpa) {
        if (currentCpa < 0.0 || currentCpa > 4.0) {
            throw new IllegalArgumentException("CPA hien tai phai trong khoang [0.0, 4.0].");
        }
        if (targetCpa < 0.0 || targetCpa > 4.0) {
            throw new IllegalArgumentException("CPA muc tieu phai trong khoang [0.0, 4.0].");
        }
        if (earnedCredits < 0) {
            throw new IllegalArgumentException("So tin chi da tich luy khong duoc am.");
        }
        if (remainingCredits <= 0) {
            throw new IllegalArgumentException("So tin chi con lai phai lon hon 0.");
        }

        int totalCredits = earnedCredits + remainingCredits;
        double requiredRaw = (targetCpa * totalCredits - currentCpa * earnedCredits) / remainingCredits;
        double requiredGpa4 = round2(requiredRaw);
        double maxPossibleCpa = round2((currentCpa * earnedCredits + 4.0 * remainingCredits) / totalCredits);

        boolean achievable = requiredRaw <= 4.0 + 1e-9;
        String warning = "";
        String suggestedGrade;

        if (!achievable) {
            warning = String.format(
                Locale.US,
                "CẢNH BÁO: Điểm trung bình cần đạt (%.2f/4.0) vượt quá mức tối đa 4.0! "
                    + "CPA tối đa có thể đạt được nếu đạt toàn bộ điểm A cho %d tín chỉ còn lại là %.2f.",
                requiredGpa4, remainingCredits, maxPossibleCpa
            );
            suggestedGrade = "Không khả thi (> 4.0)";
        } else if (requiredRaw <= 0.0) {
            requiredGpa4 = 0.0;
            suggestedGrade = "Đã vượt mục tiêu (chỉ cần qua môn)";
        } else if (requiredGpa4 >= 3.60) {
            suggestedGrade = "Cần hầu hết điểm A (8.5 - 10.0)";
        } else if (requiredGpa4 >= 3.00) {
            suggestedGrade = "Cần trung bình từ B đến A (7.0 - 8.5+)";
        } else if (requiredGpa4 >= 2.00) {
            suggestedGrade = "Cần trung bình từ C đến B (5.5 - 7.5)";
        } else {
            suggestedGrade = "Cần trung bình từ D đến C (4.0 - 6.0)";
        }

        return new SimulationResultDTO(
            round2(currentCpa), earnedCredits, remainingCredits, round2(targetCpa),
            requiredGpa4, maxPossibleCpa, achievable, suggestedGrade, warning
        );
    }

    /**
     * Generates a UTF-8 CSV report string for the student's transcript.
     */
    public String generateCsv(TranscriptDTO transcript) {
        StringBuilder sb = new StringBuilder();
        sb.append("MSSV,HoTen,CPA_He10,CPA_He4,TinChiTinhGPA,TinChiTichLuy,XepLoaiToanKhoa\n");
        sb.append(csvEscape(transcript.getStudentId())).append(',')
            .append(csvEscape(transcript.getFullName())).append(',')
            .append(String.format(Locale.US, "%.2f", transcript.getCpa10())).append(',')
            .append(String.format(Locale.US, "%.2f", transcript.getCpa4())).append(',')
            .append(transcript.getTotalCountedCredits()).append(',')
            .append(transcript.getTotalEarnedCredits()).append(',')
            .append(csvEscape(transcript.getClassification())).append("\n\n");

        sb.append("HocKy,TenMonHoc,SoTinChi,DiemHe10,DiemHe4,DiemChu,KhongTinhGPA,GPA_HK_He10,GPA_HK_He4,XepLoaiHK\n");
        for (SemesterRecordDTO sem : transcript.getSemesters()) {
            for (CourseDTO c : sem.getCourses()) {
                sb.append(csvEscape(sem.getSemesterName())).append(',')
                    .append(csvEscape(c.getCourseName())).append(',')
                    .append(c.getCredits()).append(',')
                    .append(String.format(Locale.US, "%.2f", c.getScore10())).append(',')
                    .append(String.format(Locale.US, "%.2f", c.getScore4())).append(',')
                    .append(csvEscape(c.getLetterGrade())).append(',')
                    .append(c.isExcluded() ? "Co" : "Khong").append(',')
                    .append(String.format(Locale.US, "%.2f", sem.getGpa10())).append(',')
                    .append(String.format(Locale.US, "%.2f", sem.getGpa4())).append(',')
                    .append(csvEscape(sem.getClassification())).append('\n');
            }
        }
        return sb.toString();
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
