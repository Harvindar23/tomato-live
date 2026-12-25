import type { FormEvent } from 'react'
import { useState } from 'react'
import { ArrowRight, ShieldCheck } from 'lucide-react'
import { request } from './api'
import type { Session } from './api'
import { useAction } from './useWorkspace'

export function AccountGate({ onLogin, demoPage }: { onLogin: (session: Session) => void; demoPage: boolean }) {
  const [registering, setRegistering] = useState(false)
  const { busy, error, run } = useAction()

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const login = { username: form.get('username'), password: form.get('password') }
    void run(async () => {
      if (registering) {
        await request('/api/auth/register', 'POST', undefined, { ...login, name: form.get('name') })
      }
      onLogin(await request<Session>('/api/auth/login', 'POST', undefined, login))
    })
  }

  return <div className="login-grid">
    <section className="card login-card">
      <div className="panel-title"><span className="badge-icon"><ShieldCheck size={20} /></span>
        <div><h2>{registering ? 'Create a customer account' : 'Sign in'}</h2>
          <p>{registering ? 'Start placing and tracking orders.' : 'Your account determines what you can access.'}</p></div>
      </div>
      <form className="role-form" onSubmit={submit} key={String(registering)}>
        {registering && <label>Name<input name="name" required maxLength={100} autoComplete="name" /></label>}
        <label>Username<input name="username" required maxLength={64} autoComplete="username"
          pattern={registering ? '[A-Za-z0-9][A-Za-z0-9._-]{2,63}' : undefined} /></label>
        <label>Password<input name="password" type="password" required maxLength={72}
          minLength={registering ? 12 : undefined} autoComplete={registering ? 'new-password' : 'current-password'} /></label>
        <button className="primary" disabled={busy}>{busy ? 'Working…' : registering ? 'Create account' : 'Sign in'}<ArrowRight size={17} /></button>
      </form>
      {error && <p className="error" role="alert">{error}</p>}
      <button type="button" className="link-button" onClick={() => setRegistering(!registering)} disabled={busy}>
        {registering ? 'Back to sign in' : 'Create a customer account'}
      </button>
    </section>
    <section className="card role-guide">
      <h2>{demoPage ? 'Test accounts' : 'Who uses Tomato Live?'}</h2>
      {demoPage ? <>
        <p>Each account signs in separately. Test accounts work when demo accounts are enabled.</p>
        <dl>
          <div><dt>Customer</dt><dd><code>demo-customer</code></dd></div>
          <div><dt>Restaurant</dt><dd><code>demo-restaurant</code></dd></div>
          <div><dt>Rider</dt><dd><code>demo-rider</code></dd></div>
          <div><dt>Test password</dt><dd><code>TomatoDemo2026!</code></dd></div>
        </dl>
        <p>Use separate tabs to keep each role signed in.</p>
      </> : <dl>
        <div><dt>Customer</dt><dd>Place an order and track its delivery.</dd></div>
        <div><dt>Restaurant</dt><dd>Handle paid orders and notify dispatch when food is ready.</dd></div>
        <div><dt>Rider</dt><dd>Share your location and handle assigned deliveries.</dd></div>
      </dl>}
    </section>
  </div>
}
