import { useState, type ReactNode } from 'react'
import type { Analysis, AnalysisDetails } from '../api'

const IMPORTANCE: Record<Analysis['importance'], string> = {
  VYSOKA: 'Vysoká důležitost',
  STREDNI: 'Střední důležitost',
  NIZKA: 'Nízká důležitost',
}

const DETAIL_LABELS: [keyof AnalysisDetails, string][] = [
  ['course', 'Předmět'],
  ['originalTime', 'Původní termín'],
  ['newTime', 'Nový termín'],
  ['place', 'Místo'],
  ['person', 'Osoba'],
  ['action', 'Co udělat'],
  ['deadline', 'Do kdy'],
  ['link', 'Odkaz'],
]

const URL_RE = /((?:https?:\/\/|www\.)[^\s<>"']+[^\s<>"'.,;:!?)])/g

/** Kratky popisek odkazu: domena + zacatek cesty. */
function shortUrl(url: string): string {
  const clean = url.replace(/^https?:\/\//, '')
  return clean.length > 48 ? clean.slice(0, 45) + '…' : clean
}

/** Odkazy (uz doplnene zpet za [ODKAZ_n]) jako klikatelne <a>; jen http(s), nic jineho se nespousti. */
function linkify(text: string): ReactNode[] {
  return text.split(URL_RE).map((part, i) => {
    if (i % 2 === 0) return part
    const href = part.startsWith('www.') ? `https://${part}` : part
    return (
      <a key={i} href={href} target="_blank" rel="noopener noreferrer nofollow" title={part}>
        {shortUrl(part)}
      </a>
    )
  })
}

/** Znacky [OSOBA_1] zvyraznime, at je videt, co odeslo do AI misto osobnich udaju. */
function highlightTokens(text: string): ReactNode[] {
  return text.split(/(\[[A-Z_]+_\d+\])/).map((part, i) =>
    /^\[[A-Z_]+_\d+\]$/.test(part) ? <mark key={i}>{part}</mark> : part,
  )
}

/** Vysledek AI: typ zpravy, dulezitost, shrnuti a podrobnosti (uz s doplnenymi jmeny). */
export default function AnalysisPanel({ analysis }: { analysis: Analysis }) {
  const [showSent, setShowSent] = useState(false)
  const ok = analysis.status === 'OK'
  const details = DETAIL_LABELS.filter(([key]) => analysis.details?.[key])

  return (
    <section className={`analysis ${ok ? '' : 'is-failed'}`}>
      <div className="analysis-head">
        {ok ? (
          <span className={`category cat-${analysis.category}`}>{analysis.categoryLabel}</span>
        ) : (
          <span className="category cat-failed">Nevyhodnoceno</span>
        )}
        <span className={`importance imp-${analysis.importance}`}>{IMPORTANCE[analysis.importance]}</span>
        {analysis.confidence !== null && (
          <span className="muted small-inline">jistota {Math.round(analysis.confidence * 100)} %</span>
        )}
      </div>

      {analysis.raisedImportance && ok && (
        <p className="muted small">Důležitost zvýšena – AI si nebyla jistá (jistota pod 60 %).</p>
      )}
      {!ok && <p className="alert">{analysis.error}</p>}

      {analysis.summary && <p className="summary">{linkify(analysis.summary)}</p>}

      {details.length > 0 && (
        <dl className="details">
          {details.map(([key, label]) => (
            <div key={key}>
              <dt>{label}</dt>
              <dd>{linkify(analysis.details[key] ?? '')}</dd>
            </div>
          ))}
        </dl>
      )}

      <div className="analysis-foot">
        <span className="muted small-inline">
          {analysis.provider} · {analysis.durationMs} ms{analysis.attempts > 1 ? ` · ${analysis.attempts} pokusy` : ''}
        </span>
        {analysis.sentBody !== null && (
          <button className="link" onClick={() => setShowSent((s) => !s)}>
            {showSent ? 'Skrýt' : 'Co odešlo do AI?'}
          </button>
        )}
      </div>

      {showSent && analysis.sentBody !== null && (
        <div className="sent">
          <p className="muted small">
            Do AI odešel jen tento text – osobní údaje nahrazeny značkami, odesílatel a přílohy se neposílají.
            Mapa značek zůstala jen v paměti serveru.
          </p>
          <h3>{highlightTokens(analysis.sentSubject || '(bez předmětu)')}</h3>
          <pre className="body">{highlightTokens(analysis.sentBody)}</pre>
        </div>
      )}
    </section>
  )
}
