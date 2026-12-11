package com.remotegpa.common;

import java.util.ArrayList;
import java.util.List;

/**
 * Data Transfer Object representing a student's full academic transcript and cumulative CPA.
 */
public class TranscriptDTO {

    private String studentId;
    private String fullName;
    private double cpa10;
    private double cpa4;
    private int totalCountedCredits;
    private int totalEarnedCredits;
    private String classification;
    private List<SemesterRecordDTO> semesters = new ArrayList<>();

    public TranscriptDTO() {
    }

    public TranscriptDTO(String studentId, String fullName, double cpa10, double cpa4,
                         int totalCountedCredits, int totalEarnedCredits,
                         String classification, List<SemesterRecordDTO> semesters) {
        this.studentId = studentId;
        this.fullName = fullName;
        this.cpa10 = cpa10;
        this.cpa4 = cpa4;
        this.totalCountedCredits = totalCountedCredits;
        this.totalEarnedCredits = totalEarnedCredits;
        this.classification = classification;
        this.semesters = semesters != null ? semesters : new ArrayList<>();
    }

    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public double getCpa10() {
        return cpa10;
    }

    public void setCpa10(double cpa10) {
        this.cpa10 = cpa10;
    }

    public double getCpa4() {
        return cpa4;
    }

    public void setCpa4(double cpa4) {
        this.cpa4 = cpa4;
    }

    public int getTotalCountedCredits() {
        return totalCountedCredits;
    }

    public void setTotalCountedCredits(int totalCountedCredits) {
        this.totalCountedCredits = totalCountedCredits;
    }

    public int getTotalEarnedCredits() {
        return totalEarnedCredits;
    }

    public void setTotalEarnedCredits(int totalEarnedCredits) {
        this.totalEarnedCredits = totalEarnedCredits;
    }

    public String getClassification() {
        return classification;
    }

    public void setClassification(String classification) {
        this.classification = classification;
    }

    public List<SemesterRecordDTO> getSemesters() {
        return semesters;
    }

    public void setSemesters(List<SemesterRecordDTO> semesters) {
        this.semesters = semesters;
    }
}
