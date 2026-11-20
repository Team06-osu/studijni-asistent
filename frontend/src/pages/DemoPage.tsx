import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { api, type Analysis, type DemoEmail } from '../api'
import AnalysisPanel from '../components/AnalysisPanel'

/** Ukazkove e-maily (vymyslene osoby) - ruzne typy zprav. */
const SAMPLES: { label: string; email: DemoEmail }[] = [
  {
    label: 'Zrušení výuky',
    email: {
      from: 'doc. Ing. Pavel Smolka, Ph.D. <pavel.smolka@osu.cz>',
      subject: 'Přednáška z Databázových systémů odpadá',
      body: 'Dobrý den,\n\nzítřejší přednáška z Databázových systémů (KIP/7DZDB) odpadá z důvodu nemoci. '
        + 'Náhradní termín vám pošlu příští týden.\n\nS pozdravem\nPavel Smolka',
    },
  },
  {
    label: 'Přesun cvičení',
    email: {
      from: 'Mgr. Jana Nováková <jana.novakova@osu.cz>',
      subject: 'Změna termínu cvičení',
      body: 'Dobrý den,\n\ncvičení v úterý 25. 11. v 10:00 se přesouvá na čtvrtek 27. 11. ve 12:00, místnost C 304. '
        + 'Pokud vám termín nevyhovuje, napište mi na jana.novakova@osu.cz nebo volejte 602 123 456.\n\n'
        + 'Děkuji, Nováková',
    },
  },
  {
    label: 'Zpoždění',
    email: {
      from: 'Ondřej Surý <ondrej.sury@osu.cz>',
      subject: 'Dnešní seminář',
      body: 'Ahoj všichni,\n\nkvůli dopravní nehodě na D1 dorazím asi o 20 minut později. '
        + 'Seminář začneme v 10:20 místo v 10:00, prosím počkejte v učebně A 210.\n\nDíky, Surý',
    },
  },
  {
    label: 'Omluva studenta',
    email: {
      from: 'Kasian Holub <kasian.holub@student.osu.cz>',
      subject: 'Omluva z cvičení',
      body: 'Dobrý den, paní Nováková,\n\nomlouvám se, ale na středeční cvičení nebudu moci přijít, '
        + 'mám lékařské vyšetření. Úkol pošlu e-mailem do pátku.\n\nS pozdravem\nKasian Holub, 2. ročník',
    },
  },
  {
    label: 'Úkol s termínem',
    email: {
      from: 'Moodle OU <noreply@moodle.osu.cz>',
      subject: 'Korespondenční úkol č. 2 – termín odevzdání',
      body: 'Úkol Korespondenční úkol č. 2 v kurzu ZS 2026/2027 (KIP/7DZDB) je třeba odevzdat do neděle 30. 11. 2026 23:59. '
        + 'Hodnotí Ing. Jan Lata. Odevzdání přes Moodle, formát PDF.',
    },
  },
]

/** Demo bez Gmailu: vlozit e-mail -> anonymizace -> AI -> vysledek s doplnenymi udaji. */
export default function DemoPage() {
  const [email, setEmail] = useState<DemoEmail>(SAMPLES[0].email)
  const [result, setResult] = useState<Analysis | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setLoading(true)
    setError(null)
    try {
      setResult(await api.demoAnalyze(email))
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Analýza selhala')
    } finally {
      setLoading(false)
    }
  }

  const pick = (sample: DemoEmail) => {
    setEmail(sample)
    setResult(null)
  }

  return (
    <main className="emails">
      <header className="topbar">
        <div>
          <h1>Vyzkoušet AI bez Gmailu</h1>
          <p className="muted">Vložte e-mail – projde stejnou pipeline: anonymizace → AI → doplnění údajů zpět.</p>
        </div>
        <div className="actions">
          <Link to="/" className="button-link">Zpět</Link>
        </div>
      </header>

      <div className="samples">
        {SAMPLES.map((s) => (
          <button key={s.label} type="button" onClick={() => pick(s.email)}
            className={email === s.email ? 'is-active' : ''}>
            {s.label}
          </button>
        ))}
      </div>

      <form className="card demo-form" onSubmit={submit}>
        <label htmlFor="from">Od (do AI se neposílá – slouží jen jako nápověda pro anonymizaci)</label>
        <input id="from" value={email.from} onChange={(e) => setEmail({ ...email, from: e.target.value })} />

        <label htmlFor="subject">Předmět</label>
        <input id="subject" value={email.subject} onChange={(e) => setEmail({ ...email, subject: e.target.value })} />

        <label htmlFor="body">Text</label>
        <textarea id="body" rows={9} maxLength={4000} required value={email.body}
          onChange={(e) => setEmail({ ...email, body: e.target.value })} />

        <button type="submit" className="primary" disabled={loading}>
          {loading ? 'AI pracuje…' : 'Analyzovat'}
        </button>
      </form>

      {error && <p className="alert">{error}</p>}
      {result && (
        <div className="card demo-result">
          <AnalysisPanel analysis={result} />
        </div>
      )}
    </main>
  )
}
