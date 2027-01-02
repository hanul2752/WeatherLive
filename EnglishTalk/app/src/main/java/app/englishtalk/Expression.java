package app.englishtalk;

final class Expression {
    final int level;
    final int day;
    final String english;
    final String korean;

    Expression(int level, int day, String english, String korean) {
        this.level = level;
        this.day = day;
        this.english = english;
        this.korean = korean;
    }
}
