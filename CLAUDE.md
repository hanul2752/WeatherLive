# 날씨라이브 – 작업 인수인계 (Claude용)

## 사용자 규칙 (최우선)
- 모든 보고·중간 메시지는 **한국어**로, **짧게**. 영어 금지.
- 미리보기는 링크가 아니라 **이미지**로 보여준다.
- 확인이 필요하면 직접 확인한다. 못 하면 무엇을 시도했고 왜 안 되는지 말한다.
- 요청 범위를 넘어 스스로 바꾸지 않는다. 범위가 애매하면 먼저 묻는다.
- 좋은 아이디어는 먼저 제안하되, 승인 없이 적용하지 않는다.
- 모르는 것을 아는 척하지 않는다.
- 수정한 것은 바로 커밋·푸시하되 **배포는 사용자가 "배포"라고 할 때만** 한다.
  수정을 마칠 때마다 아래 '배포 대기 목록'에 번호를 매겨 추가하고, **매번 목록 전체를 보여준다.**
  배포하면 목록을 비운다.
- 자연 현상(중력·바람·마찰 등)을 따라야 하는 움직임은 **먼저 물리 법칙을 확인하고** 그 법칙으로 만든다.
  (수식으로 흉내 내지 않는다. 예: 꽃잎·낙엽은 `LeafFlight`의 낙하 판 모델 + 바람)

## 앱 방향 (사용자가 원하는 것)
- **핵심:** 내 사진 배경화면(홈·잠금화면) 위에 **지금 날씨가 실제처럼 움직이는** 날씨 앱.
  날씨 정보는 기본이고, 차별점은 '살아 움직이는 배경'.
- **실사 느낌이 최우선.** 만화·장난감 같은 효과는 안 된다.
  비는 흐린 하늘 + 빗줄기 + 유리창에 흐르는 물방울, 천둥번개는 폭우 + 바닥에 튀는 빗방울 + 번개 빛.
- **가족사진 같은 개인 사진**이 주인공.
- 효과 고르기: 현재 날씨 / 내 기분(직접 선택) / 랜덤. 새로 설치하면 **랜덤**으로 시작.
- 처음 설치할 때 기본값: 효과 양·속도 50%, 투명도 0(가장 진하게).
- 처음 실행하면 효과 둘러보기 팝업. 설정 > 날씨라이브 맨 위에 짧은 안내.
- 사용자가 직관적으로 알 수 있는 화면 배치. 폴드(접은·펼친 화면) 모두 자연스럽게.
- **Google Play 출시가 목표.** 이후 같은 개발자 계정(ANSW 스튜디오)으로 다른 앱도 낼 계획.

## 보안
- 공공데이터포털 API 키(64자리, 'f662'+'acaa'로 시작)는 **절대 커밋하거나 파일에 쓰지 않는다.**
  커밋 전 반드시 실행: `test -z "$(git grep --cached -l 'f662''acaa')"`
  (이 파일에도 키 앞부분을 붙여 쓰지 않는다. 붙여 쓰면 검사에 걸린다.)

## 빌드·배포 (직접 설치판, 앱 안 업데이트)
1. `WeatherLive/android/app/build.gradle`의 versionCode/versionName 올리기
2. `timeout 1100 ./gradlew -q testDirectReleaseUnitTest assembleDirectRelease`
3. apksigner로 서명 확인 (인증서 SHA-256: 8983898a1ff4…)
4. `cp …/app-direct-release.apk WeatherLive/releases/WeatherLive-X.apk`
   (이전 APK는 `git rm`으로 지운다. releases에는 최신 APK 하나만 둔다.)
5. `python3 -I tools/write_latest.py WeatherLive-X.apk <code> <name> "<한국어 변경 내용>"`
6. 커밋 → `git push origin claude/nice-newton-mst700`
- 빌드 종류: `direct`(자체 업데이트 있음) / `play`(업데이트·오버레이·효과 유지 서비스 없음, 위치는 앱 사용 중에만)

## 효과 확인 방법
- 일반 화면: Robolectric 렌더 테스트(`RenderPreviewTest`: renderToday, renderTabs, renderSettings, renderEffects).
- **유리창 물방울(AGSL 셰이더)은 Robolectric에서 안 보인다.** skia-python으로 앱의 셰이더 문자열을
  그대로 그려서 확인한다. 이때 화면(구름 등)과 배경 사진을 **다르게** 두고 시험할 것
  (실제 폰은 물방울이 사진만 비춤).
  도구: `WeatherLive/tools/glass_drops/preview.py` (앱의 `GlassDrops` 움직임 + `RainGlassShader` 그림, 사용법은 파일 맨 위 설명).
  예전 `tools/glass_preview`는 예전 셰이더용이라 더는 안 맞음(하늘 이미지 `sky.jpg`만 쓸 수 있음, 삭제는 사용자 승인 대기).
  `RainGlassShaderTest`는 Robolectric의 하드웨어 그리기로 셰이더와 물방울 위치를 확인함(그곳 Skia가 오래돼 `eval`을 `sample`로 바꿔 시험).
  배경 사진은 사용자 사진을 쓰고, 가족사진은 저장소에 올리지 않는다.
- 사용자가 폰 영상을 보내면 ffmpeg로 프레임을 뽑아 분석.
- `RenderPreviewTest` 환경변수: `PREVIEW_DIR`(그림 저장 폴더), `LIVE_DIR`(예보 자료 폴더 →
  `WeatherLive/tools/preview_data`), `TYPHOON_JSON`, `NATIONAL_JSON`(예시 자료 파일), `FONT_SCALE`, `QUALIFIERS`.
  예: `PREVIEW_DIR=/tmp/p LIVE_DIR=…/tools/preview_data NATIONAL_JSON=…/national.json ./gradlew -q cleanTestDirectReleaseUnitTest testDirectReleaseUnitTest --tests '*RenderPreviewTest.renderTabs'`
  - 같은 시험을 다시 돌릴 때는 `cleanTestDirectReleaseUnitTest`를 앞에 붙인다(안 그러면 건너뜀).
  - `LIVE_DIR`를 준 채 전체 시험을 돌리면 `LiveResponseTest`가 실패한다. 전체 시험은 환경변수 없이.
  - 예시 태풍·전국 자료는 `fetchedAt`이 30분 넘게 지나면 앱이 새로 받으려다 덮어쓴다. 시험 직전에 현재 시각으로 바꿀 것.
  - 태풍 경로 그림 시험: `typhoon_sample.json`의 그림 주소가 `http://127.0.0.1:8765/typ_test.png`.
    `preview_data`에서 `python3 -m http.server 8765 --bind 127.0.0.1`을 띄우고 renderMedia를 돌린다.
    (서버 끌 때 `pkill -f`는 쓰지 말 것: 명령줄이 걸려 시험 셸까지 죽는다. PID로 끈다.)
  - 주간 표(여러 날) 미리보기: `preview_data/TmpWeekTest.java.txt`를 test 폴더에 `.java`로 복사 → `WEEK_OUT=그림경로`로 실행 → 지운다.
- 꽃잎·낙엽 낙하 측정: `WeatherLive/tools/leaf_sim/sim.sh <출력폴더>`(앱의 LeafFlight를 javac로 바로 돌림,
  씨앗 7/11/23, 낙하 시간 백분위 출력). 환경변수 PT, LT, WB 등으로 상수를 바꿔 시험. 1.8.5 기준 결과:
  꽃잎 중앙값 6.1초·12초 이상 1%, 낙엽 6.7초·2%. 세부 측정은 `leaf_sim/phys/`.

## 최근 상태 (1.8.5, 2026-12)
- 날씨 자료는 **기상청만** 쓴다(사용자 결정). 다른 제공사로 빈칸을 채우지 않는다.
- 주간 표: 12/11 같은 중기예보 날은 강수량·습도·바람이 없어 "중기예보에는 … 정보가 없어요" 한 줄 안내.
- 화면은 꽉 채우는 방향: 시간별 표는 한 화면 5칸, 주간은 3.5일, 표 줄은 남는 높이만큼 늘어남(최대 1.6배).
  전국 지도는 탭 화면 전체, 세로로 최대 1.2배 늘려 그림(이 늘림은 사용자 답 대기 중).
- 태풍: 오늘 화면 띠, 전국 탭 칸, 영상 메뉴 '태풍'(기상청 경로 그림, 확대 가능).
  사용자가 '기상청_태풍정보 조회서비스' 활용신청 완료(12/7). 실제 경로 그림 주소로는 아직 시험 못 함.
  그림 주소가 http면 weather.go.kr에 한해 https로 바꿔 받는다(안드로이드는 http 차단).
- 영상 메뉴 순서: 레이더·위성·바람·낙뢰·태풍(저장 번호는 0 레이더, 1 위성, 2 낙뢰, 3 바람, 4 태풍).
- 1.8.23: 앱 안 날씨 화면(`ForecastActivity`)의 구름만 1.8.22 이전 모습(60%)으로 되돌림. 앱 밖(배경화면)·효과 미리보기는 30% 그대로(사용자 결정).
  `EffectsView.setTallClouds` → `StormLight.tallClouds`. 큰 구름 영상 `assets/sky`는 앱 안 화면이 다시 쓰므로 지우면 안 됨.
  `sky`가 아닌 예전 천둥 구름 영상 `sc7·sc8·sc10`(38MB)과 그리는 코드는 되돌릴 때를 위해 남겨 둠(안 쓰임, 삭제는 사용자 승인 필요).
- 1.8.23 뒤(미배포): 천둥번개 때 구름 아래 사진을 밝게(사용자 "너무 어두워"). 어둡게 하는 처리가 두 번 겹쳐 원본의 43%만 남던 것.
  조절값: `StormSky.DIM_BELOW`·`DIM_FADE`, `StormLight.STORM_SHADE`. 시험 `StormSkyTest.thePhotoBelowTheCloudsStaysBright`.
- 1.8.23 천둥번개: 새로 계산해 그린 먹구름과 번개(사용자가 고른 24초 영상, `StormSky`, 그림 `assets/storm` 7.6MB, 만드는 방법 `tools/storm_sky/sky.py` 맨 위).
  구름은 위 30%(앱 안 40%), 24초마다 끊김 없이 되풀이. 번개는 한 바퀴에 7번(줄기 4, 먼 빛 3), 줄기 모양은 매번 다름, 친 뒤 다시 반짝이지 않음.
  넓은 화면은 구름 그림을 나란히 녹여 붙이고 번갈아 침. 배경화면에서도 100% 진하기(`MoodRenderer.drawWallpaper`).
  `StormLight.STORM_SKY=false`면 흐린 날 구름 + 예전 번개. 시험 `StormSkyTest`(그림 저장: `STORM_DIR=폴더`). 빛 그림은 검은색을 투명으로 바꿔 그려야 함(안 그러면 하늘이 어두워짐).
- 1.8.23 창문 빗방울: 물방울은 빗방울이 창에 부딪혀야만 맺히고(빈 창에서 시작), 머물렀다가 흘러내리는 물방울에 합쳐짐.
  저절로 생기거나 사라지는 물방울 없음(사용자 결정). 맺힌 수는 2차 시안보다 30% 적게(30초 뒤 약 210개, 몇 분 뒤 약 390개).
  움직임 `GlassDrops`(조절값은 맨 위: RATE 빗방울 수, STICK 흘러내리는 무게, SPREAD·RECOIL 퍼짐), 그림 `RainGlassShader`, 연결 `RainGlassRenderer.advancePane`.
  비와 천둥번개가 같은 창을 씀. 화면을 껐다 켜면 물방울 유지, 비가 새로 오거나 화면 크기가 바뀌면 빈 창에서 시작.
  가만히 있는 물방울은 한 번만 그려 두고 다시 씀(배터리). 안드로이드 12 이하는 예전 `RainSimulation` 그대로. 시험 `GlassDropsTest`, `RainGlassShaderTest`.
- 1.8.22: 구름이 나오는 효과(흐림·눈·비·천둥번개) 모두 구름을 화면 위 30%에만 작게 그림(사용자가 시안 B 선택, 예전 60%·천둥 40%).
  조절값은 `StormLight.CLOUD_SHARE` 하나(번개 시작 위치와 천둥의 어두운 하늘도 따라감), 시험 `CloudShareTest`.
- 1.8.21: 위젯 여백을 글씨 확대와 정보 추가로 채움(사용자 요청). 2×1 현재, 2×2 상세, 시계 위젯 전부.
  글씨 크기는 카드의 실제 크기(dp)로 계산하고 폰 글씨 크기 설정은 따르지 않음(`WidgetFit`, 2×1은 `WidgetRenderer.drawSmall`).
  체감온도가 없는 10℃ 넘는 날(5~9월 제외)은 그 자리에 바람을 보여줌. 잘림 시험 `WidgetFillTest`(그림 저장: `FILL_DIR=폴더`).
  사용자 폴드 펼친 화면의 칸 크기(영상에서 잰 값): 2×1 151×72dp, 2×2 151×170, 4×1 328×72, 4×2 328×170.
- 1.8.20: 위젯 날짜별에서 추운 주에 일부 날만 두 줄로 나뉘어 어긋나던 것 수정. 한 줄/두 줄과 글씨 크기를
  7일이 함께 정함(`WidgetRows.dayRow`, 시험 `WidgetDayRowTest`). 최고기온이 먼저(두 줄이면 위, 한 줄이면 왼쪽, 사용자 지정).
- 1.8.19: 렌즈 플레어를 더 진하고 다양하게(무지개 초승달 2, 색이 갈라지는 육각형 4, 넓은 은은한 빛 2 추가, 기존 모양 진하게).
  조절값은 `LensFlares` 맨 위(STRENGTH, GLOWS·PRISMS·CRESCENTS). 빛 더하기(SCREEN) 방식은 꽃잎·낙엽 때만 색이 하얗게 날려서 쓰지 않음.
  태양과 플레어가 흔들리는 폭 2.5배(주기는 그대로, 사용자 선택): `MoodRenderer`의 SUN_SWAY_X·SUN_SWAY_Y.
- 1.8.18: 맑은 날 태양 빛에 묻혀 안 보이던 설정 버튼을 하단 메뉴줄 맨 끝('영상' 뒤)으로 옮김(사용자 지정). 위쪽 버튼은 없앰.
  지역 이름은 화면 가운데, 인증키 안내 글은 "오른쪽 아래 ☰ 설정". `ForecastActivity.addNavItem`.
- 1.8.17: 1.8.16에서 30% 줄였던 가장 큰 눈을 사용자 요청으로 원래 크기로 되돌림.
- 1.8.16: 개선 10가지 + 눈 움직임 + 코드 정렬.
  받기에 실패하면 마지막 자료를 유지(`ExtrasRepository.keep`: 특보·미세먼지 3시간, 레이더·위성·낙뢰·태풍·자외선·전국 도시 24시간. 자료마다 받은 시각을 따로 저장).
  맑으면 밤에도 "sun"을 고르고 `MoodRenderer`가 달을 그림(겨울·여름 포함). 화면을 다시 그려도 스크롤 위치 유지(`ForecastActivity.render`).
  잠금 해제 때 10분 안이면 다시 받지 않음(`WallpaperSessionService.recent`). 옛 홈 화면 효과(오버레이)·'잠금화면 전용' 배경화면과 권한 2개 삭제.
  코드 모양은 google-java-format(`--aosp`, 100자)으로 통일. 새 코드도 이 모양으로.
- 1.8.16 눈: 눈이 떨어지는 움직임만 교체(`SnowFall`, 눈송이 그림은 그대로). 일정한 낙하 속도 + 왼쪽에서 부는 약한 바람 + 느슨한 나선.
  가까운 눈일수록 빠름, 화면 맨 아래까지 떨어짐(예전엔 화면 중간에서 사라짐). 측정: 0.071 화면높이/초, 수직에서 12°(`SnowFallTest`가 출력).
  육각 결정체도 제자리에서 녹지 않고 같은 방식으로 천천히 돌며 떨어짐(`MoodRenderer.crystalFlakes`, 사용자 요청).
  조절값은 `SnowFall` 맨 위: SINK 속도, BREEZE·GUST 바람, SPIRAL 흔들림.
- 1.8.15: 달이 흔들리지 않게 위치 고정(달무리 숨쉬기는 유지), 달 크기 두 배(반지름 34→68, 달무리도 같이 커짐). `MoodRenderer.moon`.
- 1.8.14: 달 새 그림(`assets/moon.webp`, 사용자가 고른 시안 B) + 달무리가 1초 퍼지고 1초 줄어듦(사용자 지정, 속도 설정과 무관한 실제 시간.
  `MoodRenderer.moon`, MOON_BREATH_*). 그림 생성기는 프로젝트 파일 `moon_candidates/make_moon.py`. 그림이 없으면 예전 도형 달로 그림.
- 1.8.13: 꽃잎·낙엽 효과 뒤에 맑은 하늘을 함께 그림: 낮에는 '맑음'의 햇빛(양은 맑음 설정값), 밤에는 달(`MoodRenderer.effect` default 분기).
  직접 고르거나 랜덤일 때도 같음(사용자 결정: 봄=햇빛+꽃잎, 여름=햇빛만, 가을=햇빛+낙엽, 밤=달). 밤 그림 확인: renderEffects에 `WALL_SHIFT_H=6`.
- 1.8.12: 은행잎 그림만 교체(`ginkgo-atlas.webp`). 사용자가 고른 '황금 부채'에서 잡티·얼룩을 뺀 깨끗한 판 4장, 코드 그대로.
  생성기는 프로젝트 파일 `ginkgo_candidates/make_ginkgo.py`(CLEAN 목록). 사용자: 잡티 없이 깨끗하고 예쁜 색을 원함.
- 1.8.11: 꽃잎·낙엽을 휘어진 곡면으로 그림(`MoodRenderer.drawCurled`, 세로 띠 10개. `drawBitmapMesh`는 Robolectric에서 안 그려져 안 씀),
  확 뒤집히지 않고 부드럽게 기울임(SOFT_TILT 0.3±0.8rad). 꽃잎 말림 3단계(`PETAL_CURLS`)·모양 3가지(`PETAL_SLIMS`).
  낙엽: 은행잎 5장 중 1장, 30% 빠르게(LEAF_FASTER 1.25, TAU0_LEAVES 0.44), 30% 크게(LEAF_SIZE 1.3). 측정은 `LT=0.44 PT=0.40`.
  맑은 날이면 낮밤 없이 3~5월 꽃잎·9~11월 낙엽(`WeatherRules.select`).
  앱 그림 확인: `EFFECTS_DIR=폴더 EFFECTS=petals,leaves FRAMES=200,260 EFFECT_DIV=1`로 renderEffects(폴더는 미리 만들 것).
- 1.8.10: 낙엽·꽃잎을 사용자 참고 영상(흩날리는 꽃잎 화면 녹화)에 맞춤. 둘 다 같은 바람 흐름(소용돌이·무리 코드 삭제),
  TAU0 낙엽 0.50·꽃잎 0.40, STREAM_WIND 0.9·STREAM_ACROSS 0.3, 바람 방향 수평 아래 24°, mu 0.35, 잎마다 ±12%, DRIFT 0.96·TYPICAL_SPEED 120.
  영상: 속도 0.10~0.15 화면높이/초, 수평 아래 33°. 앱: 0.13, 38~40°, 보이는 시간 약 3.6초, 큰 회전 중앙값 1.
  측정할 때 `sim.sh`는 LT·PT 기본값이 옛 값이라 `LT=0.50 PT=0.40`을 꼭 준다.
- 1.8.9: 낙엽 10시→4시 대각선(낙엽만 바람 1.6배·옆 흔들림 0.3배), 잎마다 바람 받는 정도 ±12%, mu 0.5. 사용자: 좌우로 흔들리며 떨어지는 것 싫음, 속도 차이는 약간만.
- 1.8.8: 낙엽 양 절반(예전 50%=최대). 낙엽은 소용돌이·무리 없이 바람만, TAU0 0.20·회전 감쇠 mu 0.8(큰 회전 한두 번), 최소 두께 0.6, 기울면 음영. 사용자: 낙엽은 '훅' 날리며 효과 한두 번, 종이 쪼가리·인위적 액션 싫음.
- 1.8.7: 꽃잎·낙엽 그림은 실사 사진(1.8.5 것), 움직임은 애니 참고(느리게 TAU0 꽃잎 0.19·낙엽 0.24, 소용돌이 70/130, 무리 지어). 사용자: 실사는 그림만, 움직임·속도·연출은 애니.
- 1.8.6: 홈 위젯 2종(4×2 큰 시계, 2×2 상세), 맑은 밤 달·눈구름, 꽃잎·낙엽 소용돌이 바람·새 그림, 폴드 펼침 크기, '현재 날씨' 이름.
- 클라우드 빌드: dl.google.com·gcp.mirrors.maven.org 허용됨. SDK는 cmdline-tools로 `/opt/android-sdk`에
  platforms;android-36, build-tools;35.0.0 설치 후 `android/local.properties`에 sdk.dir(커밋 안 됨).
- 서명 키: `/root/keys/weatherlive-release.p12` + `WeatherLive/android/keystore.properties`(커밋 안 됨).
  새 작업 공간에는 없으므로 사용자가 파일로 올려 준다. 앱 업데이트는 `claude/nice-newton-mst700` 브랜치의
  `releases/latest.json`을 읽으니 배포는 반드시 이 브랜치로.

## 남은 일
- 창문 빗방울: 폰 확인 대기 (배터리 절약 모드에서는 초당 15장이라 퍼지는 순간이 덜 부드러울 수 있음)
- Play 출시: 개발자 계정 본인인증(진행 중), 개인정보처리방침 게시(GitHub Pages),
  위치기반서비스사업 신고, KIPRIS 상표 확인, 실기기 스크린샷, 테스터 12명·14일,
  API 키 서버 이전(호스팅 필요)
- '라이브 효과만' 모드는 나중에 결정
- 설정의 '기본값 복원'을 랜덤으로 할지 미정

## 배포 대기 목록 (마지막 배포: 1.8.23)
1. 천둥번개 때 구름 아래 사진이 너무 어둡던 것 수정(1.8.22 때 밝기로)
