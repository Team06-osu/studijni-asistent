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

export type PiiType = 'EMAIL' | 'TELEFON' | 'RODNE_CISLO' | 'TITUL' | 'OSOBA' | 'MOZNE_JMENO'

export type AnonymizedEmail = {
  id: string
  subject: string
  body: string
  counts: Partial<Record<PiiType, number>>
}

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message)
  }
}

async function get<T>(url: string): Promise<T> {
  const res = await fetch(url, { credentials: 'same-origin', headers: { Accept: 'application/json' } })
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
  logout: () => fetch('/api/logout', { method: 'POST', credentials: 'same-origin' }),
  /** Presmerovani na prihlaseni Googlem; e-mail se preda jako login_hint. */
  loginUrl: (email: string) =>
    '/oauth2/authorization/google' + (email ? `?login_hint=${encodeURIComponent(email)}` : ''),
}
