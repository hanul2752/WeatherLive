# 리니지 클래식 자동 장사 프로그램 — 작업 지시서

## 목적
리니지 클래식(PC) 화면을 읽어 (1) 개인상점 자동 등록·재등록, (2) 시세 감시 후 자동 매수/매도를 수행한다.

## 작업 규칙
- 방식은 **화면 캡처 + 템플릿 매칭 + 키보드/마우스 입력**만 사용한다. 메모리 읽기, 패킷 조작, 후킹은 넣지 않는다.
- 사용자가 요청하지 않은 기능·창·안내문은 추가하지 않는다. 제안은 먼저 말하고 승인받은 뒤 적용한다.
- 답변과 문서는 존댓말 한국어, 결론 먼저, 불릿/표 위주로 쓴다.
- 코드는 수정하기 쉽게 정렬한다. 게임 UI에 의존하는 부분(버튼 순서, 좌표)은 코드가 아니라 `config.json`의 steps로 둔다.
- 기본값은 `dry_run: true`. 실제 입력은 `--live` 일 때만 한다.
- 안전장치(F12 종료, F11 일시정지, 모서리 failsafe, 예산 한도, 판독 실패 시 hold)는 약화하지 않는다.

## 구조
| 파일 | 역할 |
|---|---|
| `main.py` | 실행 진입점, 핫키 등록 |
| `trader/config.py` | 설정 로드·검증 (손실 설정 거부) |
| `trader/vision.py` | 캡처, 템플릿 매칭, 숫자 인식 |
| `trader/inputs.py` | 입력 백엔드 (dry-run 지원, 지터) |
| `trader/runner.py` | steps 실행기 (click_template/click_xy/press/type/wait) |
| `trader/bot.py` | 상점 운영, 시세 매매 판단(`decide`) |
| `tests/test_core.py` | 단위 테스트 |
| `templates/`, `templates/digits/0~9.png` | 사용자가 게임에서 직접 캡처한 이미지 |

## 실행·검증
```bash
cd lineage_trader
pip install -r requirements.txt
python -m pytest -q                      # 변경 후 항상 실행
cp config.example.json config.json
python main.py                           # 드라이런
python main.py --live                    # 실제 입력 (Windows, 게임 창 필요)
```

## 현재 상태
- 완료: 구조 전체, 단위 테스트 4개 통과, 상점 등록 드라이런 확인.
- 미검증: 실제 게임 화면에서의 템플릿 매칭·숫자 인식·매매 (이 환경에서는 게임 실행 불가).
- 필요한 사용자 자료: 버튼/아이템/숫자 0~9 캡처 이미지, 해상도, 시세 표시 위치.

## 다음 작업 후보 (승인 전에는 구현 금지)
1. 템플릿 캡처 도구
2. 시세 기록·통계 저장
3. 창 모드/해상도 자동 보정

## 주의
자동 매크로는 운영정책 위반으로 계정 제재 위험이 있다. 보조 계정으로 먼저 시험하도록 안내한다.
