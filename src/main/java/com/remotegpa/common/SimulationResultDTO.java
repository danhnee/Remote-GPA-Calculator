package com.remotegpa.common;

/**
 * Data Transfer Object representing the Server-computed target CPA simulation result.
 */
public class SimulationResultDTO {

    private double currentCpa;
    private int earnedCredits;
    private int remainingCredits;
    private double targetCpa;
    private double requiredGpa4;
    private double maxPossibleCpa;
    private boolean achievable;
    private String suggestedGrade;
    private String warning;

    public SimulationResultDTO() {
    }

    public SimulationResultDTO(double currentCpa, int earnedCredits, int remainingCredits,
                               double targetCpa, double requiredGpa4, double maxPossibleCpa,
                               boolean achievable, String suggestedGrade, String warning) {
        this.currentCpa = currentCpa;
        this.earnedCredits = earnedCredits;
        this.remainingCredits = remainingCredits;
        this.targetCpa = targetCpa;
        this.requiredGpa4 = requiredGpa4;
        this.maxPossibleCpa = maxPossibleCpa;
        this.achievable = achievable;
        this.suggestedGrade = suggestedGrade;
        this.warning = warning;
    }

    public double getCurrentCpa() {
        return currentCpa;
    }

    public void setCurrentCpa(double currentCpa) {
        this.currentCpa = currentCpa;
    }

    public int getEarnedCredits() {
        return earnedCredits;
    }

    public void setEarnedCredits(int earnedCredits) {
        this.earnedCredits = earnedCredits;
    }

    public int getRemainingCredits() {
        return remainingCredits;
    }

    public void setRemainingCredits(int remainingCredits) {
        this.remainingCredits = remainingCredits;
    }

    public double getTargetCpa() {
        return targetCpa;
    }

    public void setTargetCpa(double targetCpa) {
        this.targetCpa = targetCpa;
    }

    public double getRequiredGpa4() {
        return requiredGpa4;
    }

    public void setRequiredGpa4(double requiredGpa4) {
        this.requiredGpa4 = requiredGpa4;
    }

    public double getMaxPossibleCpa() {
        return maxPossibleCpa;
    }

    public void setMaxPossibleCpa(double maxPossibleCpa) {
        this.maxPossibleCpa = maxPossibleCpa;
    }

    public boolean isAchievable() {
        return achievable;
    }

    public void setAchievable(boolean achievable) {
        this.achievable = achievable;
    }

    public String getSuggestedGrade() {
        return suggestedGrade;
    }

    public void setSuggestedGrade(String suggestedGrade) {
        this.suggestedGrade = suggestedGrade;
    }

    public String getWarning() {
        return warning;
    }

    public void setWarning(String warning) {
        this.warning = warning;
    }
}
