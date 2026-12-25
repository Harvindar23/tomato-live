import { useState } from 'react'
import { ArrowUpRight, Code2, LogOut, Route } from 'lucide-react'
import { AccountGate } from './AccountGate'
import { AdminWorkspace } from './AdminWorkspace'
import { CustomerWorkspace } from './CustomerWorkspace'
import { RestaurantWorkspace, RiderWorkspace } from './StaffWorkspaces'
import type { Session } from './api'

const workspaces = {
  CUSTOMER: { title: 'Your deliveries', label: 'Customer', View: CustomerWorkspace },
  RESTAURANT: { title: 'Kitchen workspace', label: 'Restaurant', View: RestaurantWorkspace },
  RIDER: { title: 'Rider workspace', label: 'Rider', View: RiderWorkspace },
  ADMIN: { title: 'Account administration', label: 'Admin', View: AdminWorkspace },
}

export function App() {
  const [session, setSession] = useState<Session>()
  const demoPage = location.pathname.startsWith('/demo')
  const workspace = session ? workspaces[session.role] : undefined

  return <>
    <header className="top"><div className="top-inner">
      <a className="brand" href={demoPage ? '/demo/' : '/app/'}><span className="brand-icon"><Route size={22} /></span><strong>Tomato<span>Live</span></strong></a>
      <div className="top-end">
        {session?.demo && <span className="sandbox"><span /> Test account</span>}
        <a className="docs" href="/docs" target="_blank" rel="noreferrer"><Code2 size={16} /> API docs <ArrowUpRight size={14} /></a>
        {session && <button className="secondary" onClick={() => setSession(undefined)}><LogOut size={15} /> Sign out</button>}
      </div>
    </div></header>
    <main className="page">
      <section className="intro"><div>
        <p className="eyebrow">{workspace?.label ?? 'ORDER DISPATCH'}</p>
        <h1>{workspace?.title ?? 'Delivery control'}</h1>
        <p>{session ? `Signed in as ${session.name}` : 'One delivery, separate accounts for each role.'}</p>
      </div></section>
      {session && workspace ? <workspace.View session={session} /> : <AccountGate onLogin={setSession} demoPage={demoPage} />}
      <footer><span>Tomato Live</span><span>{demoPage || session?.demo ? 'Test payments only' : 'Order dispatch and tracking'}</span></footer>
    </main>
  </>
}
