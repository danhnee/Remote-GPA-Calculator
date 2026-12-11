package com.remotegpa.common;

import java.util.ArrayList;
import java.util.List;

/**
 * Data Transfer Object representing a saved semester transcript record.
 */
public class SemesterRecordDTO {

    private int recordId;
    private String semesterName;
    private String createdAt;
    private double gpa10;
    private double gpa4;
    private int countedCredits;
    private int earnedCredits;
    private String classification;
    private List<CourseDTO> courses = new ArrayList<>();

    public SemesterRecordDTO() {
    }

    public SemesterRecordDTO(int recordId, String semesterName, String createdAt,
                             double gpa10, double gpa4, int countedCredits, int earnedCredits,
                             String classification, List<CourseDTO> courses) {
        this.recordId = recordId;
        this.semesterName = semesterName;
        this.createdAt = createdAt;
        this.gpa10 = gpa10;
        this.gpa4 = gpa4;
        this.countedCredits = countedCredits;
        this.earnedCredits = earnedCredits;
        this.classification = classification;
        this.courses = courses != null ? courses : new ArrayList<>();
    }

    public int getRecordId() {
        return recordId;
    }

    public void setRecordId(int recordId) {
        this.recordId = recordId;
    }

    public String getSemesterName() {
        return semesterName;
    }

    public void setSemesterName(String semesterName) {
        this.semesterName = semesterName;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public double getGpa10() {
        return gpa10;
    }

    public void setGpa10(double gpa10) {
        this.gpa10 = gpa10;
    }

    public double getGpa4() {
        return gpa4;
    }

    public void setGpa4(double gpa4) {
        this.gpa4 = gpa4;
    }

    public int getCountedCredits() {
        return countedCredits;
    }

    public void setCountedCredits(int countedCredits) {
        this.countedCredits = countedCredits;
    }

    public int getEarnedCredits() {
        return earnedCredits;
    }

    public void setEarnedCredits(int earnedCredits) {
        this.earnedCredits = earnedCredits;
    }

    public String getClassification() {
        return classification;
    }

    public void setClassification(String classification) {
        this.classification = classification;
    }

    public List<CourseDTO> getCourses() {
        return courses;
    }

    public void setCourses(List<CourseDTO> courses) {
        this.courses = courses;
    }
}
