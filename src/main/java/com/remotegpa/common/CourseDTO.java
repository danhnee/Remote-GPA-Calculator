package com.remotegpa.common;

/**
 * Data Transfer Object representing a single academic course.
 * score4 and letterGrade are always computed on the Server side.
 */
public class CourseDTO {

    private String courseName;
    private int credits;
    private double score10;
    private boolean excluded;
    private double score4;
    private String letterGrade;

    public CourseDTO() {
    }

    public CourseDTO(String courseName, int credits, double score10, boolean excluded) {
        this.courseName = courseName;
        this.credits = credits;
        this.score10 = score10;
        this.excluded = excluded;
    }

    public CourseDTO(String courseName, int credits, double score10, boolean excluded,
                     double score4, String letterGrade) {
        this.courseName = courseName;
        this.credits = credits;
        this.score10 = score10;
        this.excluded = excluded;
        this.score4 = score4;
        this.letterGrade = letterGrade;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public int getCredits() {
        return credits;
    }

    public void setCredits(int credits) {
        this.credits = credits;
    }

    public double getScore10() {
        return score10;
    }

    public void setScore10(double score10) {
        this.score10 = score10;
    }

    public boolean isExcluded() {
        return excluded;
    }

    public void setExcluded(boolean excluded) {
        this.excluded = excluded;
    }

    public double getScore4() {
        return score4;
    }

    public void setScore4(double score4) {
        this.score4 = score4;
    }

    public String getLetterGrade() {
        return letterGrade;
    }

    public void setLetterGrade(String letterGrade) {
        this.letterGrade = letterGrade;
    }
}
