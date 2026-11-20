import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { api } from '../api'

/** Uvodni stranka: student zada svou Gmail adresu a prihlasi se pres Google (OAuth 2.0). */
export default function ConnectPage() {
  const [email, setEmail] = useState('')
  const [params] = useSearchParams()
  const navigate = useNavigate()

  // Uz prihlasen -> rovnou na e-maily
  useEffect(() => {
    api.me().then((u) => u.authenticated && navigate('/emails', { replace: true })).catch(() => {})
  }, [navigate])

  const submit = (e: FormEvent) => {
    e.preventDefault()
    window.location.href = api.loginUrl(email.trim())
  }

  return (
    <main className="connect">
      <form className="card connect-card" onSubmit={submit}>
        <h1>Studijní asistent</h1>
        <p className="muted">Prototyp anonymizace · Tým06</p>

        {params.get('error') && (
          <p className="alert">Přihlášení se nepodařilo. Zkuste to znovu a povolte přístup ke Gmailu.</p>
        )}

        <label htmlFor="email">Gmail adresa</label>
        <input
          id="email"
          type="email"
          placeholder="jmeno@gmail.com"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />

        <button type="submit" className="primary">Připojit Gmail</button>
        <Link to="/demo" className="button-link">Vyzkoušet AI bez Gmailu</Link>

        <ul className="notes">
          <li>Přihlášení proběhne bezpečně přes Google – heslo zadáváte jen u Googlu, aplikace ho nikdy nevidí.</li>
          <li>Aplikace žádá pouze oprávnění <code>gmail.readonly</code> – poštu jen čte, nic nemaže ani neodesílá.</li>
          <li>Obsah e-mailů se neukládá, drží se jen v paměti nejvýše 15 minut.</li>
        </ul>
      </form>
    </main>
  )
}
