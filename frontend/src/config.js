// 서비스 이름이 정해지면 여기만 바꾸면 된다. (index.html의 <title>도 같이)
export const APP_NAME = 'Gruping'

// 개인정보처리방침에 보이는 문의처(이메일 등). 비어 있으면 보이지 않는다.
export const CONTACT = 'https://open.kakao.com/o/sgchWp3i'

// 서버 주소. 로컬 개발은 비워 두면 Vite 프록시(/api → localhost:8080)를 쓰고,
// 클라우드 배포(Vercel)에서는 VITE_API_BASE 환경변수에 서버 주소(예: https://gruping-api.onrender.com)를 넣는다.
export const API_BASE = (import.meta.env.VITE_API_BASE ?? '').replace(/\/+$/, '')

// 서버에 올린 사진(/uploads/...)은 서버 주소를 붙여서 연다. 카카오 프로필 사진 같은 전체 주소는 그대로.
export const mediaUrl = (url) => (url && url.startsWith('/uploads/') ? API_BASE + url : url)
