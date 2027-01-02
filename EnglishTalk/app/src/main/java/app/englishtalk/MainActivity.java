package app.englishtalk;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    // ① 원칙
    private static final int SPEECH_REQUEST = 1;
    private static final int REPEATS = 3;
    private static final String KEY_LEVEL = "level";
    private static final String KEY_DAY = "day";
    private static final String KEY_QUIZ = "quiz";
    private static final String KEY_MARKS = "reviewMarks";
    private static final String KEY_INDEX = "index";
    private static final String KEY_REVEALED = "revealed";
    private static final String KEY_RESULT = "result";

    private SharedPreferences prefs;
    private TextToSpeech tts;
    private boolean ttsReady;

    private Set<String> marks;
    private List<Expression> cards;
    private int level;
    private int day;
    private boolean quiz;      // 뜻 보고 말하기
    private int index;
    private boolean revealed;  // 정답 공개 여부
    private String result = "";

    private final List<Button> levelButtons = new ArrayList<>();
    private final List<Button> dayButtons = new ArrayList<>();
    private Button studyButton, quizButton, listenButton, repeatButton, speakButton, revealButton,
            againButton, knownButton, prevButton, nextButton;
    private TextView counter, korean, english, resultView;

    // ② 기본 동작
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("study", MODE_PRIVATE);
        marks = new HashSet<>(prefs.getStringSet(KEY_MARKS, new HashSet<>()));
        level = prefs.getInt(KEY_LEVEL, 0);
        day = prefs.getInt(KEY_DAY, 1);
        quiz = prefs.getBoolean(KEY_QUIZ, false);
        cards = Study.cards(level, day, marks);
        index = prefs.getInt(KEY_INDEX, 0); // 마지막으로 보던 문장부터
        if (state != null) {
            revealed = state.getBoolean(KEY_REVEALED);
            result = state.getString(KEY_RESULT, "");
        }
        buildScreen();
        tts = new TextToSpeech(this, status -> ttsReady = status == TextToSpeech.SUCCESS
                && tts.setLanguage(Locale.US) >= TextToSpeech.LANG_AVAILABLE);
        render();
        Reminder.schedule(this);
        // ③ 예외: Android 13 이상은 알림 허용을 물어야 함
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 0);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(KEY_REVEALED, revealed);
        out.putString(KEY_RESULT, result);
    }

    @Override
    protected void onDestroy() {
        tts.shutdown();
        super.onDestroy();
    }

    private void buildScreen() {
        LinearLayout root = column();
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout levels = row(root);
        for (int l = 0; l < Expressions.LEVELS.length; l++) {
            int target = l;
            levelButtons.add(button(levels, Expressions.LEVELS[l], v -> openLevel(target)));
        }

        LinearLayout days = row(root);
        for (int d = 1; d <= Study.lastDay(); d++) {
            int target = d;
            dayButtons.add(button(days, d + "일", v -> openDay(target)));
        }
        dayButtons.add(button(row(root), "복습", v -> openDay(Study.REVIEW)));

        LinearLayout modes = row(root);
        studyButton = button(modes, "보고 익히기", v -> setQuiz(false));
        quizButton = button(modes, "뜻 보고 말하기", v -> setQuiz(true));

        counter = text(root, 14);
        korean = text(root, 22);
        english = text(root, 30);
        resultView = text(root, 16);

        LinearLayout actions = row(root);
        listenButton = button(actions, "발음 듣기", v -> listen());
        speakButton = button(actions, "말하기", v -> speak());
        repeatButton = button(row(root), "듣고 따라하기 " + REPEATS + "번", v -> repeat());
        revealButton = button(row(root), "정답 보기", v -> {
            Reminder.markStudied(this);
            revealed = true;
            render();
        });

        LinearLayout review = row(root);
        againButton = button(review, "다시 볼게요", v -> mark(true));
        knownButton = button(review, "외웠어요", v -> mark(false));

        LinearLayout moves = row(root);
        prevButton = button(moves, "이전", v -> move(-1));
        nextButton = button(moves, "다음", v -> move(1));

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void render() {
        for (int i = 0; i < levelButtons.size(); i++) {
            // 복습은 모든 단계를 함께 보여주므로 단계를 표시하지 않음
            select(levelButtons.get(i), i == level && day != Study.REVIEW);
        }
        for (int i = 0; i < dayButtons.size(); i++) {
            int buttonDay = i < Study.lastDay() ? i + 1 : Study.REVIEW;
            select(dayButtons.get(i), buttonDay == day);
        }
        select(studyButton, !quiz);
        select(quizButton, quiz);

        boolean hasCard = !cards.isEmpty();
        index = hasCard ? Math.min(index, cards.size() - 1) : 0;
        boolean visible = hasCard && (!quiz || revealed);
        Expression card = hasCard ? cards.get(index) : null;

        counter.setText(hasCard ? (index + 1) + " / " + cards.size()
                + (marks.contains(card.english) ? "  · 복습 표시됨" : "") : "");
        korean.setText(hasCard ? card.korean : "복습할 표현이 없습니다.");
        english.setText(visible ? card.english : hasCard ? "영어로 말해 보세요" : "");
        resultView.setText(result);

        listenButton.setEnabled(visible);
        repeatButton.setEnabled(visible);
        speakButton.setEnabled(hasCard);
        revealButton.setEnabled(hasCard && !visible);
        againButton.setEnabled(hasCard);
        knownButton.setEnabled(hasCard);
        prevButton.setEnabled(index > 0);
        nextButton.setEnabled(index < cards.size() - 1);
    }

    private void openLevel(int target) {
        level = target;
        prefs.edit().putInt(KEY_LEVEL, level).apply();
        openDay(1);
    }

    private void openDay(int target) {
        day = target;
        cards = Study.cards(level, day, marks);
        prefs.edit().putInt(KEY_DAY, day).apply();
        show(0);
    }

    private void setQuiz(boolean on) {
        quiz = on;
        prefs.edit().putBoolean(KEY_QUIZ, quiz).apply();
        show(index);
    }

    private void move(int step) {
        Reminder.markStudied(this);
        show(index + step);
    }

    private void show(int target) {
        if (tts != null) tts.stop();
        index = target;
        prefs.edit().putInt(KEY_INDEX, index).apply();
        revealed = false;
        result = "";
        render();
    }

    private void mark(boolean again) {
        Reminder.markStudied(this);
        String key = cards.get(index).english;
        if (again) marks.add(key); else marks.remove(key);
        prefs.edit().putStringSet(KEY_MARKS, new HashSet<>(marks)).apply();

        boolean removed = day == Study.REVIEW && !again;
        if (removed) cards = Study.cards(level, day, marks);
        // 복습에서 빠지면 같은 자리에 다음 표현이 오고, 그 밖에는 다음으로 넘어감
        show(removed || index == cards.size() - 1 ? index : index + 1);
    }

    private void listen() {
        if (!canListen()) return;
        Reminder.markStudied(this);
        tts.speak(cards.get(index).english, TextToSpeech.QUEUE_FLUSH, null, "card");
    }

    /** 문장을 들려주고, 따라 말할 만큼 쉬기를 반복 */
    private void repeat() {
        if (!canListen()) return;
        Reminder.markStudied(this);
        String sentence = cards.get(index).english;
        tts.stop();
        for (int i = 0; i < REPEATS; i++) {
            tts.speak(sentence, TextToSpeech.QUEUE_ADD, null, "repeat" + i);
            tts.playSilentUtterance(Study.pauseMillis(sentence), TextToSpeech.QUEUE_ADD, "pause" + i);
        }
    }

    private boolean canListen() {
        if (!ttsReady) toast("이 기기에서 영어 음성을 사용할 수 없습니다.");
        return ttsReady;
    }

    private void speak() {
        tts.stop(); // 들려주는 소리가 인식에 섞이지 않게 함
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US");
        try {
            startActivityForResult(intent, SPEECH_REQUEST);
        } catch (ActivityNotFoundException e) {
            toast("이 기기에는 음성 인식 기능이 없습니다.");
        }
    }

    @Override
    protected void onActivityResult(int request, int code, Intent data) {
        super.onActivityResult(request, code, data);
        // ③ 예외: 취소했거나 알아듣지 못하면 화면을 그대로 둠
        if (request != SPEECH_REQUEST || code != RESULT_OK || data == null || cards.isEmpty()) return;
        List<String> heard = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (heard == null || heard.isEmpty()) return;
        Reminder.markStudied(this);
        boolean correct = Study.matches(cards.get(index).english, heard);
        result = (correct ? "정확해요! " : "다시 해볼까요? ") + "인식: " + heard.get(0);
        revealed = true;
        render();
    }

    // 공통 화면 부품 (버튼 모양은 여기서만 정함)
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout layout = new LinearLayout(this);
        parent.addView(layout);
        return layout;
    }

    private Button button(LinearLayout parent, String label, View.OnClickListener onClick) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setOnClickListener(onClick);
        parent.addView(button, new LinearLayout.LayoutParams(0, dp(56), 1));
        return button;
    }

    private void select(Button button, boolean selected) {
        button.setTextColor(selected ? Color.rgb(21, 101, 192) : Color.BLACK);
        button.setSelected(selected);
    }

    private TextView text(LinearLayout parent, int size) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, dp(12), 0, dp(12));
        parent.addView(view);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
