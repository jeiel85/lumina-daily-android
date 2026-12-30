# Lumina Daily — 하루 한 장, 종이에 눌러 찍은 문장

![하루 한 장](store-screenshots/2.0/ko-feature.png)

하루 한 장, 종이에 눌러 찍은 문장 하나를 펼치는 Android 앱입니다. 손가락으로 빛을 끌면 글자의 요철이 드러나고, 창으로 드는 빛은 실제 시각을 따라 바뀝니다.

- 패키지: `com.jeiel85.luminadaily` · 언어: 한국어, English, 日本語, 简体中文
- [소개 페이지](https://jeiel85.github.io/lumina-daily-android/) · [개인정보처리방침](https://jeiel85.github.io/lumina-daily-android/privacy-policy.html)

| 오늘의 장 | 빛을 끈 모습 | 지난 장 |
|---|---|---|
| <img src="store-screenshots/2.0/ko-1.png" width="220" alt="오늘의 장"> | <img src="store-screenshots/2.0/ko-2.png" width="220" alt="빛을 끌어 자국이 드러난 문장"> | <img src="store-screenshots/2.0/ko-5.png" width="220" alt="지난 장 목록"> |

## 글

`content/pages.txt`에 한 편씩 적습니다. 저작권이 끝난 책에서만 고르고, 책과 장을 밝히고, 원문이 공개된 판본에 글자 그대로 있어야 합니다. 해설 네 줄은 덧붙일 사실이 있을 때만 적고, 없으면 `works.json`의 책 소개가 대신 나옵니다. 장 번호를 `@12`처럼 적으면 `verify.py`가 번호까지 대조합니다. 글을 고친 뒤에는 `content/fonts.py`로 글꼴을 다시 만듭니다.

```
python content/build.py     # pages.txt → 앱에 들어가는 pages.json
python content/verify.py    # 위키문헌·프로젝트 구텐베르크 본문과 대조. 하나라도 없으면 실패
python content/fonts.py C:/Windows/Fonts   # 새 글자가 생겼을 때 글꼴을 다시 줄인다
```

## 구조

단일 액티비티에 역할별 파일로 나눕니다. 화면이 셋뿐이라 ViewModel이나 의존성 주입 층은 두지 않았습니다.

| 파일 | 하는 일 |
|---|---|
| `Book.kt` | 글 자료, 그날의 장 고르기(`Almanac`) |
| `Store.kt` | 기기에 남기는 기록과 설정 |
| `Cloud.kt` | Google 로그인, Firestore 동기화, 1.x 기록 읽기, 계정 삭제 |
| `Light.kt` | 날짜와 시각 → 빛의 자리와 색 |
| `Press.kt` | 문장을 조판해 눌린 깊이 그림으로 |
| `Paper.kt`, `res/raw/paper.frag` | 그 그림을 종이·잉크·빛으로 그리는 셰이더(화면과 화면 없는 인쇄) |
| `Reminder.kt`, `TodayWidget.kt` | 하루 알림, 위젯 |
| `Screens.kt`, `Words.kt` | 화면, 네 언어의 말 |

## 빌드와 점검

```
cd android && ./gradlew testDebugUnitTest assembleDebug
```

시험이 실제 조판 결과를 `android/app/build/press`에 뽑습니다. `node art/preview/shoot.mjs out.png screens.html`은 그것을 앱과 같은 셰이더로 찍어 PC에서 보여 줍니다(Playwright 필요). PR마다 `check.yml`이 원문 대조와 시험을 돌리고, 축소한 릴리스 빌드를 에뮬레이터에서 켜 `shots`로 남깁니다.

## 릴리스

`android/app/build.gradle`의 버전과 `CHANGELOG.md`(`## vX.Y.Z - 날짜`)를 맞추고 태그 `vX.Y.Z`를 올리면 `deploy.yml`이 GitHub 릴리스를 만들고, `play-release.yml`이 승인 뒤 Play 비공개 테스트에 올립니다. 프로덕션은 `play-release.yml`을 손으로 돌릴 때만 고를 수 있습니다. 서명은 [SIGNING_HANDOFF.md](SIGNING_HANDOFF.md).
