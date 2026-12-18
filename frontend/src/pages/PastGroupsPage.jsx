import { useEffect, useState } from 'react'
import { api } from '../api.js'
import TopBar from '../components/TopBar.jsx'
import { PastRow } from './HomePage.jsx'

export default function PastGroupsPage() {
  const [list, setList] = useState(null)
  useEffect(() => { api.myGroups().then((d) => setList(d.ended)).catch(() => setList([])) }, [])
  return (
    <div className="page bg-soft">
      <TopBar title="지난 모임" to="/" />
      <main className="pad-20-16">
        {list?.length === 0 && <div className="empty-card">끝난 모임이 없어요.</div>}
        {list?.length > 0 && <div className="list-card">{list.map((g) => <PastRow key={g.id} g={g} />)}</div>}
      </main>
    </div>
  )
}
