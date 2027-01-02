package app.englishtalk;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 화면과 무관한 판단 코드. 자동 시험 대상입니다. */
final class Study {
    // ① 원칙
    static final int REVIEW = 0; // 날짜 대신 '복습'을 고른 상태
    static final LocalTime[] REMINDER_TIMES = { // 이른 시각부터
            LocalTime.of(9, 0), LocalTime.of(12, 30), LocalTime.of(18, 30), LocalTime.of(22, 0)};

    // ② 기본 동작
    static List<Expression> cards(int level, int day, Set<String> reviewMarks) {
        List<Expression> result = new ArrayList<>();
        for (Expression e : Expressions.ALL) {
            boolean wanted = day == REVIEW ? reviewMarks.contains(e.english) : e.level == level && e.day == day;
            if (wanted) result.add(e);
        }
        return result;
    }

    /** 따라 말할 시간: 단어 수에 비례 */
    static long pauseMillis(String sentence) {
        return 1000L + 450L * sentence.split(" ").length;
    }

    /** 지금 이후의 가장 가까운 알림 시각 */
    static ZonedDateTime nextReminder(ZonedDateTime now) {
        for (LocalTime time : REMINDER_TIMES) {
            ZonedDateTime at = now.with(time);
            if (at.isAfter(now)) return at;
        }
        return now.plusDays(1).with(REMINDER_TIMES[0]);
    }

    /** 오늘 한 번도 공부하지 않았을 때만 알림 */
    static boolean needsReminder(String lastStudied, LocalDate today) {
        return !today.toString().equals(lastStudied);
    }

    static int lastDay() {
        return Expressions.ALL[Expressions.ALL.length - 1].day;
    }

    /** 인식 후보 중 하나라도 정답과 같으면 맞음 */
    static boolean matches(String answer, List<String> heard) {
        String target = normalize(answer);
        for (String candidate : heard) {
            if (normalize(candidate).equals(target)) return true;
        }
        return false;
    }

    // ③ 예외: 음성 인식은 줄임말을 풀어 쓰거나 문장부호를 빼고 돌려줄 수 있음
    static String normalize(String text) {
        return text.toLowerCase(Locale.US)
                .replace('’', '\'')
                .replace("can't", "can not")
                .replace("won't", "will not")
                .replace("cannot", "can not")
                .replace("let's", "let us")
                .replace("n't", " not")
                .replace("'m", " am")
                .replace("'re", " are")
                .replace("'ve", " have")
                .replace("'ll", " will")
                .replace("'s", " is")
                .replace("'d", " would")
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll(" +", " ")
                .trim();
    }
}
