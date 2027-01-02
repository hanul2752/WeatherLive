// 학습 자료만 모아 두는 파일. 판단하는 코드는 app.js에 둔다.
// type: output(결과 맞히기), blank(빈칸 채우기), order(순서 맞추기)
// choice 문제의 answer는 choices 중 정답 번호(0부터). order의 lines는 정답 순서.
const LESSONS = [
  {
    title: "print: 화면에 보여주기",
    text: "컴퓨터에게 \"이걸 화면에 보여줘\"라고 시키는 말이 print입니다.\n보여줄 것은 괄호 ( ) 안에 넣습니다.\n따옴표 \" \" 로 감싸면 글자 그대로 보여주고, 감싸지 않은 숫자 식은 계산해서 보여줍니다.\n\n[예제 읽기]\n1번 줄: 안녕하세요 라는 글자를 보여줍니다.\n2번 줄: 3 더하기 5를 계산해서 8을 보여줍니다.",
    example: 'print("안녕하세요")\nprint(3 + 5)',
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: 'print("2 + 3")', choices: ["5", "2 + 3", "23"], answer: 1 },
      { type: "blank", q: "안녕을 출력하려면 빈칸에 무엇이 들어갈까요?", code: '____("안녕")', choices: ["print", "Print", "input"], answer: 0 },
      { type: "output", q: "무엇이 출력될까요?", code: "print(10 * 7)", choices: ["10 * 7", "17", "70"], answer: 2 },
    ],
  },
  {
    title: "변수: 값에 이름 붙이기",
    text: "변수는 값을 담아 두는 '이름표 붙은 상자'입니다.\n이름 = 값 이라고 쓰면 상자에 값이 들어갑니다.\n여기서 = 는 '같다'가 아니라 '오른쪽 값을 왼쪽 이름에 넣어라'라는 뜻입니다.\n\n[예제 읽기]\n1번 줄: price라는 상자에 1000을 넣습니다.\n2번 줄: price에 든 값에 3을 곱해(* 는 곱하기) 3000을 보여줍니다.",
    example: "price = 1000\nprint(price * 3)",
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: "a = 4\nprint(a + 1)", choices: ["a + 1", "5", "41"], answer: 1 },
      { type: "blank", q: "apple에 500을 저장하려면?", code: "apple ____ 500", choices: ["=", "==", ":"], answer: 0 },
      { type: "order", q: "합계 30이 출력되도록 순서를 맞추세요.", lines: ["a = 10", "b = 20", "total = a + b", "print(total)"] },
    ],
  },
  {
    title: "input: 입력받기",
    text: "input은 \"입력해 주세요\" 하고 기다리는 말입니다.\n사용자가 쓴 것은 숫자를 써도 '글자'로 받습니다.\n계산하려면 int( )로 감싸 '정수(소수점 없는 숫자)'로 바꿔야 합니다.\n\n[예제 읽기]\n1번 줄: \"이름: \"을 보여주고, 입력한 것을 name 상자에 넣습니다.\n2번 줄: \"반가워요\" 뒤에 이름을 붙여 보여줍니다. 쉼표(,)로 나누면 사이에 한 칸이 띄어집니다.",
    example: 'name = input("이름: ")\nprint("반가워요", name)',
    quiz: [
      { type: "blank", q: "사용자에게 입력받으려면?", code: 'name = ____("이름: ")', choices: ["print", "input", "int"], answer: 1 },
      { type: "blank", q: "입력한 나이를 숫자로 바꾸려면?", code: 'age = ____(input("나이: "))', choices: ["int", "str", "print"], answer: 0 },
      { type: "order", q: "나이를 입력받아 내년 나이를 출력하세요.", lines: ['age = int(input("나이: "))', "next_age = age + 1", "print(next_age)"] },
    ],
  },
  {
    title: "if: 경우에 따라 다르게",
    text: "if는 \"만약 ~라면\"이라는 뜻입니다.\n조건이 맞으면 if 아래 줄을, 틀리면 else(그렇지 않으면) 아래 줄을 실행합니다.\n아래에 속한 줄은 앞에 빈칸 4칸을 띄웁니다. 이것을 '들여쓰기'라고 합니다.\nif와 else 줄 끝에는 콜론(:)을 붙입니다.\n비교 기호: == 같다, > 크다, >= 크거나 같다\n\n[예제 읽기]\n1번 줄: score에 70을 넣습니다.\n2~3번 줄: score가 60 이상이면 \"합격\"을 보여줍니다.\n4~5번 줄: 아니라면 \"불합격\"을 보여줍니다.\n70은 60 이상이므로 결과는 합격입니다.",
    example: 'score = 70\nif score >= 60:\n    print("합격")\nelse:\n    print("불합격")',
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: 'x = 3\nif x > 5:\n    print("크다")\nelse:\n    print("작다")', choices: ["크다", "작다", "3"], answer: 1 },
      { type: "blank", q: "a가 10과 같은지 비교하려면?", code: 'a = 10\nif a ____ 10:\n    print("열")', choices: ["=", "==", "=>"], answer: 1 },
      { type: "order", q: "점수가 80이면 통과가 출력되게 하세요.", lines: ["score = 80", "if score >= 60:", '    print("통과")'] },
    ],
  },
  {
    title: "for: 여러 번 반복하기",
    text: "for는 같은 일을 여러 번 시키는 말입니다.\nrange(3)은 0, 1, 2 세 개의 숫자를 만듭니다. 컴퓨터는 0부터 셉니다.\nrange(1, 4)는 1부터 4 바로 앞까지, 즉 1, 2, 3입니다.\n반복할 줄은 들여쓰기(빈칸 4칸)를 합니다.\n\n[예제 읽기]\n1번 줄: i라는 상자에 0, 1, 2를 하나씩 넣으며 반복합니다.\n2번 줄: 그때마다 i를 보여줍니다. 결과는 0, 1, 2가 한 줄씩 나옵니다.",
    example: "for i in range(3):\n    print(i)",
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: "for i in range(3):\n    print(i)", choices: ["1\n2\n3", "0\n1\n2", "3"], answer: 1 },
      { type: "blank", q: "5번 반복하려면?", code: 'for i in ____(5):\n    print("안녕")', choices: ["range", "repeat", "int"], answer: 0 },
      { type: "order", q: "2단의 1부터 3까지 곱한 값을 출력하세요.", lines: ["dan = 2", "for i in range(1, 4):", "    print(dan * i)"] },
    ],
  },
  {
    title: "리스트: 여러 값 묶기",
    text: "리스트는 여러 값을 한 줄로 세워 담는 상자입니다.\n대괄호 [ ] 안에 쉼표(,)로 나눠 적습니다.\n꺼낼 때는 순서 번호를 쓰는데, 첫 번째가 0번입니다.\nlen(리스트)는 몇 개인지 알려주고, 리스트.append(값)은 맨 뒤에 값을 추가합니다.\n\n[예제 읽기]\n1번 줄: fruits에 사과와 배를 담습니다.\n2번 줄: 0번, 즉 첫 번째인 사과를 보여줍니다.",
    example: 'fruits = ["사과", "배"]\nprint(fruits[0])',
    quiz: [
      { type: "output", q: "무엇이 출력될까요?", code: "n = [10, 20, 30]\nprint(n[1])", choices: ["10", "20", "30"], answer: 1 },
      { type: "blank", q: "리스트 끝에 값을 추가하려면?", code: "n = [1]\nn.____(2)", choices: ["add", "append", "push"], answer: 1 },
      { type: "output", q: "무엇이 출력될까요?", code: "n = [5, 6, 7]\nprint(len(n))", choices: ["3", "7", "18"], answer: 0 },
    ],
  },
  {
    title: "함수: 코드를 묶어 다시 쓰기",
    text: "함수는 여러 줄의 코드에 이름을 붙여 둔 것입니다. 필요할 때 이름만 부르면 됩니다.\ndef 이름( ): 로 만듭니다.\n괄호 안의 이름은 함수에 건네주는 값을 받는 자리입니다.\nreturn은 결과를 돌려주는 말입니다.\n\n[예제 읽기]\n1번 줄: 두 값을 a, b로 받는 add 함수를 만듭니다.\n2번 줄: a와 b를 더한 값을 돌려줍니다.\n4번 줄: add에 2와 3을 건네고, 돌려받은 5를 보여줍니다. (3번째 줄은 빈 줄입니다.)",
    example: "def add(a, b):\n    return a + b\n\nprint(add(2, 3))",
    quiz: [
      { type: "blank", q: "함수를 만들 때 쓰는 말은?", code: '____ hello():\n    print("안녕")', choices: ["def", "for", "if"], answer: 0 },
      { type: "output", q: "무엇이 출력될까요?", code: "def double(x):\n    return x * 2\n\nprint(double(4))", choices: ["4", "44", "8"], answer: 2 },
      { type: "order", q: "함수를 만들고 실행하세요.", lines: ["def hello():", '    print("안녕")', "hello()"] },
    ],
  },
];
