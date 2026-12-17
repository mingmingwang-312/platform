import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import Avatar from '../components/Avatar.jsx'
import { CloseIcon, ImageIcon } from '../components/Icons.jsx'

const MAX_IMAGES = 5
const MAX_BYTES = 10 * 1024 * 1024

export default function NewPostPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const inputRef = useRef(null)
  const [files, setFiles] = useState([])
  const [content, setContent] = useState('')
  const [dragging, setDragging] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => () => files.forEach((f) => URL.revokeObjectURL(f.preview)), [files])

  const addFiles = (list) => {
    setError('')
    const picked = Array.from(list).filter((f) => f.type.startsWith('image/'))
    const tooBig = picked.find((f) => f.size > MAX_BYTES)
    if (tooBig) return setError(`${tooBig.name}: 사진은 10MB 이하만 올릴 수 있어요.`)
    const next = [...files, ...picked.map((file) => ({ file, preview: URL.createObjectURL(file) }))]
    if (next.length > MAX_IMAGES) setError(`사진은 최대 ${MAX_IMAGES}장까지 올릴 수 있어요.`)
    setFiles(next.slice(0, MAX_IMAGES))
  }

  const removeAt = (i) => setFiles(files.filter((_, idx) => idx !== i))

  const submit = async (e) => {
    e.preventDefault()
    if (!content.trim() && files.length === 0) return setError('사진이나 내용을 넣어 주세요.')
    setBusy(true)
    setError('')
    const form = new FormData()
    form.append('content', content)
    files.forEach(({ file }) => form.append('images', file))
    try {
      const post = await api.createPost(form)
      navigate(`/p/${post.id}`)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <form className="card new-post" onSubmit={submit}>
      <h1 className="page-title">새 게시물</h1>
      <div
        className={`dropzone ${dragging ? 'dragging' : ''} ${files.length ? 'has-files' : ''}`}
        onDragOver={(e) => { e.preventDefault(); setDragging(true) }}
        onDragLeave={() => setDragging(false)}
        onDrop={(e) => { e.preventDefault(); setDragging(false); addFiles(e.dataTransfer.files) }}
      >
        {files.length === 0 ? (
          <button type="button" className="dropzone-empty" onClick={() => inputRef.current.click()}>
            <ImageIcon width={44} height={44} />
            <strong>사진을 여기로 끌어다 놓으세요</strong>
            <span className="muted">또는 눌러서 선택 · 최대 {MAX_IMAGES}장, 장당 10MB</span>
          </button>
        ) : (
          <div className="thumbs">
            {files.map((f, i) => (
              <div className="thumb" key={f.preview}>
                <img src={f.preview} alt="" />
                <button type="button" onClick={() => removeAt(i)} aria-label="사진 빼기"><CloseIcon width={14} height={14} /></button>
              </div>
            ))}
            {files.length < MAX_IMAGES && (
              <button type="button" className="thumb thumb-add" onClick={() => inputRef.current.click()} aria-label="사진 추가">+</button>
            )}
          </div>
        )}
        <input ref={inputRef} type="file" accept="image/jpeg,image/png,image/gif,image/webp" multiple hidden onChange={(e) => { addFiles(e.target.files); e.target.value = '' }} />
      </div>
      <div className="composer">
        <Avatar user={user} size={34} />
        <textarea value={content} onChange={(e) => setContent(e.target.value)} placeholder="무슨 이야기를 나누고 싶나요?" rows={4} maxLength={2000} />
      </div>
      <div className="row-between">
        <span className="muted small">{content.length} / 2000</span>
        <div className="row">
          <button type="button" className="btn btn-ghost" onClick={() => navigate(-1)}>취소</button>
          <button className="btn btn-primary" disabled={busy}>{busy ? '올리는 중…' : '공유하기'}</button>
        </div>
      </div>
      {error && <p className="form-error" role="alert">{error}</p>}
    </form>
  )
}
