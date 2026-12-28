import { Link } from 'react-router'
import { useAuth } from '../auth.jsx'
import TopBar from '../components/TopBar.jsx'
import { APP_NAME, CONTACT } from '../config.js'

function Section({ title, children }) {
  return <section className="col gap-8"><h2 className="h2">{title}</h2>{children}</section>
}

/** 개인정보처리방침. 로그인하지 않아도 볼 수 있다. 저장하는 정보가 바뀌면 여기도 같이 고친다. */
export default function PrivacyPage() {
  const { user } = useAuth()
  return (
    <div className="page">
      <TopBar title="개인정보처리방침" />
      <main className="col gap-20 pad-20-16 text-14 lh policy">
        <p>{APP_NAME}은 개인이 무료로 운영하는 모임 관리 서비스입니다. 서비스를 제공하는 데 필요한 정보만 받고, 아래와 같이 다룹니다.</p>

        <Section title="1. 받는 정보와 쓰는 곳">
          <ul className="plain-list">
            <li><b>카카오로 시작할 때:</b> 카카오 회원번호, 닉네임, 프로필 사진. 이용자를 구분하고 모임에서 이름과 사진을 보여 주는 데 씁니다.</li>
            <li><b>이름으로 시작할 때:</b> 직접 적은 이름. 다시 들어올 때 쓰는 복구 코드도 만들어 보관합니다.</li>
            <li><b>이용하면서 적은 내용:</b> 한 줄 소개, 모임별 닉네임, 공지, 글, 사진, 댓글, 투표, 참석 여부, 동반인 이름, 운영진 메시지. 같은 모임 사람들과 나누는 데 씁니다.</li>
            <li><b>회비를 받을 때:</b> 글쓴이가 적은 은행, 계좌번호, 예금주, 카카오페이 송금 링크와 멤버의 송금 확인 여부. 모임 사람들에게 보여 주는 데 씁니다.</li>
            <li><b>휴대폰 알림을 켤 때:</b> 브라우저가 만든 알림 주소와 암호화 키. 알림을 보내는 데 씁니다.</li>
            <li><b>카카오톡 메시지를 켤 때:</b> 카카오가 발급한 토큰. 이용자가 고른 친구에게 메시지를 보내는 데 씁니다. 카카오톡 친구 목록은 그때그때 불러오고 저장하지 않습니다.</li>
            <li><b>자동으로 생기는 정보:</b> 접속 주소(IP). 복구 코드를 마구 넣는 것을 막고 서버를 운영하는 데 씁니다.</li>
          </ul>
          <p>서비스 관리자는 부적절한 모임을 지우기 위해 모든 모임의 이름, 소개, 방장 이름, 멤버 수와 글 수를 볼 수 있습니다.</p>
        </Section>

        <Section title="2. 보관 기간과 삭제">
          <p>탈퇴할 때까지 보관하고, 탈퇴하면 바로 지웁니다. 카카오톡 메시지나 휴대폰 알림만 끄면 그 기능의 정보만 지웁니다.</p>
          <p>다른 사람이 자기 글에 적은 내용(예: @이름)은 그 글에 남습니다. 서버 업체의 복구용 기록과 접속 기록은 업체의 보관 기간이 지나면 지워집니다.</p>
        </Section>

        <Section title="3. 다른 곳에 주는지">
          <p>이용자의 정보를 팔거나 광고에 쓰지 않습니다. 이용자가 직접 친구를 골라 카카오톡 메시지를 보낼 때만 메시지 내용이 카카오를 거쳐 그 친구에게 전달됩니다.</p>
        </Section>

        <Section title="4. 정보를 맡기는 곳">
          <p>서비스를 운영하려고 아래 해외 업체의 서버를 씁니다. 이용하는 동안 인터넷으로 전송되고 탈퇴할 때까지 보관됩니다.</p>
          <ul className="plain-list">
            <li><b>Render (미국 회사, 싱가포르 서버):</b> 서비스 서버 운영</li>
            <li><b>Neon (미국 회사):</b> 글, 사진, 회원 정보 보관</li>
            <li><b>Vercel (미국 회사):</b> 화면 제공, 접속 기록</li>
            <li><b>Google, Apple, Mozilla 등 브라우저 회사:</b> 휴대폰 알림을 켰을 때 암호화된 알림 전달</li>
          </ul>
          <p>원하지 않으면 탈퇴할 수 있지만, 이 업체들 없이는 서비스를 제공할 수 없습니다.</p>
        </Section>

        <Section title="5. 이용자의 권리">
          <p>내 정보는 프로필 화면에서 언제든 보고 고칠 수 있습니다. 프로필 화면 맨 아래의 <b>회원 탈퇴</b>를 누르면 정보를 모두 지울 수 있습니다.</p>
          {user && <Link to="/me/leave" className="link">회원 탈퇴로 가기</Link>}
        </Section>

        <Section title="6. 만 14세 미만">
          <p>만 14세 미만은 이용할 수 없습니다. 만 14세 미만인 것을 알게 되면 계정과 정보를 지웁니다.</p>
        </Section>

        <Section title="7. 안전하게 지키는 방법">
          <p>모든 통신을 암호화하고, 모임의 글과 멤버 목록은 그 모임의 멤버만 볼 수 있게 합니다. 로그인 정보는 이용자의 브라우저 저장 공간에 둡니다.</p>
        </Section>

        <Section title="8. 문의">
          <p>개인정보 관리는 {APP_NAME} 운영자가 맡습니다.</p>
          {CONTACT && <p>문의: <a href={CONTACT} target="_blank" rel="noreferrer" style={{ textDecoration: 'underline' }}>카카오톡 오픈채팅</a> ({CONTACT})</p>}
          <p>다른 도움이 필요하면 개인정보침해신고센터(privacy.kisa.or.kr, 국번 없이 118)에 물어볼 수 있습니다.</p>
        </Section>
        <p className="muted">시행일: 2026년 12월 28일</p>
      </main>
    </div>
  )
}
