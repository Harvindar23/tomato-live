import { Activity, ArrowRight, ArrowUpRight, Bike, Check, CircleHelp, Clock3, Code2, Package, RotateCcw, Route } from 'lucide-react'
import { RouteView } from './RouteView'
import { useDemo } from './useDemo'

const phases = [
  ['PLACED', 'Placed'],
  ['ACCEPTED', 'Accepted'],
  ['READY', 'Ready'],
  ['PICKED_UP', 'Picked up'],
  ['DELIVERED', 'Delivered'],
] as const

type Demo = ReturnType<typeof useDemo>

function nextAction(demo: Demo): { label: string; help: string; run?: () => void } {
  const { order } = demo
  if (!order) return { label: 'Create sample order', help: 'Create a sample customer, restaurant, and rider, then place a ₹349 order.', run: demo.start }
  if (order.payment_status !== 'SUCCEEDED') return { label: 'Verify mock payment', help: 'Use the signing secret configured on this sandbox.', run: demo.secret.trim() ? demo.confirmPayment : undefined }
  switch (order.status) {
    case 'PLACED': return { label: 'Accept as restaurant', help: 'The payment is verified. The restaurant can accept the order.', run: () => demo.update('ACCEPTED', 'Restaurant accepted order') }
    case 'ACCEPTED': return { label: 'Mark food ready', help: 'This queues the order for the background dispatch worker.', run: () => demo.update('READY', 'Order ready · dispatch queued') }
    case 'READY':
      if (order.rider_id) return { label: 'Confirm pickup', help: 'The assigned rider can collect the order and start moving toward drop-off.', run: () => demo.update('PICKED_UP', 'Rider picked up order') }
      return demo.offer
        ? { label: 'Accept rider offer', help: 'The worker made a live offer. The rider has up to 30 seconds to accept.', run: demo.acceptOffer }
        : { label: 'Waiting for rider offer', help: 'The worker is looking for the nearest eligible rider.' }
    case 'PICKED_UP': return { label: 'Mark delivered', help: 'The simulated rider moves every five seconds. Complete the delivery when ready.', run: () => demo.update('DELIVERED', 'Rider completed delivery') }
    default: return { label: 'Start another delivery', help: 'This delivery is closed. Start a new sandbox session to run it again.', run: demo.reset }
  }
}

function Workflow({ demo }: { demo: Demo }) {
  const action = nextAction(demo)
  const needsPayment = demo.order && demo.order.payment_status !== 'SUCCEEDED'
  return <section className="card workflow" aria-labelledby="workflow-title">
    <div className="panel-title"><span className="badge-icon"><Package size={19} /></span><div><h2 id="workflow-title">Run a delivery</h2><p>Use the actual order and rider APIs.</p></div></div>
    <div className="order-meta">
      <div><span>Order reference</span><strong>{demo.order ? `#${demo.order.id.slice(0, 8).toUpperCase()}` : 'No active order'}</strong></div>
      <div><span>Order total</span><strong>{demo.order ? `₹${demo.order.total.toFixed(2)}` : '—'}</strong></div>
    </div>
    <p id="action-help" className="action-help">{action.help}</p>
    {needsPayment && <label className="secret">Sandbox payment secret
      <input type="password" value={demo.secret} onChange={event => demo.setSecret(event.target.value)}
        autoComplete="off" spellCheck={false} placeholder="Enter your sandbox secret" />
    </label>}
    <button className="primary" disabled={demo.busy || !action.run} onClick={action.run} aria-describedby="action-help">
      {demo.busy ? 'Working…' : action.label}<ArrowRight size={17} />
    </button>
    {demo.error && <p role="alert" className="error">{demo.error}</p>}
    {demo.signalError && <p role="status" className="error">{demo.signalError}</p>}
  </section>
}

function Timeline({ demo }: { demo: Demo }) {
  const current = phases.findIndex(([status]) => status === demo.order?.status)
  return <section className="card timeline" aria-labelledby="timeline-title">
    <div className="panel-title"><span className="badge-icon"><Route size={19} /></span><div><h2 id="timeline-title">Order journey</h2><p>Lifecycle and dispatch activity.</p></div></div>
    <ol className="steps">
      {phases.map(([status, label], index) => <li key={status} className={index <= current ? 'reached' : ''}
        aria-current={index === current ? 'step' : undefined}>
        <span className="step-dot">{index < current ? <Check size={12} /> : index + 1}</span><span>{label}</span>
      </li>)}
    </ol>
    <div className="activity-heading"><Activity size={15} /> Activity</div>
    <ul className="events">
      {demo.activity.length ? demo.activity.map((entry, index) =>
        <li key={`${entry.time}-${index}`}><span>{entry.label}</span><time>{entry.time}</time></li>) :
        <li className="empty">Delivery events appear here after you place an order.</li>}
    </ul>
  </section>
}

export function App() {
  const demo = useDemo()
  const etaSeconds = demo.snapshot?.eta_seconds
  const eta = etaSeconds == null ? '—' : etaSeconds === 0 ? 'Arrived' : `${Math.ceil(etaSeconds / 60)} min`
  const state = demo.order?.status === 'READY' && demo.order.rider_id ? 'Rider assigned' :
    phases.find(([status]) => status === demo.order?.status)?.[1] ?? 'No order'

  return <>
    <header className="top"><div className="top-inner">
      <div className="brand"><span className="brand-icon"><Route size={22} /></span><strong>Tomato<span>Live</span></strong></div>
      <div className="top-end"><span className="sandbox"><span /> Sandbox</span>
        <a className="docs" href="/docs" target="_blank" rel="noreferrer"><Code2 size={16} /> API docs <ArrowUpRight size={14} /></a></div>
    </div></header>
    <main className="page">
      <section className="intro"><div><p className="eyebrow">ORDER DISPATCH</p><h1>Delivery control</h1>
        <p>Follow a sample order from the kitchen to the doorstep.</p></div>
        {!demo.order && demo.error && <button className="secondary" onClick={demo.reset} disabled={demo.busy}><RotateCcw size={16} /> Reset setup</button>}
      </section>
      <div className="layout">
        <div className="left"><Workflow demo={demo} /><Timeline demo={demo} /></div>
        <div className="right">
          <section className="card tracking" aria-labelledby="tracking-title">
            <div className="panel-title tracking-title"><span className="badge-icon"><Bike size={20} /></span>
              <div><h2 id="tracking-title">Live tracking</h2><p>Customer view</p></div>
              <span className={`stream ${demo.stream === 'Live' ? 'online' : ''}`} role="status"><span /> {demo.stream}</span>
            </div>
            <RouteView snapshot={demo.snapshot} />
            <div className="tracking-foot">
              <div><span><Package size={14} /> Order status</span><strong>{state}</strong></div>
              <div><span><Clock3 size={14} /> Estimated arrival</span><strong data-testid="eta">{eta}</strong></div>
            </div>
          </section>
          <section className="card support" aria-labelledby="support-title">
            <div className="panel-title"><span className="badge-icon"><CircleHelp size={19} /></span><div><h2 id="support-title">Order support</h2><p>Answers use the current order record.</p></div></div>
            <div className="questions">
              <button onClick={() => demo.ask('Where is my order?')} disabled={!demo.order || demo.busy}>Where is my order?</button>
              <button onClick={() => demo.ask('Why is my order late?')} disabled={!demo.order || demo.busy}>Why is it late?</button>
            </div>
            {demo.support && <p className="answer" role="status">{demo.support.answer}</p>}
          </section>
        </div>
      </div>
      <footer><span>Tomato Live</span><span>Demo orders and rider positions are simulated.</span></footer>
    </main>
  </>
}
