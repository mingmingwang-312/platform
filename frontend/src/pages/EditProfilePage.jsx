import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'

export default function EditProfilePage() {
  const { user, setUser } = useAuth()
  const navigate = useNavigate()
  const [displayName, setDisplayName] = useState('')
  const [bio, setBio] = useState('')
  const [avatar, setAvatar] = useState(null)
  const [preview, setPreview] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.profile(user.username).then((p) => { setDisplayName(p.displayName); setBio(p.bio) })
  }, [user.username])

  useEffect(() => () => preview && URL.revokeObjectURL(preview), [preview])

  const pick = (e) => {
    const file = e.target.files[0]
    if (!file) return
    setAvatar(file)
    setPreview(URL.createObjectURL(file))
  }

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    const form = new FormData()
    form.append('displayName', displayName)
    form.append('bio', bio)
    if (avatar) form.append('avatar', avatar)
    try {
      const p = await api.updateMe(form)
      setUser({ ...user, displayName: p.displayName, avatarUrl: p.avatarUrl })
      navigate(`/u/${user.username}`)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <form className="card settings" onSubmit={submit}>
      <h1 className="page-title">프로필 편집</h1>
      <div className="row avatar-row">
        <Avatar user={preview ? { ...user, avatarUrl: preview } : user} size={64} />
        <div>
          <p className="strong">{user.username}</p>
          <label className="link-btn strong">
            프로필 사진 바꾸기
            <input type="file" accept="image/jpeg,image/png,image/gif,image/webp" hidden onChange={pick} />
          </label>
        </div>
      </div>
      <label>
        <span>이름</span>
        <input value={displayName} onChange={(e) => setDisplayName(e.target.value)} maxLength={50} required />
      </label>
      <label>
        <span>소개</span>
        <textarea value={bio} onChange={(e) => setBio(e.target.value)} rows={4} maxLength={300} placeholder="나를 소개해 보세요" />
        <span className="muted small">{bio.length} / 300</span>
      </label>
      {error && <p className="form-error" role="alert">{error}</p>}
      <div className="row-end">
        <button type="button" className="btn btn-ghost" onClick={() => navigate(-1)}>취소</button>
        <button className="btn btn-primary" disabled={busy}>{busy ? '저장 중…' : '저장'}</button>
      </div>
    </form>
  )
}
