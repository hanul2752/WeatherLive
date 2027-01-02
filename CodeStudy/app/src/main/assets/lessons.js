// 학습 자료만 모아 두는 파일. 판단하는 코드는 app.js에 둔다.
// type: output(결과 맞히기), blank(빈칸 채우기), order(순서 맞추기)
// choice 문제의 answer는 choices 중 정답 번호(0부터). order의 lines는 정답 순서.
const LESSONS = [
  {
    title: "print: 화면에 보여주기",
    text: "print( ) 괄호 안의 것을 화면에 보여줍니다.\n따옴표 안의 글자는 그대로 나오고, 따옴표가 없는 식은 계산됩니다.",
    example: 'print("안녕하세요")\nprint(3 + 5)',
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: 'print("2 + 3")', choices: ["5", "2 + 3", "23"], answer: 1 },
      { type: "blank", q: "안녕을 출력하려면 빈칸에 무엇이 들어갈까요?", code: '____("안녕")', choices: ["print", "Print", "input"], answer: 0 },
      { type: "output", q: "무엇이 출력될까요?", code: "print(10 * 7)", choices: ["10 * 7", "17", "70"], answer: 2 },
    ],
  },
  {
    title: "변수: 값에 이름 붙이기",
    text: "이름 = 값 으로 값을 저장합니다.\n나중에 이름을 쓰면 저장한 값이 나옵니다.",
    example: "price = 1000\nprint(price * 3)",
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: "a = 4\nprint(a + 1)", choices: ["a + 1", "5", "41"], answer: 1 },
      { type: "blank", q: "apple에 500을 저장하려면?", code: "apple ____ 500", choices: ["=", "==", ":"], answer: 0 },
      { type: "order", q: "합계 30이 출력되도록 순서를 맞추세요.", lines: ["a = 10", "b = 20", "total = a + b", "print(total)"] },
    ],
  },
  {
    title: "input: 입력받기",
    text: "input( )은 사용자가 입력한 것을 글자로 받습니다.\n숫자로 계산하려면 int( )로 바꿉니다.",
    example: 'name = input("이름: ")\nprint("반가워요", name)',
    quiz: [
      { type: "blank", q: "사용자에게 입력받으려면?", code: 'name = ____("이름: ")', choices: ["print", "input", "int"], answer: 1 },
      { type: "blank", q: "입력한 나이를 숫자로 바꾸려면?", code: 'age = ____(input("나이: "))', choices: ["int", "str", "print"], answer: 0 },
      { type: "order", q: "나이를 입력받아 내년 나이를 출력하세요.", lines: ['age = int(input("나이: "))', "next_age = age + 1", "print(next_age)"] },
    ],
  },
  {
    title: "if: 경우에 따라 다르게",
    text: "if 조건이 맞으면 들여 쓴 줄을 실행합니다.\n아니면 else 아래를 실행합니다. 줄 끝의 콜론(:)을 잊지 마세요.",
    example: 'score = 70\nif score >= 60:\n    print("합격")\nelse:\n    print("불합격")',
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: 'x = 3\nif x > 5:\n    print("크다")\nelse:\n    print("작다")', choices: ["크다", "작다", "3"], answer: 1 },
      { type: "blank", q: "a가 10과 같은지 비교하려면?", code: 'a = 10\nif a ____ 10:\n    print("열")', choices: ["=", "==", "=>"], answer: 1 },
      { type: "order", q: "점수가 80이면 통과가 출력되게 하세요.", lines: ["score = 80", "if score >= 60:", '    print("통과")'] },
    ],
  },
  {
    title: "for: 여러 번 반복하기",
    text: "for는 들여 쓴 줄을 반복합니다.\nrange(3)은 0, 1, 2를 차례로 만듭니다.",
    example: "for i in range(3):\n    print(i)",
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: "for i in range(3):\n    print(i)", choices: ["1\n2\n3", "0\n1\n2", "3"], answer: 1 },
      { type: "blank", q: "5번 반복하려면?", code: 'for i in ____(5):\n    print("안녕")', choices: ["range", "repeat", "int"], answer: 0 },
      { type: "order", q: "2단의 1부터 3까지 곱한 값을 출력하세요.", lines: ["dan = 2", "for i in range(1, 4):", "    print(dan * i)"] },
    ],
  },
  {
    title: "리스트: 여러 값 묶기",
    text: "[ ] 안에 여러 값을 담습니다.\n순서 번호는 0부터 시작합니다.",
    example: 'fruits = ["사과", "배"]\nprint(fruits[0])',
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: "n = [10, 20, 30]\nprint(n[1])", choices: ["10", "20", "30"], answer: 1 },
      { type: "blank", q: "리스트 끝에 값을 추가하려면?", code: "n = [1]\nn.____(2)", choices: ["add", "append", "push"], answer: 1 },
      { type: "output", q: "무엇이 출력될까요?", code: "n = [5, 6, 7]\nprint(len(n))", choices: ["3", "7", "18"], answer: 0 },
    ],
  },
  {
    title: "함수: 코드를 묶어 다시 쓰기",
    text: "def로 함수를 만들고, 이름( )으로 실행합니다.\nreturn은 결과를 돌려줍니다.",
    example: "def add(a, b):\n    return a + b\n\nprint(add(2, 3))",
    quiz: [
      { type: "blank", q: "함수를 만들 때 쓰는 말은?", code: '____ hello():\n    print("안녕")', choices: ["def", "for", "if"], answer: 0 },
      { type: "output", q: "무엇이 출력될까요?", code: "def double(x):\n    return x * 2\n\nprint(double(4))", choices: ["4", "44", "8"], answer: 2 },
      { type: "order", q: "함수를 만들고 실행하세요.", lines: ["def hello():", '    print("안녕")', "hello()"] },
    ],
  },
];
