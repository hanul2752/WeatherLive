// 학습 자료만 모아 두는 파일. 판단하는 코드는 app.js에 둔다.
// type: output(결과 맞히기), blank(빈칸 채우기), order(순서 맞추기)
// choice 문제의 answer는 choices 중 정답 번호(0부터). order의 lines는 정답 순서.
// level: basic(초급), middle(중급), high(고급). 저장된 진도가 번호를 쓰므로 새 강의는 맨 뒤에 추가한다.
const LEVELS = { basic: "초급", middle: "중급", high: "고급" };
const LESSONS = [
  {
    level: "basic",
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
    level: "basic",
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
    level: "basic",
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
    level: "basic",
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
    level: "basic",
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
    level: "basic",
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
    level: "basic",
    title: "함수: 코드를 묶어 다시 쓰기",
    text: "함수는 여러 줄의 코드에 이름을 붙여 둔 것입니다. 필요할 때 이름만 부르면 됩니다.\ndef 이름( ): 로 만듭니다.\n괄호 안의 이름은 함수에 건네주는 값을 받는 자리입니다.\nreturn은 결과를 돌려주는 말입니다.\n\n[예제 읽기]\n1번 줄: 두 값을 a, b로 받는 add 함수를 만듭니다.\n2번 줄: a와 b를 더한 값을 돌려줍니다.\n4번 줄: add에 2와 3을 건네고, 돌려받은 5를 보여줍니다. (3번째 줄은 빈 줄입니다.)",
    example: "def add(a, b):\n    return a + b\n\nprint(add(2, 3))",
    quiz: [
      { type: "blank", q: "함수를 만들 때 쓰는 말은?", code: '____ hello():\n    print("안녕")', choices: ["def", "for", "if"], answer: 0 },
      { type: "output", q: "무엇이 출력될까요?", code: "def double(x):\n    return x * 2\n\nprint(double(4))", choices: ["4", "44", "8"], answer: 2 },
      { type: "order", q: "함수를 만들고 실행하세요.", lines: ["def hello():", '    print("안녕")', "hello()"] },
    ],
  },
  {
    level: "middle",
    title: "while: 조건이 맞는 동안 반복",
    text: "while은 조건이 맞는 동안 계속 반복합니다.\n조건이 언젠가 틀리게 되도록 값을 바꿔 주지 않으면 끝나지 않습니다.\nbreak는 반복을 바로 멈추는 말입니다.\n\n[예제 읽기]\nn에 3을 넣고, n이 0보다 큰 동안 n을 보여준 뒤 1씩 줄입니다.",
    example: "n = 3\nwhile n > 0:\n    print(n)\n    n = n - 1",
    quiz: [
      {"type": "output", "q": "무엇이 출력될까요?", "code": "i = 0\nwhile i < 2:\n    print(i)\n    i = i + 1", "choices": ["0\n1", "1\n2", "0\n1\n2"], "answer": 0},
      {"type": "blank", "q": "반복을 바로 멈추려면?", "code": "while True:\n    ____", "choices": ["break", "stop", "end"], "answer": 0},
      {"type": "order", "q": "1과 2를 차례로 출력하세요.", "lines": ["n = 1", "while n <= 2:", "    print(n)", "    n = n + 1"]},
    ],
  },
  {
    level: "middle",
    title: "문자열: 글자 다루기",
    text: "문자열은 따옴표로 감싼 글자 묶음입니다.\n글자도 0번부터 번호가 있습니다.\nf\"...{이름}...\" 처럼 쓰면 { } 자리에 값이 들어갑니다.\n\n[예제 읽기]\n1번 줄: word에 python을 넣습니다.\n2번 줄: 첫 글자 p를 보여줍니다.\n3번 줄: 대문자로 바꿔 보여줍니다.",
    example: "word = \"python\"\nprint(word[0])\nprint(word.upper())",
    quiz: [
      {"type": "output", "q": "무엇이 출력될까요?", "code": "print(\"abc\"[1])", "choices": ["a", "b", "c"], "answer": 1},
      {"type": "blank", "q": "{ } 자리에 값을 넣으려면 앞에 붙이는 글자는?", "code": "x = 5\nprint(____\"값: {x}\")", "choices": ["f", "s", "v"], "answer": 0},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "print(len(\"hello\"))", "choices": ["4", "5", "6"], "answer": 1},
    ],
  },
  {
    level: "middle",
    title: "딕셔너리: 이름으로 찾기",
    text: "딕셔너리는 '이름(키): 값'을 짝지어 담습니다.\n번호 대신 이름으로 꺼냅니다.\n중괄호 { }를 씁니다.\n\n[예제 읽기]\n1번 줄: 사과는 500, 배는 900으로 담습니다.\n2번 줄: 사과의 값 500을 보여줍니다.",
    example: "price = {\"사과\": 500, \"배\": 900}\nprint(price[\"사과\"])",
    quiz: [
      {"type": "output", "q": "무엇이 출력될까요?", "code": "d = {\"a\": 1, \"b\": 2}\nprint(d[\"b\"])", "choices": ["1", "2", "b"], "answer": 1},
      {"type": "blank", "q": "딕셔너리를 만드는 괄호는?", "code": "d = ____\"a\": 1}", "choices": ["{", "[", "("], "answer": 0},
      {"type": "order", "q": "키위 값을 추가하고 출력하세요.", "lines": ["price = {}", "price[\"키위\"] = 300", "print(price[\"키위\"])"]},
    ],
  },
  {
    level: "middle",
    title: "조건 묶기: and, or, not",
    text: "and는 둘 다 맞아야, or는 하나만 맞아도 참(True)입니다.\nnot은 결과를 뒤집습니다.\nelif는 '그게 아니고 만약'이라는 뜻입니다.\n\n[예제 읽기]\nage가 15이면 13 이상이면서 19 이하이므로 청소년을 보여줍니다.",
    example: "age = 15\nif age >= 13 and age <= 19:\n    print(\"청소년\")",
    quiz: [
      {"type": "output", "q": "무엇이 출력될까요?", "code": "print(True and False)", "choices": ["True", "False", "None"], "answer": 1},
      {"type": "blank", "q": "하나만 맞아도 참이 되려면?", "code": "print(False ____ True)", "choices": ["and", "or", "not"], "answer": 1},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "x = 0\nif x > 0:\n    print(\"양수\")\nelif x == 0:\n    print(\"영\")\nelse:\n    print(\"음수\")", "choices": ["양수", "영", "음수"], "answer": 1},
    ],
  },
  {
    level: "middle",
    title: "try: 오류에 대비하기",
    text: "오류가 나면 프로그램은 멈춥니다.\ntry 아래에서 오류가 나면 멈추지 않고 except 아래로 갑니다.\n\n[예제 읽기]\n'abc'는 숫자로 바꿀 수 없어서 오류가 나고, except의 안내를 보여줍니다.",
    example: "try:\n    print(int(\"abc\"))\nexcept ValueError:\n    print(\"숫자가 아닙니다\")",
    quiz: [
      {"type": "blank", "q": "오류가 났을 때 실행할 곳은?", "code": "try:\n    print(1 / 0)\n____ ZeroDivisionError:\n    print(\"0으로 못 나눠요\")", "choices": ["except", "else", "error"], "answer": 0},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "try:\n    print(10 / 2)\nexcept ZeroDivisionError:\n    print(\"오류\")", "choices": ["5", "5.0", "오류"], "answer": 1},
      {"type": "order", "q": "오류를 처리하는 코드를 만드세요.", "lines": ["try:", "    n = int(\"열\")", "except ValueError:", "    print(\"다시 입력\")"]},
    ],
  },
  {
    level: "high",
    title: "컴프리헨션: 리스트를 한 줄로",
    text: "for를 대괄호 안에 넣어 새 리스트를 한 줄로 만듭니다.\n[만들 값 for 이름 in 목록 if 조건] 순서입니다.\n\n[예제 읽기]\n1, 2, 3을 하나씩 꺼내 2를 곱한 새 리스트를 만듭니다.",
    example: "n = [x * 2 for x in [1, 2, 3]]\nprint(n)",
    quiz: [
      {"type": "output", "q": "무엇이 출력될까요?", "code": "print([x + 1 for x in [1, 2]])", "choices": ["[1, 2]", "[2, 3]", "[1, 2, 1]"], "answer": 1},
      {"type": "blank", "q": "짝수만 고르려면?", "code": "print([x for x in range(6) ____ x % 2 == 0])", "choices": ["if", "when", "and"], "answer": 0},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "print([x * x for x in range(3)])", "choices": ["[1, 4, 9]", "[0, 1, 4]", "[0, 2, 4]"], "answer": 1},
    ],
  },
  {
    level: "high",
    title: "정렬과 lambda",
    text: "sorted( )는 순서대로 정리한 새 리스트를 만듭니다.\nlambda는 이름 없는 짧은 함수입니다.\nkey=에 함수를 주면 그 결과를 기준으로 정렬합니다.\n\n[예제 읽기]\n글자 수(len)가 짧은 것부터 정렬합니다.",
    example: "words = [\"ccc\", \"a\", \"bb\"]\nprint(sorted(words, key=lambda w: len(w)))",
    quiz: [
      {"type": "output", "q": "무엇이 출력될까요?", "code": "print(sorted([3, 1, 2]))", "choices": ["[3, 2, 1]", "[1, 2, 3]", "[3, 1, 2]"], "answer": 1},
      {"type": "blank", "q": "큰 수부터 정렬하려면?", "code": "print(sorted([1, 2], ____=True))", "choices": ["reverse", "down", "desc"], "answer": 0},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "f = lambda x: x * 3\nprint(f(4))", "choices": ["7", "12", "444"], "answer": 1},
    ],
  },
  {
    level: "high",
    title: "클래스: 나만의 설계도",
    text: "클래스는 물건의 설계도이고, 설계도로 만든 것이 객체입니다.\n__init__은 객체를 만들 때 처음 실행됩니다.\nself는 '자기 자신'을 가리킵니다.\n\n[예제 읽기]\nDog 설계도를 만들고, 이름이 콩인 개를 하나 만들어 이름을 보여줍니다.",
    example: "class Dog:\n    def __init__(self, name):\n        self.name = name\n\nd = Dog(\"콩\")\nprint(d.name)",
    quiz: [
      {"type": "blank", "q": "설계도를 만드는 말은?", "code": "____ Car:\n    pass", "choices": ["class", "def", "new"], "answer": 0},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "class Box:\n    def __init__(self):\n        self.n = 7\n\nprint(Box().n)", "choices": ["n", "7", "Box"], "answer": 1},
      {"type": "order", "q": "인사하는 객체를 만드세요.", "lines": ["class Cat:", "    def hi(self):", "        print(\"야옹\")", "Cat().hi()"]},
    ],
  },
  {
    level: "high",
    title: "모듈: 남이 만든 기능 쓰기",
    text: "import는 파이썬에 준비된 기능 모음(모듈)을 불러옵니다.\n모듈이름.기능 으로 씁니다.\n\n[예제 읽기]\nmath 모듈을 불러와 16의 제곱근 4.0을 보여줍니다.",
    example: "import math\nprint(math.sqrt(16))",
    quiz: [
      {"type": "blank", "q": "모듈을 불러오는 말은?", "code": "____ math\nprint(math.pi > 3)", "choices": ["import", "include", "load"], "answer": 0},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "import math\nprint(math.floor(3.7))", "choices": ["3", "4", "3.7"], "answer": 0},
      {"type": "output", "q": "무엇이 출력될까요?", "code": "from math import ceil\nprint(ceil(2.1))", "choices": ["2", "3", "2.1"], "answer": 1},
    ],
  },
  {
    level: "high",
    title: "파일: 저장하고 읽기",
    text: "open으로 파일을 엽니다. \"w\"는 쓰기, 생략하면 읽기입니다.\nwith를 쓰면 다 쓴 뒤 자동으로 닫힙니다.\n\n[예제 읽기]\nmemo.txt에 글을 쓰고, 다시 열어 읽어서 보여줍니다.",
    example: "with open(\"memo.txt\", \"w\") as f:\n    f.write(\"안녕\")\n\nwith open(\"memo.txt\") as f:\n    print(f.read())",
    quiz: [
      {"type": "blank", "q": "쓰기용으로 열려면?", "code": "with open(\"a.txt\", \"____\") as f:\n    f.write(\"1\")", "choices": ["w", "r", "x2"], "answer": 0},
      {"type": "blank", "q": "파일 내용을 읽으려면?", "code": "open(\"b.txt\", \"w\").close()\nwith open(\"b.txt\") as f:\n    print(f.____())", "choices": ["read", "write", "load"], "answer": 0},
      {"type": "order", "q": "글을 쓰고 읽으세요.", "lines": ["with open(\"c.txt\", \"w\") as f:", "    f.write(\"hi\")", "print(open(\"c.txt\").read())"]},
    ],
  },
];
