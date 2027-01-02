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
let picked = null; // 첫 화면 카드에 올린 강의. 없으면 이어서 할 강의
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

function group(className, ...children) {
  const node = el("div", undefined, className);
  node.append(...children);
  return node;
}

const bottom = (...children) => group("bottom", ...children);
const segments = (filled, total) => group("seg", ...Array.from({ length: total }, (_, n) => el("i", undefined, n < filled ? "on" : "")));

function show(name, ...nodes) {
  view = name;
  const screen = document.getElementById("screen");
  screen.replaceChildren(...nodes);
  screen.style.animation = "none"; // 화면이 바뀔 때마다 넘김 효과를 다시 시작
  void screen.offsetWidth;
  screen.style.animation = "";
  window.scrollTo(0, 0);
}

function home() {
  const ids = lessonsOf(state.level);
  const next = ids.find((i) => !state.done.includes(i));
  const current = picked ?? next ?? ids[0];
  const [name, about] = LESSONS[current].title.split(": ");
  const started = ids.some((i) => state.done.includes(i));
  const label = state.done.includes(current) ? "다시 보기" : started ? "이어서 공부하기" : "시작하기";

  const card = group("card grad",
    el("p", `${LEVELS[state.level]} · ${numberOf(current)}번째`, "small"),
    el("h2", name, name.length > 6 ? "big long" : "big"),
    el("p", about || "", "lead"),
    button(label, () => openLesson(current)));

  const dots = group("dots", ...ids.map((i) => {
    const dot = button("", () => { picked = i; home(); }, i === current ? "on" : state.done.includes(i) ? "done" : "");
    dot.setAttribute("aria-label", `${numberOf(i)}. ${LESSONS[i].title}`);
    dot.disabled = !isOpen(i);
    return dot;
  }));

  const nodes = [group("top", el("h1", "오늘의 학습"), button("⚙ 설정", settings, "plain")), group("stack", card), dots];
  if (state.wrong.length) nodes.push(button(`↻ 틀린 문제 다시 풀기 (${state.wrong.length})`, review, "plain"));
  show("home", ...nodes);
}

function settings() {
  const choices = Object.entries(LEVELS).map(([level, name]) => button(
    `${level === state.level ? "● " : "○ "}${name}편`,
    () => { state.level = level; picked = null; save(); home(); },
    level === state.level ? "main" : ""));
  show("settings", el("h1", "설정"), el("p", "공부할 단계를 고르세요."), ...choices, bottom(button("목록으로", home, "plain")));
}

// 설명은 빈 줄마다 카드 한 장: ① 코드와 결과, ② 알아두기, ③ 예제 읽기
function openLesson(i, page = 0) {
  const lesson = LESSONS[i];
  const pages = lesson.text.split("\n\n");
  const ids = lesson.quiz.map((_, q) => `${i}-${q}`);
  const card = page === 0
    ? group("card", el("p", "이렇게 쓰면", "small"), el("pre", lesson.example), el("p", "↓", "arrow"),
        group("later", el("p", "이렇게 보여요", "small"), el("p", lesson.output, "screen")), el("p", pages[0], "say later"))
    : group("card", el("pre", lesson.example), el("p", pages[page], "say"));
  const next = page < pages.length - 1
    ? button("다음", () => openLesson(i, page + 1), "main")
    : button("문제 풀기", () => solve(ids, () => finishLesson(i)), "main");
  show("lesson", segments(page + 1, pages.length), el("h1", `${numberOf(i)}. ${lesson.title}`), card,
    bottom(next, button("목록으로", home, "plain")));
}

// ids의 문제를 차례로 낸다. 틀리면 맞힐 때까지 같은 문제를 다시 낸다.
function solve(ids, onFinish, at = 0) {
  if (at === ids.length) return onFinish();
  const id = ids[at];
  const question = questionOf(id);
  const result = el("p", "", "result");
  const next = button("다음", () => solve(ids, onFinish, at + 1), "main");
  next.hidden = true;
  const check = button("확인", undefined, "main");
  check.disabled = true;

  const grade = (correct) => {
    result.textContent = correct ? "정답입니다!" : "다시 생각해 보세요.";
    result.className = correct ? "result right" : "result wrong";
    if (!correct) missed.add(id);
    if (!correct && !state.wrong.includes(id)) state.wrong.push(id);
    save();
    next.hidden = !correct;
    check.hidden = correct;
    return correct;
  };

  const card = group("card", el("p", question.q));
  const blank = el("mark", "?");
  if (question.code) {
    const code = el("pre");
    const [before, after] = question.code.split("____");
    code.append(before, ...(after === undefined ? [] : [blank, after]));
    card.append(code);
  }
  const answers = question.type === "order" ? orderAnswers(question, grade, check) : choiceAnswers(question, grade, check, blank);
  show("quiz", segments(at + 1, ids.length), card, ...answers, result,
    bottom(check, next, button("목록으로", home, "plain")));
}

// 보기를 고른 뒤 확인을 누른다.
function choiceAnswers(question, grade, check, blank) {
  let selected = null;
  const items = question.choices.map((choice, n) => button(choice, () => {
    selected = n;
    items.forEach((b, m) => (b.className = m === n ? "on" : ""));
    blank.textContent = choice;
    check.disabled = false;
  }));
  check.onclick = () => {
    if (grade(selected === question.answer)) items.forEach((b) => (b.disabled = true));
  };
  const short = question.choices.every((c) => c.length <= 7 && !c.includes("\n"));
  return [group(short ? "keys" : "keys column", ...items)];
}

// 줄을 순서대로 누른 뒤 확인을 누른다.
function orderAnswers(question, grade, check) {
  const order = [];
  const answer = el("pre");
  const items = shuffle(question.lines).map((line) => {
    const item = button(line, () => {
      item.disabled = true;
      order.push(line);
      answer.textContent = order.join("\n");
      check.disabled = order.length !== question.lines.length;
    });
    return item;
  });
  const reset = button("다시 놓기", () => {
    order.length = 0;
    answer.textContent = "";
    check.disabled = true;
    items.forEach((b) => (b.disabled = false));
  }, "plain");
  check.onclick = () => {
    if (grade(order.join("\n") === question.lines.join("\n"))) reset.disabled = true;
  };
  return [answer, group("keys column", ...items), reset];
}

function finishLesson(i) {
  if (!state.done.includes(i)) state.done.push(i);
  picked = null;
  save();
  const done = group("card grad center", el("div", "✓", "check"), el("h2", "잘했어요!"),
    el("p", `‘${LESSONS[i].title.split(": ")[0]}’ 배우기 완료`), el("p", LESSONS[i].output, "screen later"));
  const next = lessonsOf(state.level).find((n) => !state.done.includes(n));
  const go = next === undefined ? [] : [button("다음 카드", () => openLesson(next), "main")];
  show("finish", segments(1, 1), done, bottom(...go, button("목록으로", home, "plain")));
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
