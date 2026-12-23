# 초르핸일기장♥ — 우리 둘만의 공유 일기장 (Android + iPhone)

초르(안드로이드)와 핸(아이폰)이 **같은 캘린더 · 메모장 · 사진기록**을 실시간(1~2초)으로 함께 쓰는 커플 일기장이에요.
서버는 무료 **Supabase** 하나만 쓰고, 앱은 두 가지 형태로 설치해요.

| 누가 | 무엇을 설치하나 | 홈 화면 달력 위젯 |
|---|---|---|
| **초르 (안드로이드)** | `app/` — 진짜 네이티브 Android 앱 (APK, GitHub Actions가 자동 빌드) | ✅ 앱에 내장된 네이티브 위젯 |
| **핸 (아이폰)** | `web/` — PWA (Safari → 홈 화면에 추가). 앱스토어·개발자 계정·7일 만료 없음! | ✅ 무료 앱 **Scriptable** + `ios-widget/` 스크립트 |

두 앱은 **완전히 같은 Supabase 프로젝트·같은 테이블(`events`, `memos`, `photos`)·같은 Storage 버킷(`diary-photos`)·같은 `couple_code`·같은 Realtime WebSocket 채널**을 사용해요.
그래서 초르가 안드로이드에서 일정을 수정하면 → 1~2초 안에 핸의 아이폰 화면에 뜨고, 핸이 아이폰에서 지우면 → 1~2초 안에 초르의 안드로이드 앱과 안드로이드 홈 화면 위젯에도 반영돼요!

> ⚠️ 이 프로젝트는 이 작업 환경에 Android SDK / Gradle / Java가 없어서 **로컬에서 컴파일하지 못했어요.**
> 대신 GitHub Actions에 푸시하면 자동으로 APK가 빌드되어 Artifact로 내려받을 수 있게 만들어 두었습니다. (아래 2번 단계)

---

## 🆕 v1.2.0 업데이트 (삼성 캘린더 스타일 + 일정 배경색 + 오프닝 사진)

- **일정 알약 표시**: 앱 안 달력·안드로이드 홈 위젯·아이폰 Scriptable 위젯 모두 날짜 아래에 **일정 제목이 들어간 둥근 색깔 알약**을 보여줘요(한 칸에 최대 2줄, 3개 이상이면 `+N`). 이전/다음 달 날짜는 흐리게 표시되고 그 칸의 일정도 함께 보여요.
- **텍스트 배경색 8가지**: 일정 추가/수정 창에서 **초록 · 핑크 · 코랄 · 파랑 · 보라 · 주황 · 민트 · 회색** 중에서 고를 수 있어요. 선택한 색은 미리보기 알약으로 바로 확인되고, 흰 글씨 대비가 4.5 이상인 톤으로 맞춰 읽기 쉬워요.
  - 저장은 기존 Supabase `events.color_tag` 칼럼에 **`"태그|#RRGGBB"`** (예: `데이트|#D8356C`) 형태로 들어가요. **SQL 칼럼 추가·재실행이 필요 없어요!** 예전 `"데이트"`/`"기념일"`/`"여행"`/`"병원"`/`"일상"` 값도 그대로 읽혀서 기본 색으로 표시돼요. (안드로이드 앱 · PWA · Scriptable 위젯이 같은 규칙을 사용)
- **위젯 새 레이아웃**: 헤더(`‹ 2026년 12월 ›`) · 요일 · 넓은 날짜 칸 · 플로팅 `＋` 버튼(누르면 앱에서 바로 일정 추가 창). 기존 위젯 꾸미기(글자 크기/테마/배경 투명도)는 그대로 유지돼요.
- **오프닝 사진(앱 열 때 잠깐 나타나는 사진)**: **설정 탭 → 오프닝 사진 ♥** 에서 사진을 고르면 앱을 열 때 우리 사진이 살짝 줌인되며 약 1.5초 머물다가 부드럽게 사라져요(화면을 탭하면 바로 넘어가요). 사진을 고르지 않으면 귀여운 하트 화면이 나오고, **켜기/끄기 · 미리보기 · 삭제** 버튼이 있어요.
  - 사진은 **기기 안에만** 저장돼요 — 안드로이드는 앱 내부 저장소(`filesDir/splash_photo.jpg`), 아이폰 PWA는 `localStorage`. **Supabase · GitHub에 올라가지 않아요.** (사진은 최대 1280px·JPEG 80%로 자동 압축)


---

## 🆕 v1.3.0 업데이트 (접기 카드 · 디데이 · 일정 알림 · 공휴일 · 앱 배경사진)

- **Supabase 연결 카드 접기**: 설정 탭의 `Supabase 연결 · 실시간 동기화 ♥` 카드 오른쪽 위에 **▼/▲ 버튼**이 생겼어요. 이미 연결돼 있으면 카드가 **접힌 상태**로 시작해서 제목 · `실시간 연결됨 ●` 배지 · ▼ 버튼만 차지해요. 누르면 펼쳐져서 URL · Anon Key · 방 코드를 수정할 수 있어요. (안드로이드 앱 + 아이폰 PWA 둘 다!)
- **디데이(기념일)**: 달력 탭 맨 위에 `♥ 사귄 날 +1545일` 같은 **디데이 칩**이 가로로 보여요. `＋ 디데이` 를 누르면 이름 · 날짜 · 아이콘(♥💍🎂✈️🎉🌸) · 세는 방식(**기념일 +N일** / **다가오는 날 D-N**)을 정해서 추가 · 수정 · 삭제할 수 있어요. 칩을 누르면 수정/삭제 창이 열려요.
  - 저장 방식: 기존 `memos` 테이블에 `title = "__DDAY__"` 인 메모로 저장돼요(**SQL 변경 없음!**). 메모장 탭에는 보이지 않고, 두 휴대폰이 실시간으로 같은 디데이를 봐요.
- **일정 알림 (안드로이드)**: 일정 추가/수정 창에서 알림을 고를 수 있어요 — `알림 없음` / `정각` / `10분 전` / `30분 전` / `1시간 전` / `하루 전 (오전 9시)`. 알림 설정은 기기 안에만 저장되고(이벤트 id별), 기기를 꺼다 켜거나 앱을 업데이트해도 자동으로 다시 예약돼요. Android 13+에서는 알림 권한을 한 번 여쭤봐요. (알림 시각이 이미 지난 일정은 울리지 않아요)
  - **아이폰 PWA**는 별도의 푸시 서버 없이 백그라운드 알림을 보낼 수 없어서, 대신 **앱을 열면 달력 맨 위에 `🔔 오늘의 일정` 배너**가 떠요. (설정 탭의 안내 카드 참고)
- **공휴일 · 대체공휴일 (2025~2030)**: 달력에서 공휴일 날짜가 **빨간색**으로 표시되고 `설날` · `어린이날` · `추석` · `대체공휴일` · `크리스마스` 같은 짧은 이름이 칸 안에 보여요. 안드로이드 앱 달력 · 안드로이드 홈 위젯 · 아이폰 PWA · 아이폰 Scriptable 위젯 **네 곳 모두** 적용!
  - 2026년부터 새로 공휴일이 된 **노동절(5/1) · 제헌절(7/17)** 과 기독탄신일 대체공휴일도 반영했어요. 정부가 그때그때 정하는 임시공휴일은 넣지 않았고, 확정된 선거일(2026 지방선거 · 2028 총선)만 포함했어요.
  - 출처: 우주항공청 월력요항(2025~2027) · 한국천문연구원 달력자료 · 「관공서의 공휴일에 관한 규정」 제3조. 2028~2030년은 월력요항 발표 전 예정일이라 달라질 수 있어요.
- **앱 배경사진 ♥**: 설정 탭에서 사진을 고르면 **달력 · 메모장 · 사진기록 · 설정 모든 화면 뒤에 사진이 은은하게 비춰요.** `은은하게` / `보통` / `선명하게` 로 밝기를 고를 수 있고 `삭제` 버튼도 있어요.
  - 사진은 **기기 안에만** 저장돼요 — 안드로이드는 앱 내부 저장소(`filesDir/app_bg_photo.jpg`), 아이폰 PWA는 `localStorage`. **Supabase · GitHub에 올라가지 않아요.** (최대 1280px · JPEG 80% 자동 압축, 카드 뒤로 사진이 비치도록 카드도 살짝 반투명)

---

## 📁 폴더 구조

```
chohrhaen-diary/
├─ app/                          # 안드로이드 앱 (Kotlin + Jetpack Compose + 네이티브 캘린더 위젯)
│  ├─ build.gradle.kts
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ java/com/chohrhaen/diary/
│     │  ├─ MainActivity.kt          # 4개 탭(캘린더/메모장/사진기록/설정)
│     │  ├─ data/                    # 로컬 저장소(JSON) + Supabase REST/Storage + Realtime(OkHttp WebSocket) + SyncEngine + WorkManager
│     │  ├─ ui/                      # CalendarScreen, MemoScreen, PhotoScreen, SettingsScreen, 공통 UI, 테마
│     │  └─ widget/                  # CalendarWidgetProvider (AppWidgetProvider + RemoteViews)
│     └─ res/                        # 색상, 테마, 문자열, 위젯 레이아웃(42칸), 런처 아이콘
├─ web/                          # 아이폰용 PWA (같은 Supabase를 실시간 공유)
│  ├─ index.html, styles.css, app.js
│  ├─ holidays.js                 # 대한민국 공휴일·대체공휴일 (2025~2030)
│  ├─ manifest.json, sw.js
│  └─ icons/icon-180.png, icon-192.png, icon-512.png
├─ ios-widget/
│  └─ chohrhaen-calendar-widget.js   # Scriptable용 iOS 홈 화면 달력 위젯 스크립트
├─ supabase/
│  └─ schema.sql                 # 테이블·RLS·Storage·Realtime publication까지 한 번에!
├─ .github/workflows/
│  ├─ build-apk.yml              # 안드로이드 APK 자동 빌드 (GitHub Actions)
│  └─ deploy-web.yml             # 아이폰 PWA를 GitHub Pages에 무료 배포
├─ build.gradle.kts, settings.gradle.kts, gradle.properties
└─ README.md
```

---

## 🚀 1단계 — Supabase 무료 프로젝트 만들기 (둘 중 한 명만 하면 돼요)

1. https://supabase.com → **Start your project** (GitHub 계정으로 로그인, 카드 등록 불필요).
2. **New project** → 이름 예: `chohrhaen-diary`, 비밀번호 저장, Region은 가까운 곳(예: Northeast Asia – Tokyo/Seoul) → Create.
3. 왼쪽 메뉴 **SQL Editor** → **New query** → 이 프로젝트의 `supabase/schema.sql` 내용을 **전부 복사해서 붙여넣고 RUN**!
   - 이 한 번의 실행으로 만들어지는 것:
     - `public.events`, `public.memos`, `public.photos` 테이블 (+ 인덱스)
     - `ALTER TABLE ... REPLICA IDENTITY FULL` (실시간 DELETE/UPDATE가 전체 데이터와 함께 전달됨)
     - RLS + 익명(anon) 접근 정책, 권한 부여
     - Storage 버킷 `diary-photos` (+ 정책)
     - **Realtime publication(`supabase_realtime`)에 세 테이블 등록** ← 실시간 동기화의 핵심!
   - `schema.sql`은 여러 번 실행해도 안전하게 작성돼 있어요.
4. 왼쪽 메뉴 **Project Settings (⚙️) → API** 에서 두 가지를 복사해 둬요:
   - **Project URL** (예: `https://abcdefgh.supabase.co`)
   - **anon public key** (eyJ... 로 시작하는 긴 문자열)
5. **우리 둘만의 방 코드(couple_code)** 를 정해요. 예: `chohrhaen-777` (기본값은 `chohrhaen`).
   - 두 휴대폰(안드로이드 앱 + 아이폰 PWA)에 **같은 값**을 입력하면 서로의 데이터가 보여요. 남들이 모르는 나만의 코드로 바꾸는 걸 추천!

---

## 🤖 2단계 — 초르의 안드로이드 앱 (APK) 만들기 & 설치

### 2-1. GitHub에 올리기
1. https://github.com → **New repository** → 이름 예: `chohrhaen-diary` → **Private** 추천 → Create repository.
2. 이 `chohrhaen-diary` 폴더 **안의 내용 전부**(`.github` 숨김 폴더 포함!)를 저장소에 올려요.
   - 방법 A (쉬움): 저장소 페이지 → **Add file → Upload files** → 폴더 안 파일들을 끌어다 놓기 (`.github` 폴더까지 꼭!)
   - 방법 B (명령어):
     ```bash
     cd chohrhaen-diary
     git init
     git add .
     git commit -m "초르핸일기장♥ 첫 커밋"
     git branch -M main
     git remote add origin https://github.com/<내아이디>/chohrhaen-diary.git
     git push -u origin main
     ```
3. 업로드가 끝나면 **Actions** 탭 → `Build Debug APK` 워크플로가 자동으로 돌아요. (안 돌면 `Build Debug APK` 클릭 → **Run workflow**)
   - 빌드 설정: **JDK 17 + Gradle 8.9 + AGP 8.7.3 + Kotlin 2.0.21 + Compose BOM 2024.12.01** (서로 호환 검증된 조합)
   - 워크플로가 `gradle/actions/setup-gradle@v4`로 Gradle 8.9를 직접 설치하므로 `gradle-wrapper.jar`가 따로 필요 없어요.
4. 초록 체크 ✅ 가 뜨면 그 실행을 눌러 맨 아래 **Artifacts** → `chohrhaen-diary-debug.apk` 다운로드 → 압축 풀면 `chohrhaen-diary-debug.apk` 파일!

### 2-2. 안드로이드 폰에 설치
1. 받은 APK 파일을 폰으로 옮겨요 (카카오톡 나에게 보내기, Google Drive, USB 등).
2. 파일 관리자에서 APK를 탭 → "출처를 알 수 없는 앱 설치" 허용 → **설치** → **열기**.
3. 앱 이름은 **초르핸일기장♥**. 처음 열면 샘플 일정 4개·샘플 메모 2개가 보여요 (설정에서 지울 수 있어요).

### 2-3. 앱 설정
앱 아래 **설정** 탭 →
1. **내 닉네임**: `♥ 초르` 선택.
2. **Project URL / Anon Key (anon public) / 방 코드** 에 1단계에서 복사한 값을 입력.
3. **저장하기** → 잠시 후 상태가 **`실시간 연결됨 ●`** 로 바뀌면 성공!
4. **지금 동기화** 를 한 번 눌러 초기 데이터를 맞춰요.
5. **샘플 데이터 지우기** 로 샘플을 정리해도 좋아요.

### 2-4. 안드로이드 홈 화면 달력 위젯 추가
1. 홈 화면 빈 곳을 **길게 누르기 → 위젯** → **초르핸일기장♥ 캘린더** → 홈 화면에 끌어다 놓기 (4×3 이상, 크기 조절 가능).
2. 위젯 사용법:
   - 왼쪽 **‹ / ›** 버튼: 이전/다음 달
   - 가운데 **♡ 2026년 12월** 탭: 이번 달로 되돌리기
   - 위젯 아무 곳이나 탭: 앱의 **캘린더 탭**이 열림
   - 삼성 캘린더 스타일: 날짜 아래에 **일정 제목이 들어간 색깔 알약(최대 2줄, 3개 이상이면 `+N`)** 이 표시돼요. 글자는 흰색 굵은 글씨로 자동 말줄임 처리돼요.
   - 이전/다음 달 날짜는 흐리게 표시되고, 그 칸의 일정도 함께 보여요. 5주 안에 끝나는 달은 6주째 줄을 숨겨요.
   - 오늘 날짜는 동그라미로 강조(라이트: 핑크, 다크: 흰색).
   - 오른쪽 아래 **＋ 버튼**: 앱을 열자마자 **일정 추가** 창이 떠요.
   - 앱 **설정 탭 → 위젯 꾸미기 ♥** 에서 **글자 크기(작게/보통/크게/아주 크게)**, **테마(라이트/다크/시스템)**, **배경 투명도(불투명/살짝 투명/투명하게)** 를 누르는 즉시 위젯에 적용할 수 있어요. (미리보기 포함)
   - 위젯을 크게(4×4 이상) 키우면 일정 알약이 2줄까지 보여요. 작으면 1줄만 표시돼요.
3. 앱을 켜 둔 동안에는 일정을 추가·수정·삭제하거나 **다른 사람의 변경이 실시간으로 들어오면** 위젯이 **즉시** 다시 그려져요.
4. ⚠️ **솔직히 말하면**: 앱을 완전히 닫은 상태(백그라운드/화면 꺼짐)에서는 Android 배터리 최적화(Doze) 때문에 백그라운드 동기화(WorkManager, 최소 15분 주기)가 **15분~수십 분 늦게** 반영될 수 있어요. 앱을 열면 그 즉시 최신 상태로 맞춰지고 위젯도 갱신돼요.

---

## 📱 3단계 — 핸의 아이폰 PWA 설치 (무료 · 앱스토어 불필요)

### 3-1. `web/` 폴더를 GitHub Pages로 무료 배포
`web/` 폴더는 정적 파일이라 GitHub Pages로 무료 HTTPS 배포가 돼요 (애플 개발자 99달러 불필요, 7일 만료도 없음!).

1. 2단계에서 만든 **같은 저장소**에 `web/` 과 `.github/workflows/deploy-web.yml` 이 이미 함께 올라가 있어요.
2. 저장소 → **Settings → Pages** → **Build and deployment → Source** 를 **`GitHub Actions`** 로 선택.
3. 저장소 **Actions** 탭 → `Deploy PWA to GitHub Pages` 가 자동 실행(아니면 **Run workflow**) → 초록 체크 ✅.
4. 배포 주소가 생겨요: `https://<깃허브아이디>.github.io/<저장소이름>/`
   - 예: `https://mincheol.github.io/chohrhaen-diary/`
   - 이 주소를 `ios-widget`의 `CONFIG.PWA_URL` 에도 넣어요.
   - ⚠️ 저장소가 **Private** 이면 GitHub Pages 무료 플랜에서 공개 배포가 안 될 수 있어요. 그 경우 (a) 저장소 공개로 바꾸거나, (b) Netlify Drop(https://app.netlify.com/drop)에 `web/` 폴더를 끌어다 놓기만 해도 무료 HTTPS 주소가 나와요! (README 맨 아래 대안 참고)

### 3-2. 핸의 아이폰에 홈 화면 앱으로 추가 (Safari 필수!)
1. 아이폰 **Safari** 로 위 주소를 열어요. (카카오톡/인스타 내 브라우저 말고 **Safari**!)
2. 아래 **공유 버튼 ⬆️** → **홈 화면에 추가** → 이름이 `초르핸일기장♥` 인지 확인 → **추가**.
3. 홈 화면의 **초르핸일기장♥** 아이콘을 눌러 열기 → 전체 화면 앱처럼 동작해요 (상태바·노치 대응, iOS PWA).
4. 아래 **설정** 탭 →
   - **내 닉네임**: `♥ 핸` 선택
   - **Project URL / Anon Key / 방 코드** 는 초르와 **똑같이** 입력 → **저장하기**
   - 상태가 **`실시간 연결됨 ●`** 이 되면 완성! **지금 동기화** 한 번 누르기.
5. 이제 초르가 안드로이드에서 일정을 수정하면 1~2초 안에 핸의 아이폰에 나타나고, 그 반대도 돼요. 메모장·사진기록도 동일해요!
   - 사진은 고를 때 자동으로 **최대 1280px · JPEG 80%** 로 압축해서 Supabase Storage(`diary-photos`)에 올라가요.

> 📌 아이폰 PWA 안에서 **실시간 1~2초 동기화**가 동작해요(WebSocket). 앱을 백그라운드에 두면 iOS가 연결을 잠시 끊을 수 있는데, 다시 앱을 열면 즉시 재연결 + 최신 동기화돼요.

---

## 🧸 4단계 — 핸의 아이폰 홈 화면 달력 위젯 (무료 앱 Scriptable)

> 아이폰의 기본 홈 화면 위젯은 앱에 직접 넣을 수 없고, **Scriptable**이라는 무료 앱을 이용하면 우리 앱과 똑같은 Supabase `events`를 읽는 **진짜 달력 위젯**을 만들 수 있어요.
> ⚠️ 솔직히 말하면: iOS는 위젯 새로고침 주기를 시스템이 정해요(보통 **15~60분마다** 자동). 즉 위젯은 앱/PWA처럼 1~2초 실시간은 아니고 주기적으로 갱신돼요. (위젯을 탭하면 즉시 PWA가 열려요!)

1. App Store에서 **Scriptable** (무료) 설치.
2. Scriptable 앱 → 오른쪽 위 **＋** → 새 스크립트가 열리면 `ios-widget/chohrhaen-calendar-widget.js` 파일 내용을 **전부 복사해서 붙여넣기**.
3. 맨 위 `CONFIG` 4가지만 채우기:
   ```js
   const CONFIG = {
     SUPABASE_URL: 'https://abcdefgh.supabase.co',
     SUPABASE_ANON_KEY: 'eyJhbGciOi...',
     COUPLE_CODE: 'chohrhaen-777',
     PWA_URL: 'https://<깃허브아이디>.github.io/<저장소이름>/',
     FONT_SCALE: 1.0,   // 글자 크기 0.85(작게) ~ 1.3(아주 크게)
     THEME: 'auto'      // 'light' | 'dark' | 'auto'(아이폰 다크모드 따라가기)
   };
   ```
   (왼쪽 위 제목을 눌러 이름을 `초르핸 달력`으로 저장)
4. 오른쪽 위 **▶ 재생(Play)** 버튼을 눌러 미리보기 확인 → PWA 주소가 있으면 위젯을 탭할 때 그 주소가 열려요.
5. 홈 화면 길게 누르기 → **＋** → 검색창에 **Scriptable** → **Medium(중형)** 또는 **Large(대형)** 위젯 추가.
6. 방금 만든 위젯을 **길게 누르기 → Edit Widget** → **Script** 에서 `초르핸 달력` 선택 → 완료!
   - **Medium(중형)**: 왼쪽 미니 달력 + 오른쪽 오늘·다가오는 일정
   - **Large(대형)**: 월 전체 달력(일~토, 오늘=핑크 알약, 일정 점) + 다가오는 일정 목록
   - **Small(소형)**: 이번 달 + 오늘 일정(없으면 다음 D-DAY)
   - 인터넷이 끊겨도 **마지막에 받아 둔 일정 캐시**로 예쁘게 그려져요.
   - CONFIG를 아직 안 채웠으면 귀여운 샘플 달력 + 설정 안내 문구가 나와요.

---

## 🔄 실시간 동기화 동작 방식 (요약)

```
[안드로이드 앱]                         [Supabase]                        [아이폰 PWA]
로컬 JSON 저장 (오프라인 우선)   ──▶  REST upsert (events/memos/photos)  ◀──  localStorage 저장 (오프라인 우선)
StateFlow → Compose UI 갱신      ◀──  Realtime WebSocket (postgres_changes) ──▶  화면 다시 그리기
홈 화면 위젯 즉시 갱신                 publication + REPLICA IDENTITY FULL
```

- **로컬 우선(Offline-first)**: 두 앱 모두 기기 로컬에 먼저 저장 → UI·위젯 즉시 반영 → Supabase에 비동기 push.
- **충돌 해결**: `updated_at`(ms) **최신 우선(Last-Write-Wins)** + `deleted` **소프트 삭제(무덤 행)** 로 삭제도 상대방에게 전파.
- **Realtime**: 앱/PWA가 실행 중일 때 `wss://<project>.supabase.co/realtime/v1/websocket?apikey=<anonKey>&vsn=1.0.0` 에 접속해
  `realtime:public:events`, `realtime:public:memos`, `realtime:public:photos` 채널에 `postgres_changes`(`event: "*"`)를 구독하고 25초마다 heartbeat를 보내요.
  변경 알림이 오면 0.4초 디바운스 후 전체 동기화(작은 데이터라 빠름) → 로컬 저장 → UI·위젯 갱신.
- **앱 시작/복귀 시**: 즉시 1회 동기화 + 연결 끊김이면 지수 백오프로 자동 재연결(1s→2s→4s→…→30s).
- **로그인 없음**: 2인 전용 앱이라 Supabase **anon public key**로 동작해요. `couple_code` 로 두 사람의 데이터를 구분해요.
- **사진 저장**: 업로드 전에 기기에서 **최대 1280px / JPEG 80%** 압축 → `diary-photos/{id}.jpg` → 메타데이터만 `photos` 테이블에 저장(무료 1GB 아껴요!).

---

## 🛠 문제 해결 (Troubleshooting)

| 증상 | 해결 |
|---|---|
| Actions에서 APK 빌드가 안 보임 | 저장소 **Actions** 탭 → `Build Debug APK` → **Run workflow** 수동 실행. `.github/workflows/build-apk.yml` 파일이 올라갔는지 확인. |
| APK 빌드 실패 (SDK license) | 워크플로가 자동으로 라이선스 동의 + platform 35 설치를 시도해요. 그래도 실패하면 빌드 로그의 오류 메시지를 확인해 주세요. |
| 앱에서 "동기화 실패: Supabase 401/404" | URL/Anon Key 오타 확인, `supabase/schema.sql` 을 SQL Editor에서 RUN 했는지 확인. |
| `실시간 연결됨 ●` 이 안 됨 | ① `schema.sql` 5번 단계(publication 등록)가 실행됐는지 확인 ② Supabase 무료 프로젝트가 일시정지되지 않았는지 확인 ③ 네트워크(Wi-Fi/데이터) 확인. |
| 아이폰에서 "홈 화면에 추가"가 없음 | **Safari** 로 열었는지 + **HTTPS** 주소인지 확인. 카카오톡/인스타 인앱 브라우저에서는 안 돼요. |
| 사진이 안 보임 | `diary-photos` 버킷이 public인지, Storage 정책이 있는지 `schema.sql` 재실행으로 확인. |
| 위젯이 늦게 바뀜 | 안드로이드: 앱을 열면 즉시 갱신 / 백그라운드에서는 Doze로 지연 가능. 아이폰 Scriptable: iOS 위젯 정책상 15~60분 주기. |
| 초기 샘플이 상대에게도 보임? | 샘플(`sample_`로 시작하는 ID)은 **동기화에서 제외**되고 로컬에만 있어요. 설정의 "샘플 데이터 지우기"로 언제든 삭제 가능. |

### GitHub Pages 못 쓸 때 (저장소 Private 등) — Netlify Drop 대안 (무료)
1. https://app.netlify.com/drop 접속 → `web/` 폴더를 통째로 끌어다 놓기 (로그인만 하면 무료).
2. 생긴 `https://xxxx.netlify.app` 주소를 아이폰 Safari로 열어 홈 화면에 추가! (HTTPS 자동)

---

## 🔐 보안 · 무료 한도 참고 (솔직한 안내)

- 이 앱은 **우리 둘만 쓰는 개인용 앱**으로 만들었어요. 그래서 `schema.sql`의 RLS 정책은 anon key를 가진 누구나 테이블에 접근할 수 있게 열려 있고, 데이터 분리는 앱의 `couple_code` 필터로 해요. → **저장소를 공개하지 말고**, URL/Anon Key/방 코드를 남에게 공유하지 마세요. (anon key 자체는 비밀값이 아니지만, 이 구조에서는 이 키로 데이터에 접근할 수 있어요.)
- Supabase 무료 한도: Database 500MB / Storage 1GB / Realtime 동시 연결 200개(2명은 전혀 문제 없음). 사진은 1280px·80% 압축으로 한 장에 보통 100~300KB라 1GB에 수천 장 저장 가능해요.
- GitHub Actions 무료 러너(Private 저장소는 월 2,000분 무료)로 APK 빌드 1회에 몇 분 정도면 충분해요. (Actions Artifact는 30일 보관 후 만료돼요 → 만료되면 다시 Run workflow 하면 새 APK를 받을 수 있어요.)
- Android APK는 **debug 빌드**(개인 설치용)예요. Play Store 등록용 release 서명은 하지 않았어요.

---

## 📋 앱 기능 체크리스트

- [x] 하단 4탭: 캘린더 / 메모장 / 사진기록 / 설정
- [x] 공유 캘린더: 월 그리드(일~토, 이전/다음 달 흐림), 오늘 강조, **일정 제목 색깔 알약(최대 2줄 + `+N`)**, 날짜 선택 시 목록, 추가/수정/삭제(제목·날짜·시간·컬러 태그 5종 · 텍스트 배경색 8종 · 메모·작성자), 다가오는 D-Day 스트립
- [x] 공유 메모장: 제목·내용·작성자·상단 고정·수정 시간, 체크리스트 모드(항목 추가/체크/삭제)
- [x] 공유 사진기록: 날짜별 폴라로이드 카드 그리드, 전체 화면 미리보기, 캡션·날짜·작성자 수정/삭제, 선택 시 1280px·JPEG 80% 자동 압축 후 `diary-photos` 업로드
- [x] 안드로이드 네이티브 홈 화면 달력 위젯(AppWidgetProvider + RemoteViews 42칸, 4×3+, **삼성 캘린더 스타일 색깔 일정 알약 2줄**, 이전/다음 달, **＋ 버튼으로 바로 일정 추가**, 오늘 강조, 변경 시 즉시 갱신)
- [x] 오프라인 우선 영속성(안드로이드 JSON 파일 / PWA localStorage) + Supabase REST/Storage 동기화 + `couple_code` 분리
- [x] **Supabase Realtime WebSocket으로 1~2초 양방향 동기화** (안드로이드 ↔ 아이폰 PWA ↔ 서로의 위젯)
- [x] 앱 시작/복귀 시 즉시 동기화, 끊김 시 자동 재연결(지수 백오프), WorkManager 15분 주기 백그라운드 동기화(안드로이드)
- [x] 설정: 닉네임(초르/핸), Supabase URL·Anon Key·방 코드, 실시간 상태 표시(`실시간 연결됨 ●` / `연결 중...` / `로컬 모드`), 수동 동기화, 위젯 새로고침, **위젯 꾸미기(글자 크기 4단계 · 라이트/다크/시스템 테마 · 배경 투명도 3단계, 미리보기)**, **오프닝 사진(기기에만 저장 · 켜기/끄기 · 미리보기 · 삭제)**, 샘플/전체 데이터 삭제
- [x] 아이폰 PWA: iOS 메타 태그, `viewport-fit=cover` + `safe-area-inset-bottom`, manifest, service worker(오프라인 앱 셸), 180/192/512 아이콘
- [x] iOS Scriptable 달력 위젯 스크립트(Medium/Large/Small, 오프라인 캐시, 탭 시 PWA 열기, `FONT_SCALE` 글자 크기 · `THEME` 라이트/다크/자동 테마)
- [x] GitHub Actions APK 자동 빌드 + GitHub Pages PWA 자동 배포 워크플로
- [x] v1.3.0: Supabase 카드 접기(▼/▲) · 디데이(추가/수정/삭제, 실시간 공유) · 일정 알림(Android) + 오늘의 일정 배너(iPhone PWA) · 공휴일·대체공휴일 2025~2030(앱 달력·Android 위젯·PWA·iOS 위젯) · 앱 배경사진(기기에만 저장 · 은은하게/보통/선명하게 · 삭제)
