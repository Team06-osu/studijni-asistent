import { useState, type ReactNode } from 'react'
import { api, type Analysis, type AnonymizedEmail, type Email, type PiiType } from '../api'
import AnalysisPanel from './AnalysisPanel'

const LABELS: Record<PiiType, string> = {
  ODKAZ: 'odkazy',
  OSOBA: 'osoby',
  MOZNE_JMENO: 'možná jména',
  EMAIL: 'e-maily',
  TELEFON: 'telefony',
  TITUL: 'tituly',
  RODNE_CISLO: 'rodná čísla',
}

/** Hvezdicky zvyraznime, at je videt, co anonymizace skryla. */
function highlight(text: string): ReactNode[] {
  return text.split(/(\*+)/).map((part, i) =>
    part.startsWith('*') ? <mark key={i}>{part}</mark> : part,
  )
}

function formatDate(iso: string | null) {
  return iso ? new Date(iso).toLocaleString('cs-CZ', { dateStyle: 'medium', timeStyle: 'short' }) : ''
}

export default function EmailCard({ email }: { email: Email }) {
  const [anon, setAnon] = useState<AnonymizedEmail | null>(null)
  const [showAnon, setShowAnon] = useState(false)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [analysis, setAnalysis] = useState<Analysis | null>(null)
  const [analyzing, setAnalyzing] = useState(false)

  const toggle = async () => {
    if (showAnon) {
      setShowAnon(false)
      return
    }
    if (!anon) {
      setLoading(true)
      setError(null)
      try {
        setAnon(await api.anonymized(email.id))
      } catch (e) {
        setError(e instanceof Error ? e.message : 'Anonymizace selhala')
        return
      } finally {
        setLoading(false)
      }
    }
    setShowAnon(true)
  }

  const analyze = async () => {
    setAnalyzing(true)
    setError(null)
    try {
      setAnalysis(await api.analysis(email.id))
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Analýza selhala')
    } finally {
      setAnalyzing(false)
    }
  }

  const counts = anon ?(Object.entries(anon.counts) as [PiiType, number][]).filter(([, n]) => n > 0) : []

  return (
    <article className={`card email ${showAnon ? 'is-anon' : ''}`}>
      <div className="email-content">
        {showAnon && anon ? (
          <>
            <h2>{highlight(anon.subject || '(bez předmětu)')}</h2>
            <p className="meta">Odesílatel skryt – do AI se nikdy neposílá · {formatDate(email.date)}</p>
            <div className="badges">
              {counts.length === 0 && <span className="badge">nic k anonymizaci</span>}
              {counts.map(([type, n]) => (
                <span key={type} className="badge">{LABELS[type]}: {n}</span>
              ))}
            </div>
            <pre className="body">{highlight(anon.body)}</pre>
          </>
        ) : (
          <>
            <h2>{email.subject || '(bez předmětu)'}</h2>
            <p className="meta">{email.from} · {formatDate(email.date)}</p>
            <pre className="body">{email.body}</pre>
          </>
        )}
        {email.truncated && <p className="muted small">Text zkrácen na 4 000 znaků (stejně jako pro AI).</p>}
        {error && <p className="alert">{error}</p>}
        {analysis && <AnalysisPanel analysis={analysis} />}
      </div>

      <div className="email-side">
        <button className={showAnon ? '' : 'primary'} onClick={toggle} disabled={loading}>
          {loading ? 'Anonymizuji…' : showAnon ? 'Zobrazit původní' : 'Zobrazit anonymní verzi'}
        </button>
        <button onClick={analyze} disabled={analyzing}>
          {analyzing ? 'AI pracuje…' : analysis ? 'Analyzovat znovu' : 'Analyzovat AI'}
        </button>
      </div>
    </article>
  )
}
