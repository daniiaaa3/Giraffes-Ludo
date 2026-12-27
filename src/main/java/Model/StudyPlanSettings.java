package Model;

/** Local study targets, independent of match rules and question difficulty. */
public record StudyPlanSettings(int dailyGoal, int sessionLimit) {
    public static final int MIN_GOAL = 1;
    public static final int MAX_GOAL = 40;
    public static final int MAX_SESSION = 20;
    public static final StudyPlanSettings DEFAULT = new StudyPlanSettings(5, 5);

    public StudyPlanSettings {
        if (dailyGoal < MIN_GOAL || dailyGoal > MAX_GOAL) {
            throw new IllegalArgumentException("The daily goal must be between 1 and 40.");
        }
        if (sessionLimit < 1 || sessionLimit > MAX_SESSION) {
            throw new IllegalArgumentException("A session must contain between 1 and 20 questions.");
        }
    }
}
