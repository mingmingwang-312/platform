import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { eventText, mapSearchUrl } from '../format.js'
import { AvatarStack } from './Avatar.jsx'
import Companions from './Companions.jsx'
import FeeCard from './FeeCard.jsx'
import { CopyIcon, PinIcon } from './Icons.jsx'
import { copyText, useToast } from './Toast.jsx'

/** 공지와 게시글에 붙은 일정·장소·참석 체크·회비. */
export default function EventSections({ post, setPost }) {
  const toast = useToast()
  const { user: me } = useAuth()
  const [going, setGoing] = useState([])
  const [busy, setBusy] = useState(false)
  const a = post.attendance

  useEffect(() => {
    if (!a) return
    api.attendance(post.id).then((d) => setGoing(d.going)).catch(() => {})
  }, [post.id, a?.going]) // eslint-disable-line react-hooks/exhaustive-deps

  const attend = async (status) => {
    if (busy) return
    setBusy(true)
    try {
      setPost(await api.attend(post.id, a.myStatus === status ? null : status))
    } catch (e) {
      toast(e.message)
    } finally {
      setBusy(false)
    }
  }

  const copyAddress = async (p) => {
    if (await copyText(p.address || p.name)) toast('주소를 복사했어요.')
  }

  const othersCompanions = going.filter((x) => x.user.id !== me?.id)
    .flatMap((x) => (x.companions ?? []).map((name) => ({ owner: x.user, name })))
  const full = a?.capacity != null && a.going >= a.capacity && a.myStatus !== 'GOING'
  return (
    <>
      {post.eventAt && (
        <section className="place-card" aria-label="일정과 장소">
          <div className="col gap-4">
            <span className="text-13 strong green">{post.places[0]?.label ? `${post.places[0].label} · ` : ''}{eventText(post.eventAt)}{post.places[0]?.time ? ` ~ ${post.places[0].time}` : ''}</span>
            {post.places[0] ? (
              <>
                <span className="text-17 strong">{post.places[0].name}</span>
                {post.places[0].address && <span className="text-13 muted">{post.places[0].address}</span>}
                {post.places[0].memo && <span className="text-13 muted">{post.places[0].memo}</span>}
              </>
            ) : <span className="text-15 muted">장소는 정해지면 알려드릴게요</span>}
          </div>
          {post.places[0] && <PlaceButtons place={post.places[0]} onCopy={copyAddress} />}
        </section>
      )}
      {!post.eventAt && post.places[0] && <PlaceSection place={post.places[0]} onCopy={copyAddress} />}
      {post.places.slice(1).map((p, i) => <PlaceSection key={i} place={p} onCopy={copyAddress} />)}

      {a && (
        <section className="attend-card" aria-label="참석 체크">
          <Link to={`/p/${post.id}/attendance`} className="row gap-8 attend-head">
            <AvatarStack users={going.map((x) => x.user)} />
            <span className="text-15 strong grow">참석 {a.going}{a.capacity ? ` / ${a.capacity}` : ''}명</span>
            <span className="text-13 green">명단 보기</span>
          </Link>
          {a.open ? (
            <div className="row gap-8">
              <button className={`btn attend ${a.myStatus === 'GOING' ? 'on' : ''}`} aria-pressed={a.myStatus === 'GOING'} onClick={() => attend('GOING')} disabled={busy || full}>
                {full ? '정원이 다 찼어요' : '참석해요'}
              </button>
              <button className={`btn attend ${a.myStatus === 'NOT_GOING' ? 'off' : ''}`} aria-pressed={a.myStatus === 'NOT_GOING'} onClick={() => attend('NOT_GOING')} disabled={busy}>
                못 가요
              </button>
            </div>
          ) : (
            <p className="text-13 muted">{a.myStatus === 'GOING' ? '참석했어요' : a.myStatus === 'NOT_GOING' ? '불참했어요' : '참석 체크가 끝났어요'}</p>
          )}
          <Companions post={post} setPost={setPost} others={othersCompanions} />
        </section>
      )}

      {post.fee && <FeeCard post={post} setPost={setPost} />}
    </>
  )
}

function PlaceButtons({ place, onCopy }) {
  return (
    <div className="row gap-8">
      <a className="btn small-btn" href={mapSearchUrl(place)} target="_blank" rel="noreferrer"><PinIcon width={16} height={16} />지도·길찾기</a>
      <button className="btn small-btn" onClick={() => onCopy(place)}><CopyIcon width={16} height={16} />주소 복사</button>
    </div>
  )
}

function PlaceSection({ place, onCopy }) {
  return (
    <section className="place-card second" aria-label={`${place.label ?? ''} 장소`}>
      <div className="col gap-4">
        <span className="text-13 strong">{[place.label, place.time && `${place.time}부터`].filter(Boolean).join(' · ') || '장소'}</span>
        <span className="text-15 strong">{place.name}</span>
        {place.address && <span className="text-13 muted">{place.address}</span>}
        {place.memo && <span className="text-13 muted">{place.memo}</span>}
      </div>
      <PlaceButtons place={place} onCopy={onCopy} />
    </section>
  )
}
