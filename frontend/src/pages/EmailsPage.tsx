import { useCallback, useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { api, ApiError, type Email, type User } from '../api'
import EmailCard from '../components/EmailCard'

/** Seznam nactenych e-mailu (puvodni text) s tlacitkem pro anonymni verzi u kazdeho. */
export default function EmailsPage() {
  const navigate = useNavigate()
  const [user, setUser] = useState<User | null>(null)
  const [emails, setEmails] = useState<Email[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const me = await api.me()
      if (!me.authenticated) {
        navigate('/', { replace: true })
        return
      }
      setUser(me)
      setEmails(await api.emails())
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        navigate('/', { replace: true })
        return
      }
      setError(e instanceof Error ? e.message : 'Neznámá chyba')
    } finally {
      setLoading(false)
    }
  }, [navigate])

  useEffect(() => {
    load()
  }, [load])

  const logout = async () => {
    await api.logout().catch(() => {})
    navigate('/', { replace: true })
  }

  return (
    <main className="emails">
      <header className="topbar">
        <div>
          <h1>Doručená pošta</h1>
          {user && <p className="muted">{user.email}</p>}
        </div>
        <div className="actions">
          <button onClick={load} disabled={loading}>{loading ? 'Načítám…' : 'Načíst znovu'}</button>
          <button onClick={logout}>Odhlásit</button>
        </div>
      </header>

      {error && <p className="alert">{error}</p>}

      {emails === null && loading && <p className="muted">Načítám e-maily z Gmailu…</p>}
      {emails !== null && emails.length === 0 && <p className="muted">Ve schránce nejsou žádné e-maily.</p>}

      <div className="list">
        {emails?.map((m) => <EmailCard key={m.id} email={m} />)}
      </div>
    </main>
  )
}
