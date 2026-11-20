// Klient REST API backendu (Spring MVC controllery).

export type User = { authenticated: boolean; email: string | null; name: string | null }

export type Email = {
  id: string
  from: string
  subject: string
  date: string | null
  body: string
  truncated: boolean
}

export type PiiType = 'ODKAZ' | 'EMAIL' | 'TELEFON' | 'RODNE_CISLO' | 'TITUL' | 'OSOBA' | 'MOZNE_JMENO'

export type AnonymizedEmail = {
  id: string
  subject: string
  body: string
  counts: Partial<Record<PiiType, number>>
}

export type AnalysisDetails = {
  course: string | null
  originalTime: string | null
  newTime: string | null
  place: string | null
  person: string | null
  action: string | null
  deadline: string | null
  /** Nejdulezitejsi odkaz pro studenta (uz doplnena URL). */
  link: string | null
}

/** Vysledek AI pipeline (kroky 3-7) - jmena uz jsou doplnena zpet. */
export type Analysis = {
  status: 'OK' | 'NEVYHODNOCENO'
  category: string | null
  categoryLabel: string | null
  importance: 'VYSOKA' | 'STREDNI' | 'NIZKA'
  confidence: number | null
  raisedImportance: boolean
  summary: string | null
  details: AnalysisDetails
  /** Presne to, co odeslo do AI (se znackami [OSOBA_1]...). */
  sentSubject: string | null
  sentBody: string | null
  pseudonyms: Partial<Record<PiiType, number>>
  provider: string
  attempts: number
  durationMs: number
  error: string | null
}

export type DemoEmail = { from: string; subject: string; body: string }

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message)
  }
}

async function get<T>(url: string): Promise<T> {
  return request<T>(url, { headers: { Accept: 'application/json' } })
}

async function post<T>(url: string, body: unknown): Promise<T> {
  return request<T>(url, {
    method: 'POST',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

async function request<T>(url: string, init: RequestInit): Promise<T> {
  const res = await fetch(url, { credentials: 'same-origin', ...init })
  if (!res.ok) {
    let message = `Chyba ${res.status}`
    try {
      const body = await res.json()
      if (body?.detail) message = body.detail
      else if (body?.message) message = body.message
    } catch {
      /* odpoved neni JSON */
    }
    throw new ApiError(res.status, message)
  }
  return res.json() as Promise<T>
}

export const api = {
  me: () => get<User>('/api/me'),
  emails: () => get<Email[]>('/api/emails'),
  anonymized: (id: string) => get<AnonymizedEmail>(`/api/emails/${encodeURIComponent(id)}/anonymized`),
  /** Rozbor e-mailu z Gmailu pomoci AI (anonymizace -> AI -> doplneni udaju zpet). */
  analysis: (id: string) => get<Analysis>(`/api/emails/${encodeURIComponent(id)}/analysis`),
  /** Rozbor vlozeneho textu bez Gmailu. */
  demoAnalyze: (email: DemoEmail) => post<Analysis>('/api/demo/analyze', email),
  logout: () => fetch('/api/logout', { method: 'POST', credentials: 'same-origin' }),
  /** Presmerovani na prihlaseni Googlem; e-mail se preda jako login_hint. */
  loginUrl: (email: string) =>
    '/oauth2/authorization/google' + (email ? `?login_hint=${encodeURIComponent(email)}` : ''),
}
