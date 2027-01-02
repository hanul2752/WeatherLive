// ───────── ① 원칙 구간: 바뀌지 않는 기준 ─────────
// 초급·중급·고급은 설정에서 자유롭게 고르고, 한 단계 안의 강의는 순서대로 열린다.
// 문제를 모두 맞히면 완료, 틀린 문제는 복습에 모인다.
const SAVE_KEY = "codestudy";

const lessonsOf = (level) => LESSONS.map((_, i) => i).filter((i) => LESSONS[i].level === level);
const numberOf = (i) => lessonsOf(LESSONS[i].level).indexOf(i) + 1;
const isOpen = (i) => numberOf(i) === 1 || state.done.includes(i - 1) || state.done.includes(i);
const questionOf = (id) => { const [l, q] = id.split("-").map(Number); return LESSONS[l].quiz[q]; };

// ───────── ② 기본 동작 구간 ─────────
let state = load();
let view = "home";
const missed = new Set(); // 이번에 틀린 문제

function save() { localStorage.setItem(SAVE_KEY, JSON.stringify(state)); }

function el(tag, text, className) {
  const node = document.createElement(tag);
  if (text !== undefined) node.textContent = text;
  if (className) node.className = className;
  return node;
}

function button(text, onClick, className) {
  const node = el("button", text, className);
  node.onclick = onClick;
  return node;
}

function show(name, ...nodes) {
  view = name;
  document.getElementById("screen").replaceChildren(...nodes);
  window.scrollTo(0, 0);
}

function home() {
  const ids = lessonsOf(state.level);
  const done = ids.filter((i) => state.done.includes(i)).length;
  const nodes = [el("h1", "코딩 첫걸음"), el("p", `${LEVELS[state.level]}편 · 완료 ${done} / ${ids.length}`)];
  const next = ids.find((i) => !state.done.includes(i));
  if (next !== undefined) nodes.push(button("이어서 공부하기", () => openLesson(next), "main"));
  ids.forEach((i) => {
    const mark = state.done.includes(i) ? "✅" : isOpen(i) ? "▶" : "🔒";
    const item = button(`${mark} ${numberOf(i)}. ${LESSONS[i].title}`, () => openLesson(i));
    item.disabled = !isOpen(i);
    nodes.push(item);
  });
  if (state.wrong.length) nodes.push(button(`틀린 문제 다시 풀기 (${state.wrong.length})`, review, "main"));
  nodes.push(button("⚙ 설정", settings));
  show("home", ...nodes);
}

function settings() {
  const choices = Object.entries(LEVELS).map(([level, name]) => button(
    `${level === state.level ? "● " : "○ "}${name}편`,
    () => { state.level = level; save(); home(); }));
  show("settings", el("h1", "설정"), el("p", "공부할 단계를 고르세요."), ...choices, button("목록으로", home));
}

function openLesson(i) {
  const lesson = LESSONS[i];
  const box = el("div", undefined, "box");
  box.append(el("p", lesson.text), el("pre", lesson.example));
  box.firstChild.style.whiteSpace = "pre-line";
  const ids = lesson.quiz.map((_, q) => `${i}-${q}`);
  show("lesson", el("h1", `${numberOf(i)}. ${lesson.title}`), box,
    button("문제 풀기", () => solve(ids, () => finishLesson(i)), "main"),
    button("목록으로", home));
}

// ids의 문제를 차례로 낸다. 틀리면 맞힐 때까지 같은 문제를 다시 낸다.
function solve(ids, onFinish) {
  if (!ids.length) return onFinish();
  const [id, ...rest] = ids;
  const question = questionOf(id);
  const result = el("p");
  const next = button("다음", () => solve(rest, onFinish), "main");
  next.hidden = true;

  const grade = (correct) => {
    result.textContent = correct ? "정답입니다!" : "다시 생각해 보세요.";
    result.className = correct ? "right" : "wrong";
    if (!correct) missed.add(id);
    if (!correct && !state.wrong.includes(id)) state.wrong.push(id);
    save();
    next.hidden = !correct;
    return correct;
  };

  const box = el("div", undefined, "box");
  box.append(el("p", question.q));
  if (question.code) box.append(el("pre", question.code));
  const answers = question.type === "order" ? orderAnswers(question, grade) : choiceAnswers(question, grade);
  show("quiz", box, ...answers, result, next, button("목록으로", home));
}

function choiceAnswers(question, grade) {
  const items = question.choices.map((choice, n) => button(choice, () => {
    if (grade(n === question.answer)) items.forEach((b) => (b.disabled = true));
  }, "code"));
  return items;
}

function orderAnswers(question, grade) {
  const picked = [];
  const answer = el("pre");
  const items = shuffle(question.lines).map((line) => {
    const item = button(line, () => {
      item.disabled = true;
      picked.push(line);
      answer.textContent = picked.join("\n");
      if (picked.length === question.lines.length) grade(picked.join("\n") === question.lines.join("\n"));
    }, "code");
    return item;
  });
  const reset = button("다시 놓기", () => {
    if (items.every((b) => b.disabled) && answer.textContent === question.lines.join("\n")) return;
    picked.length = 0;
    answer.textContent = "";
    items.forEach((b) => (b.disabled = false));
  });
  return [answer, ...items, reset];
}

function finishLesson(i) {
  if (!state.done.includes(i)) state.done.push(i);
  save();
  show("finish", el("h1", "강의 완료 🎉"), button("목록으로", home, "main"));
}

// 복습에서 한 번에 맞힌 문제만 목록에서 뺀다.
function review() {
  const ids = [...state.wrong];
  const step = (n) => {
    if (n === ids.length) return home();
    missed.delete(ids[n]);
    solve([ids[n]], () => {
      if (!missed.has(ids[n])) state.wrong = state.wrong.filter((w) => w !== ids[n]);
      save();
      step(n + 1);
    });
  };
  step(0);
}

// ───────── ③ 예외 구간 ─────────
// 저장 자료가 없거나 깨졌으면 처음부터 시작한다. 단계 정보가 없는 예전 저장은 초급으로 본다.
function load() {
  try {
    const saved = JSON.parse(localStorage.getItem(SAVE_KEY));
    if (Array.isArray(saved.done) && Array.isArray(saved.wrong)) {
      return { ...saved, level: LEVELS[saved.level] ? saved.level : "basic" };
    }
  } catch (e) { /* 아래 기본값 사용 */ }
  return { level: "basic", done: [], wrong: [] };
}

// 섞은 결과가 정답 순서와 같으면 한 칸 밀어 준다.
function shuffle(lines) {
  const mixed = [...lines].sort(() => Math.random() - 0.5);
  if (mixed.join("\n") === lines.join("\n")) mixed.push(mixed.shift());
  return mixed;
}

// 안드로이드 뒤로 가기. 처리했으면 true, 첫 화면이면 false(앱 종료).
function goBack() {
  if (view === "home") return false;
  home();
  return true;
}

home();
