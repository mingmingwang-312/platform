import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../api.js'
import Avatar from '../components/Avatar.jsx'
import { SearchIcon } from '../components/Icons.jsx'

export default function SearchPage() {
  const [params, setParams] = useSearchParams()
  const [q, setQ] = useState(params.get('q') ?? '')
  const [results, setResults] = useState([])
  const [searched, setSearched] = useState(false)

  useEffect(() => {
    const term = q.trim()
    const t = setTimeout(async () => {
      setParams(term ? { q: term } : {}, { replace: true })
      if (!term) { setResults([]); setSearched(false); return }
      setResults(await api.searchUsers(term).catch(() => []))
      setSearched(true)
    }, 250)
    return () => clearTimeout(t)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [q])

  return (
    <div className="card search">
      <div className="search-box">
        <SearchIcon width={18} height={18} />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="아이디나 이름으로 사람 찾기" autoFocus />
      </div>
      <ul className="user-list">
        {results.map((u) => (
          <li key={u.id}>
            <Link to={`/u/${u.username}`}>
              <Avatar user={u} size={44} />
              <span>
                <span className="strong">{u.username}</span>
                <span className="muted small block">{u.displayName}</span>
              </span>
            </Link>
          </li>
        ))}
      </ul>
      {searched && results.length === 0 && <p className="muted center">'{q.trim()}'와 맞는 사람이 없어요.</p>}
    </div>
  )
}
