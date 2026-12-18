# Gruping

200명 넘는 단톡방에서 20~50명짜리 작은 모임을 열 때, 참석 체크용 단톡방을 또 만들지 않고
링크 하나로 공지·참석 체크·사진·투표를 한곳에서 하는 모바일 웹입니다.

- **서버**: Kotlin + Spring Boot 4 (Web MVC, Data JPA), H2 데이터베이스(파일 저장)
- **화면**: React 19 + React Router + Vite (JavaScript), 모바일 화면 기준

## 기능

- 별도 회원가입 없음: 이름만 적고 시작(게스트) 또는 카카오 로그인(설정했을 때)
- 모임 만들기: 이름·소개·정원(최대 100명)·자동 종료 일시·입장 승인 여부
- 초대 링크: 링크로 들어오면 다음 일정에 자동으로 참석 체크, 승인 필요 모임은 방장·부방장이 승인
- 일정 공지: 날짜·시간·장소 여러 곳(1차, 2차…), 참석해요/못 가요, 정원 관리, 참석 명단
  - 다음 일정 공지를 올리면 이전 일정 공지는 '지난 일정'으로 보관
- 모임 화면: 상단 공지 한 줄 + 피드(전체/사진/투표/나를 태그), 글쓰기 버튼
- 게시글: 사진 최대 10장, @멤버 태그(@모두), 위치 붙이기, 좋아요, 댓글
- 투표(방장·부방장), 공지에 투표 같이 올리기
- 멤버 관리: 승인/거절, 부방장 지정, 방장 넘기기, 내보내기, 게스트에게 메시지(프로필 이름 변경 요청)
- 앱 안 알림: 태그, 새 공지, 입장 요청·승인
- 모임 끝내기(직접 또는 자동 종료) → 지난 모임으로 보관, 방장은 모임 지우기 가능
- 왼쪽 드로어에서 모임 사이 이동

서비스 이름(Gruping)은 `frontend/src/config.js`의 `APP_NAME`과 `frontend/index.html`의 `<title>`에서 바꿉니다.

## 실행 방법

필요한 것: JDK 21, Node.js 20 이상

```bash
# 1) 서버 (http://localhost:8080)
cd backend
./gradlew bootRun

# 2) 화면 (http://localhost:5173) - 새 터미널에서
cd frontend
npm install
npm run dev
```

브라우저에서 http://localhost:5173 을 열면 됩니다. 같은 와이파이에 있는 휴대폰에서는
`npm run dev`가 보여 주는 Network 주소(예: http://192.168.0.10:5173)로 열 수 있습니다.

데이터는 `backend/data/`(DB)와 `backend/uploads/`(사진)에 저장됩니다. 처음부터 다시 하려면 두 폴더를 지우면 됩니다.

### 카카오 로그인 켜기 (선택)

1. [카카오 디벨로퍼스](https://developers.kakao.com)에서 애플리케이션을 만들고 카카오 로그인을 켭니다.
2. Redirect URI에 `http://localhost:5173/auth/kakao` (휴대폰으로 열 주소도 같이)를 등록합니다.
3. 동의 항목에서 닉네임, 프로필 사진을 켭니다.
4. 서버를 REST API 키와 함께 실행합니다.

```bash
KAKAO_REST_API_KEY=발급받은키 ./gradlew bootRun
# Windows PowerShell: $env:KAKAO_REST_API_KEY="발급받은키"; ./gradlew bootRun
```

키가 없으면 카카오 버튼은 보이지 않고 이름으로만 들어옵니다. 게스트로 쓰다가 카카오를 연결하면 같은 계정이 이어집니다.

## 테스트

```bash
cd backend
./gradlew test
```

## 폴더 구조

```
backend/src/main/kotlin/com/moim/
  auth/     게스트·카카오 로그인, 토큰
  group/    모임, 멤버십, 초대 링크, 권한
  post/     게시글·공지·투표, 사진, 장소, 참석, 댓글, 좋아요, 태그
  notify/   앱 안 알림, 운영진 메시지
frontend/src/
  pages/       화면 (메인, 모임, 공지, 글쓰기, 멤버, 초대 입장 …)
  components/  드로어, 시트, 글 카드, 투표, 댓글 …
```

## 다음에 할 일

- 지도 미리보기(카카오맵 JavaScript 키 필요), 장소 검색
- 카카오톡 알림
- 동영상 올리기
