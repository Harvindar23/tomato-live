import { MessageCircle, Send, X } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { request } from './api'
import type { Order, Session, Support } from './api'
import { OrderRef } from './OrderList'
import { useAction } from './useWorkspace'

type Turn = { question: string; reply: Support }

export function OrderChat({ order, session }: { order: Order; session: Session }) {
  const [open, setOpen] = useState(false)
  const [draft, setDraft] = useState('')
  const [turns, setTurns] = useState<Turn[]>([])
  const { busy, error, run } = useAction()
  const history = useRef<HTMLDivElement>(null)
  const last = turns.at(-1)?.reply.tool

  useEffect(() => {
    if (history.current) history.current.scrollTop = history.current.scrollHeight
  }, [turns, busy, open])

  function ask(text: string) {
    const question = text.trim()
    if (busy || !question) return
    void run(async () => {
      const reply = await request<Support>('/api/support/ask', 'POST', session.token, { order_id: order.id, question })
      setTurns(previous => [...previous.slice(-19), { question, reply }])
      if (text === draft) setDraft('')
    })
  }

  if (!open) return <button className="chat-launch" onClick={() => setOpen(true)}>
    <MessageCircle size={20} /> Ask Tomato AI
  </button>

  return <section className="order-chat" aria-label="Order support" onKeyDown={event => {
    if (event.key === 'Escape') setOpen(false)
  }}>
    <div className="chat-head">
      <div><h2>Tomato AI</h2><small>{order.restaurant} · <OrderRef order={order} /></small></div>
      <button aria-label="Close chat" onClick={() => setOpen(false)}><X size={20} /></button>
    </div>
    <div className="chat-history" ref={history} role="log">
      <p>Ask about this delivery, a delay or your receipt.</p>
      {turns.map(({ question, reply }, index) => <div key={index}>
        <p className="chat-question">{question}</p>
        <p className="answer">{reply.answer}</p>
        <small>{reply.mode === 'gemini' ? 'Gemini' : 'Local fallback'} · Order records</small>
      </div>)}
      {busy && <p>Checking your order…</p>}
      {error && <p className="error" role="alert">{error}</p>}
    </div>
    <div className="questions">
      {last !== 'get_order_status' && <button disabled={busy} onClick={() => ask('Where is my order?')}>Where is my order?</button>}
      {last !== 'get_delay_reason' && <button disabled={busy} onClick={() => ask('Why is my order late?')}>Why is it late?</button>}
      {last !== 'get_receipt' && <button disabled={busy} onClick={() => ask('Show my receipt')}>My receipt</button>}
    </div>
    <form onSubmit={event => { event.preventDefault(); ask(draft) }}>
      <input autoFocus aria-label="Order question" placeholder="Ask about this order…" value={draft}
        maxLength={500} disabled={busy} onChange={event => setDraft(event.target.value)} />
      <button aria-label="Send message" disabled={busy || !draft.trim()}><Send size={18} /></button>
    </form>
    <small>Questions may go to Google Gemini. Leave out personal details.</small>
  </section>
}

export function DelayCheck({ session, order }: { session: Session; order: Order }) {
  const [reply, setReply] = useState<Support>()
  const { busy, error, run } = useAction()
  return <div>
    <button className="secondary" disabled={busy} onClick={() => run(async () => {
      setReply(await request<Support>('/api/admin/orders/' + order.id + '/delay', 'POST', session.token))
    })}>{busy ? 'Checking…' : 'Check delay'}</button>
    {reply && <p className="answer">{reply.answer} · {reply.mode === 'gemini' ? 'Gemini' : 'Local fallback'}</p>}
    {error && <p role="alert">{error}</p>}
  </div>
}
