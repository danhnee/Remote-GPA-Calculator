package com.remotegpa.common;

import java.util.ArrayList;
import java.util.List;

/**
 * Data Transfer Object representing the Server-computed GPA calculation result.
 */
public class GpaResultDTO {

    private double gpa10;
    private double gpa4;
    private int countedCredits;
    private int earnedCredits;
    private int totalCredits;
    private String classification;
    private List<CourseDTO> courses = new ArrayList<>();

    public GpaResultDTO() {
    }

    public GpaResultDTO(double gpa10, double gpa4, int countedCredits, int earnedCredits,
                        int totalCredits, String classification, List<CourseDTO> courses) {
        this.gpa10 = gpa10;
        this.gpa4 = gpa4;
        this.countedCredits = countedCredits;
        this.earnedCredits = earnedCredits;
        this.totalCredits = totalCredits;
        this.classification = classification;
        this.courses = courses != null ? courses : new ArrayList<>();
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

    public int getTotalCredits() {
        return totalCredits;
    }

    public void setTotalCredits(int totalCredits) {
        this.totalCredits = totalCredits;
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
