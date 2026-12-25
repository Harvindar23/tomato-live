import { useState } from 'react'
import { LogOut, Route } from 'lucide-react'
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
  const workspace = session ? workspaces[session.role] : undefined

  return <>
    <header className="top"><div className="top-inner">
      <a className="brand" href="/app/"><span className="brand-icon"><Route size={22} /></span><strong>Tomato<span>Live</span></strong></a>
      <div className="top-end">
        {session && <button className="secondary" onClick={() => setSession(undefined)}><LogOut size={15} /> Sign out</button>}
      </div>
    </div></header>
    <main className={session ? "page" : "page welcome"}>
      <section className="intro"><div>
        <p className="eyebrow">{workspace?.label ?? 'TOMATO LIVE'}</p>
        <h1>{workspace?.title ?? 'Food at your doorstep'}</h1>
        <p>{session ? `Signed in as ${session.name}` : 'Order a meal and follow it from kitchen to doorstep.'}</p>
      </div></section>
      {session && workspace ? <workspace.View session={session} /> : <AccountGate onLogin={setSession} />}
      <footer><span>Tomato Live</span><span>Food delivery</span></footer>
    </main>
  </>
}
