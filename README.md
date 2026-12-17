# Snapfeed

사진과 짧은 글을 올리고, 좋아요·댓글·팔로우로 소통하는 간단한 SNS입니다.

- **서버**: Kotlin + Spring Boot 4 (Web MVC, Data JPA), H2 데이터베이스(파일 저장)
- **화면**: React 19 + React Router + Vite (JavaScript)

## 기능

- 회원가입 / 로그인 / 로그아웃 (토큰 방식, 비밀번호는 BCrypt로 저장)
- 게시글 작성: 사진 최대 5장(장당 10MB, JPG·PNG·GIF·WEBP) + 글, 사진 없이 글만도 가능
- 피드: 전체 / 팔로잉 탭, 아래로 내리면 자동으로 더 불러오기
- 사진 여러 장 넘겨 보기, 더블클릭으로 좋아요
- 좋아요, 댓글 (댓글은 작성자나 게시글 주인이 삭제)
- 내 게시글 수정 / 삭제
- 프로필: 게시물 그리드, 팔로워·팔로잉 수, 팔로우 버튼
- 프로필 편집: 이름, 소개, 프로필 사진
- 사람 검색 (아이디·이름)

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

브라우저에서 http://localhost:5173 을 열면 됩니다. 화면 개발 서버가 `/api`, `/uploads` 요청을 8080 서버로 넘겨 줍니다.

데이터는 `backend/data/`(DB)와 `backend/uploads/`(사진)에 저장됩니다. 처음부터 다시 하고 싶으면 두 폴더를 지우면 됩니다.

## 테스트

```bash
cd backend
./gradlew test
```

## 폴더 구조

```
backend/
  src/main/kotlin/com/snapfeed/
    auth/     회원가입·로그인, 토큰 확인(AuthInterceptor), @LoginUser
    user/     사용자, 팔로우, 프로필
    post/     게시글, 사진 저장, 좋아요, 댓글
    common/   응답 DTO, 예외 처리
    config/   CORS, 업로드 경로 설정
frontend/
  src/
    api.js        서버 API 호출
    auth.jsx      로그인 상태 관리
    components/   네비게이션, 게시글 카드, 사진 넘기기 등
    pages/        피드, 로그인, 글쓰기, 게시글 상세, 프로필, 검색
```

## API 요약

| 메서드 | 경로 | 설명 |
| --- | --- | --- |
| POST | `/api/auth/signup` | 가입 `{username, password, displayName}` → `{token, user}` |
| POST | `/api/auth/login` | 로그인 → `{token, user}` |
| POST | `/api/auth/logout` | 로그아웃 |
| GET | `/api/auth/me` | 내 정보 |
| GET | `/api/posts?scope=all\|following&cursor=` | 피드 |
| POST | `/api/posts` | 글쓰기 (multipart: `content`, `images`) |
| GET / PATCH / DELETE | `/api/posts/{id}` | 게시글 조회 / 수정 / 삭제 |
| POST / DELETE | `/api/posts/{id}/like` | 좋아요 / 취소 |
| GET / POST | `/api/posts/{id}/comments` | 댓글 목록 / 작성 |
| DELETE | `/api/comments/{id}` | 댓글 삭제 |
| GET | `/api/users?q=` | 사람 검색 |
| GET | `/api/users/{username}` | 프로필 |
| GET | `/api/users/{username}/posts` | 사용자 게시글 |
| PATCH | `/api/users/me` | 프로필 편집 (multipart: `displayName`, `bio`, `avatar`) |
| POST / DELETE | `/api/users/{username}/follow` | 팔로우 / 취소 |

로그인이 필요한 요청은 `Authorization: Bearer <token>` 헤더를 붙입니다.

## 다음에 해볼 만한 것

- 운영용 DB(PostgreSQL/MySQL)와 사진 저장소(S3 등)로 교체
- 알림, 해시태그, 저장(북마크), 동영상
- 배포 (서버는 Docker, 화면은 정적 호스팅)
