# Lumina Daily 개발 지침

구조, 빌드, 릴리스는 [README.md](README.md), 결정의 이유는 [DECISIONS.md](DECISIONS.md), GitHub Pages 정책은 [CLAUDE.md](CLAUDE.md)에 있다.

- **글**: AI가 지은 문장, 출처를 모르는 문장, 이름만 붙은 명언은 싣지 않는다. `verify.py`를 통과시키려고 대조 규칙을 느슨하게 하지 않고 원문을 고친다. 해설에는 말이 나온 자리와 뜻만 적고 격려나 교훈을 쓰지 않는다.
- **모습**: 종이, 잉크, 빛, 인주색 하나. 그라데이션·카드 그림자·이모지·아이콘 글꼴을 쓰지 않는다. 단추는 글자다.
- **`src/data/quotes.json`**: 1.x 앱이 CDN으로 읽는다. 지우거나 옮기지 않는다.
- **Firestore**: `users/{uid}`와 하위 `history`는 1.x 자료다. 2.0은 `history`를 읽기만 하고(계정 삭제 때만 지움) 새 기록은 `pages`에 쓴다.
- **글자**: `Words.kt`나 글에 새 글자가 생기면 `content/fonts.py`를 다시 돌린다.
