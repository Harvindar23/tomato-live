import type { FormEvent } from 'react'
import { useState } from 'react'
import { ArrowRight, Eye, EyeOff, ShieldCheck } from 'lucide-react'
import { request } from './api'
import type { Session } from './api'
import { useAction } from './useWorkspace'

export function AccountGate({ onLogin }: { onLogin: (session: Session) => void }) {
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
          <p>{registering ? 'Start placing and tracking orders.' : 'Welcome back to Tomato Live.'}</p></div>
      </div>
      <form className="role-form" onSubmit={submit} key={String(registering)}>
        {registering && <label>Name<input name="name" required maxLength={100} autoComplete="name" /></label>}
        <label>Username<input name="username" required maxLength={64} autoComplete="username"
          title="Use 3–64 letters, digits, dots, underscores or hyphens" pattern={registering ? '[A-Za-z0-9][A-Za-z0-9._\\-]{2,63}' : undefined} /></label>
        <PasswordField registering={registering} />
        {registering && <small>Use at least 12 characters for your password.</small>}
        <button className="primary" disabled={busy}>{busy ? 'Working…' : registering ? 'Create account' : 'Sign in'}<ArrowRight size={17} /></button>
      </form>
      {error && <p className="error" role="alert">{error}</p>}
      <button type="button" className="link-button" onClick={() => setRegistering(!registering)} disabled={busy}>
        {registering ? 'Back to sign in' : 'Create a customer account'}
      </button>
    </section>
  </div>
}

function PasswordField({ registering }: { registering: boolean }) {
  const [visible, setVisible] = useState(false)
  const action = visible ? 'Hide password' : 'Show password'
  return <div>
    <label htmlFor="account-password">Password</label>
    <div className="password-field">
      <input id="account-password" name="password" type={visible ? 'text' : 'password'} required maxLength={72}
        spellCheck={false} autoCapitalize="none" minLength={registering ? 12 : undefined}
        autoComplete={registering ? 'new-password' : 'current-password'} />
      <button type="button" aria-label={action} title={action} onClick={() => setVisible(!visible)}>
        {visible ? <EyeOff size={19} /> : <Eye size={19} />}
      </button>
    </div>
  </div>
}
