// 실행: node CodeStudy/tests/test.js  (playwright, python3 필요)
const assert = require("assert");
const path = require("path");
const { execFileSync } = require("child_process");
const { chromium } = require("playwright");

const page_url = "file://" + path.join(__dirname, "../app/src/main/assets/index.html");
const run = (code) => execFileSync("python3", ["-c", code], { input: "20\n" }).toString().trim();

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 390, height: 800 } });
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await page.goto(page_url);
  const lessons = await page.evaluate(() => LESSONS);

  // 문제 정답이 실제 파이썬 결과와 같은지 확인
  for (const lesson of lessons) {
    run(lesson.example);
    for (const q of lesson.quiz) {
      if (q.type === "order") run(q.lines.join("\n"));
      if (q.type === "output") assert.strictEqual(run(q.code), q.choices[q.answer], q.code);
      if (q.type === "blank") run(q.code.replace("____", q.choices[q.answer]));
    }
  }

  const click = (text) => page.getByRole("button", { name: text, exact: true }).click();
  const press = (text) => page.evaluate((t) => [...document.querySelectorAll("button")].find((b) => b.textContent === t && !b.disabled).click(), text);
  const answer = async (q) => {
    if (q.type === "order") for (const line of q.lines) await press(line);
    else await press(q.choices[q.answer]);
    await click("다음");
  };
  const wrongCount = () => page.evaluate(() => state.wrong.length);

  assert(await page.getByRole("button", { name: /2\. / }).isDisabled(), "2강은 잠겨 있어야 함");

  // 1강: 첫 문제를 일부러 틀린 뒤 완료
  await page.getByRole("button", { name: /1\. / }).click();
  await click("문제 풀기");
  await press(lessons[0].quiz[0].choices[0]);
  assert.strictEqual(await wrongCount(), 1);
  for (const q of lessons[0].quiz) await answer(q);
  await click("목록으로");

  // 복습에서 또 틀리면 남고, 한 번에 맞히면 빠진다
  await click("틀린 문제 다시 풀기 (1)");
  await press(lessons[0].quiz[0].choices[0]);
  await answer(lessons[0].quiz[0]);
  assert.strictEqual(await wrongCount(), 1);
  await click("틀린 문제 다시 풀기 (1)");
  await answer(lessons[0].quiz[0]);
  assert.strictEqual(await wrongCount(), 0);

  // 나머지 강의 전부 통과
  for (let i = 1; i < lessons.length; i++) {
    await page.getByRole("button", { name: new RegExp(`${i + 1}\\. `) }).click();
    await click("문제 풀기");
    for (const q of lessons[i].quiz) await answer(q);
    await click("목록으로");
  }

  // 진도 저장, 뒤로 가기
  await page.reload();
  assert.strictEqual(await page.evaluate(() => state.done.length), lessons.length);
  assert.strictEqual(await page.evaluate(() => goBack()), false);
  await page.getByRole("button", { name: /1\. / }).click();
  assert.strictEqual(await page.evaluate(() => goBack()), true);
  await page.screenshot({ path: process.env.SHOT || "/dev/null", type: "png" });

  // 깨진 저장 자료
  await page.evaluate(() => localStorage.setItem("codestudy", "???"));
  await page.reload();
  assert.strictEqual(await page.evaluate(() => state.done.length), 0);

  assert.deepStrictEqual(errors, []);
  await browser.close();
  console.log("모든 시험 통과");
})().catch((e) => { console.error(e); process.exit(1); });
