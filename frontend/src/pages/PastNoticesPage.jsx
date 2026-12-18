import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api.js'
import TopBar from '../components/TopBar.jsx'
import { eventText } from '../format.js'

export default function PastNoticesPage() {
  const { id } = useParams()
  const [list, setList] = useState(null)
  useEffect(() => { api.notices(id, true).then(setList).catch(() => setList([])) }, [id])
  return (
    <div className="page bg-soft">
      <TopBar title="지난 일정" />
      <main className="pad-20-16">
        {list?.length === 0 && <div className="empty-card">지난 일정이 없어요.</div>}
        {list?.length > 0 && (
          <div className="list-card">
            {list.map((n) => (
              <Link key={n.id} to={`/p/${n.id}`} className="past-row">
                <div className="col gap-2 min0">
                  <span className="text-15 medium ellipsis">{n.title}</span>
                  <span className="text-13 muted">
                    {n.eventAt ? eventText(n.eventAt) : ''}{n.places[0] ? ` · ${n.places[0].name}` : ''}{n.attendance ? ` · ${n.attendance.going}명 참석` : ''}
                  </span>
                </div>
              </Link>
            ))}
          </div>
        )}
      </main>
    </div>
  )
}
