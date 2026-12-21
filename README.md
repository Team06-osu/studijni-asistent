# Studijní asistent (Tým06)

Mobilní aplikace (PWA), která z Gmailu vybírá důležité školní e-maily a osobní údaje před odesláním do AI anonymizuje.
Běží na <https://studijni-asistent-958157353371.europe-west1.run.app> – v telefonu přes *Přidat na plochu*.

Původně prototyp kroků 1 a 3 pipeline z dokumentu *Architektura AI agenta* – **varianta A (regexy + slovník jmen)**:
přihlášení školním/Gmail účtem přes Google OAuth, načtení posledních 20 e-mailů a u každého
tlačítko **„Zobrazit anonymní verzi“**, která ukáže přesně to, co by odešlo do AI (osobní údaje → `*****`).

## Instalace do telefonu

Aplikace je PWA – nestahuje se z Google Play ani App Store, instaluje se přímo z prohlížeče.

**Android (Chrome)**
1. Otevři <https://studijni-asistent-958157353371.europe-west1.run.app> v **Chromu**
   (ne v prohlížeči uvnitř jiné aplikace, např. Messengeru nebo Gmailu).
2. Menu **⋮** → **Přidat na plochu** → **Nainstalovat** (případně *Nainstalovat a vytvořit zástupce*).
3. Aplikace se objeví mezi aplikacemi a na ploše.

**iPhone (Safari)**
1. Otevři stejnou adresu v **Safari**.
2. Tlačítko **Sdílet** → **Přidat na plochu**, nech zapnuté **Otevřít jako webovou aplikaci** → **Přidat**.

Poznámky:
- Přihlásit se zatím jde jen účtem, který je v Google OAuth přidaný jako testovací uživatel (aplikace je v režimu *Testing*).
- Aktualizace se stahují samy – po nasazení nové verze stačí aplikaci zavřít a znovu otevřít. Přeinstalace není potřeba.

## Struktura repozitáře

```
studijni-asistent/
├─ backend/          Spring Boot 4.1 (Java 25) – REST API, Gmail, anonymizace, testy
├─ frontend/         React 19 + TypeScript + Vite – stránka pro připojení a seznam e-mailů
├─ docs/             dokumentace projektu (Word)
├─ start.bat         spuštění backendu i frontendu jedním dvojklikem (Windows)
└─ README.md
```

## Dokumentace

| Dokument | Obsah |
|---|---|
| [`docs/Architektura_AI_agenta_Tym06.docx`](docs/Architektura_AI_agenta_Tym06.docx) | architektura AI agenta: pipeline, anonymizace regexy + slovník jmen, nástroje a verze, přechod na Gmail, Spring AI |
| [`docs/Prototyp_anonymizace_Tym06.docx`](docs/Prototyp_anonymizace_Tym06.docx) | technická dokumentace tohoto prototypu: struktura kódu, třídy, REST API, posloupnost anonymizace, nastavení, testy |

## Architektura (MVC)

| Vrstva | Kde | Technologie |
|---|---|---|
| **View** | `frontend/` | React 19 + TypeScript 7 + Vite 8 |
| **Controller** | `backend/.../controller` | Spring MVC REST (`/api/me`, `/api/emails`, `/api/emails/{id}/anonymized`) |
| **Model** | `backend/.../model`, `service`, `anonymization` | DTO záznamy, `GmailService`, `MailAnalysisService`, `RegexAnonymizer` |

```
React (5173) ──/api, /oauth2──► Vite proxy ──► Spring Boot 4.1 (8080) ──► Gmail API (gmail.readonly)
                                                  │
                                                  ├─ MailTextExtractor   krok 1: MIME/base64url/HTML → text (Jsoup)
                                                  ├─ Anonymizer          krok 3: RegexAnonymizer (A) | NerAnonymizer (B, později)
                                                  └─ Caffeine cache      max. 15 min, nic se neukládá trvale
```

### Co anonymizace skrývá (`RegexAnonymizer`)

| Typ | Jak |
|---|---|
| E-mail | regex `[\w.+-]+@[\w-]+(\.[\w-]+)+` – z adresy v textu i z hlaviček Od/Komu se navíc naučí jméno: `bogdan.walek@…` (jméno ze slovníku) i `kasian.holub@…` (tvar jméno.příjmení, i mimo slovník). Obecné adresy (`studijni.oddeleni@`, `no-reply@`, `info@`) a jednoslovné adresy se neučí. Porovnává se bez diakritiky (`jan.novak` → „Novák“, „Nováka“) |
| Telefon | `602 123 456`, `602123456`, `+420 …`, `00420-…` |
| Rodné číslo | `990101/1234` |
| Titul | před jménem (Mgr., Ing., prof., doc., RNDr. …) i za ním (Ph.D., CSc., DiS., MBA …) |
| Osoba | slovník ~300 křestních jmen se všemi pády (`resources/anonymization/first-names.txt`) + sousední slovo s velkým písmenem jako příjmení („Pavel Smolka“, „Vajgl Marek“), jméno za titulem, za pozdravem („Zdravíme Akim“), podpis za závěrem („Díky, Surý“), ženská příjmení na -ová/-ovou; jména z hlaviček Od/Komu a jméno přihlášeného studenta se skryjí v celém textu včetně skloňovaných tvarů |

| Možné jméno | **pojistka pro jména mimo slovník:** každé další slovo s velkým písmenem uprostřed věty, které není v `resources/anonymization/allowed-words.txt` („odevzdejte Kasianu Holubovi“, „u Holuba“, „Nguyen Van An“). Zůstanou data, časy, dny v týdnu, zkratky předmětů (KIP/7DZDB, ZS) a slova na začátku věty / za pomlčkou. Skrýt víc je bezpečnější než skrýt míň. |
| Není jméno | slovo u **lomítka** (IS/STAG, Moodle/Teams), slovo se **dvěma a více velkými písmeny za sebou** (IETF, StudyIS, NewsletterOU) a **název předmětu** za „přednáška / cvičení / předmět / kurz / zkouška / zápočet / úkol / hodina … (z, v, do, ZS 2026/2027 –)“ – např. „přednáška z Dobývání znalostí“. |

### Posloupnost anonymizace (`RegexAnonymizer.anonymize`)

1. **Pevné formáty (regexy):** e-mail, telefon, rodné číslo, titul. Z adres (v textu i v hlavičkách Od/Komu) ve tvaru `jmeno.prijmeni@…` se naučí jméno, i když není ve slovníku.
2. **Rozdělení na slova:** slova z kroku 1 se přeskočí, slova u lomítka = není jméno.
3. **Jména kolem titulu:** „Mgr. Ondřej Surý“, „Pavel Smolka, Ph.D.“
4. **Slovník + kontext:** jméno ze slovníku + sousední příjmení, -ová/-ovou, po pozdravu, podpis za závěrem.
5. **Známá jména v celém textu:** z hlaviček Od/Komu, z účtu studenta a naučená jména, i ve skloňovaných tvarech.
6. **Pojistka (Možné jméno):** zbylá slova s velkým písmenem uprostřed věty, pokud nejsou výjimkou.
7. **Maskování:** sloučit úseky (regexy mají přednost), nahradit `*` se zachováním mezer, spočítat nálezy podle typu.

Výjimky (lomítko, 2+ velká písmena za sebou, název předmětu, začátek věty, `allowed-words.txt`) se kontrolují v krocích 2–6.

Testy se skutečnými ukázkami: `backend/src/test/java/.../RegexAnonymizerTest.java`.

## AI pipeline (kroky 3–7)

Tlačítko **„Analyzovat AI“** u e-mailu (nebo stránka **/demo** bez Gmailu – vložený text):

```
předmět + text ─► [3] anonymizace se značkami   "Pavel Smolka" → [OSOBA_1], jan.novak@osu.cz → [EMAIL_1]
                      (mapa značek jen v paměti, do AI nikdy; stejná osoba i ve skloňování = stejná značka)
               ─► [4] prompt: instrukce zvlášť (system), e-mail jako ohraničená data <email>…</email>
               ─► [5] AI (max. 5 souběžně, timeout 20 s) – vrací JSON
               ─► [6] validace; neplatná odpověď → 1× znovu, pak NEVYHODNOCENO
               ─► [7] doplnění údajů zpět za značky; jistota < 0,6 → důležitá
```

Výstup: **kategorie** (zrušení výuky, přesun výuky, zpoždění, omluva, úkol/termín, zkouška, administrativa,
informace, ostatní), **důležitost**, **jistota**, **shrnutí** a **podrobnosti** (předmět, původní a nový termín,
místo, osoba, co udělat, do kdy). Fail-closed: když anonymizace selže, e-mail do AI neodejde.

| Třída | Krok |
|---|---|
| `anonymization/PseudonymMap` | značky `[OSOBA_1]` ↔ původní hodnoty, `restore()`, `sweep()` (druhá kontrola před odesláním) |
| `ai/PromptBuilder` | krok 4 |
| `ai/AiClient` – `AnthropicClaudeClient`, `OpenAiCompatibleClient`, `MockAiClient` | krok 5 |
| `ai/AiResponseParser` | krok 6 |
| `ai/MailAiPipeline` | kroky 3–7 dohromady |
| REST | `GET /api/emails/{id}/analysis`, `POST /api/demo/analyze` |

### Nastavení AI (`backend/.env`)

| Poskytovatel | `.env` | Cena (listopad 2026) |
|---|---|---|
| **Claude Haiku 5.5** (výchozí) | `AI_API_KEY=<týmový klíč z Claude Console>` | $0.10 / 1M vstup, $0.50 / 1M výstup ≈ $0.0003 za e-mail |
| bez AI | `AI_PROVIDER=mock` | zdarma – jen klíčová slova, pro vývoj |
| Google Gemini Flash-Lite | `AI_PROVIDER=openai`, `AI_API_KEY=<klíč z AI Studio>`, `AI_MODEL=gemini-3.1-flash-lite` | free tier (data může Google použít), placeně $0.25 / $1.50 |
| DeepSeek / OpenAI / OpenRouter / Ollama | `AI_PROVIDER=openai` + `AI_BASE_URL`, `AI_MODEL`, `AI_API_KEY` | podle poskytovatele |

> **Klíč na AI nikdy nepatří do kódu ani do gitu** – aplikace ho čte jen z proměnné `AI_API_KEY`
> (lokálně `backend/.env`, v Google Cloudu Secret Manager). Bez klíče backend nenastartuje
> s chybou „Chybí API klíč pro AI“; pro vývoj bez klíče nastavte `AI_PROVIDER=mock`.

Ceny ověřte na stránkách poskytovatele; přesný název modelu Gemini najdete v Google AI Studio.

## Požadavky

- JDK 25, Maven není potřeba (je přiložen `mvnw`)
- Node.js ≥ 22.12 (Vite 8) jen pro vývoj přes `npm run dev` – `./mvnw package` si Node stáhne sám (do `backend/target/node`)

## 1. Google Cloud – jednorázové nastavení (≈ 10 min)

1. <https://console.cloud.google.com/> → vytvořit projekt (např. `studijni-asistent`).
2. **APIs & Services → Library** → vyhledat **Gmail API** → **Enable**.
3. **APIs & Services → OAuth consent screen** (Google Auth Platform):
   - User type **External**, název aplikace, e-mail podpory.
   - **Data access / Scopes** → přidat `.../auth/gmail.readonly` (+ `openid`, `email`, `profile`).
   - **Audience → Test users** → přidat testovací účet (např. `tym301024@gmail.com`).
4. **APIs & Services → Credentials → Create credentials → OAuth client ID**
   - Application type: **Web application**
   - Authorized redirect URIs:
     - `http://localhost:5173/login/oauth2/code/google`
     - `http://localhost:8080/login/oauth2/code/google`
5. Zkopírovat **Client ID** a **Client secret** do `backend/.env` (podle `backend/.env.example`):

```
GOOGLE_CLIENT_ID=xxxx.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=GOCSPX-xxxx
```

> `.env` je v `.gitignore` – nikdy ho necommitujte.
> V testovacím režimu Google ukáže varování „neověřená aplikace“ (pokračovat přes *Advanced*)
> a přihlášení vyprší po 7 dnech – viz kap. 7 dokumentu.

## 2. Spuštění

### Jako jeden jar (frontend uvnitř) – http://localhost:8080

```bash
cd backend
.\mvnw.cmd package            # stáhne Node, npm ci, npm run build, výstup Vite → target/classes/static, testy, jar
java -jar target\backend-0.0.1-SNAPSHOT.jar   # spouštět ze složky backend (načte backend/.env)
```

Celá aplikace (React i API) běží z jedné adresy <http://localhost:8080> – bez Vite proxy, cookies i OAuth
na stejném originu. Obnovení stránky na podstránce (`/emails`, `/demo`) funguje: Spring vrátí `index.html`
a cestu vyřeší React Router (`SpaWebConfig`). `/api/**` a chybějící soubory dál vrací chybu.

### Vývoj (hot reload) – http://localhost:5173

**Nejjednodušší (Windows):** dvojklik na `start.bat` v této složce. Otevře dvě okna (backend a frontend),
počká, až aplikace nastartuje, a otevře prohlížeč. Zavřením obou oken se aplikace vypne.
Backend se přitom spouští bez buildu frontendu (`-Dskip.installnodenpm -Dskip.npm`), React běží z Vite.

Ručně:

```bash
# terminál 1 – backend
cd backend
.\mvnw.cmd spring-boot:run "-Dskip.installnodenpm" "-Dskip.npm"   # PowerShell; Linux/Mac: ./mvnw ... bez uvozovek

# terminál 2 – frontend
cd frontend
npm install
npm run dev
```

Otevřít <http://localhost:5173>, zadat Gmail adresu → **Připojit Gmail** → Google přihlášení
(povolit přístup ke Gmailu) → seznam e-mailů → **Zobrazit anonymní verzi**.

Vite proxy zachovává adresu (`changeOrigin: false`), takže i při vývoji jde OAuth callback i přesměrování
po přihlášení na `localhost:5173`. Obě redirect URI (5173 a 8080) musí být v Google Cloud povolené.

## Docker

Z kořene repozitáře sestavte image a spusťte kontejner:

```powershell
docker build -t studijni-asistent .
docker run --rm -p 8080:8080 --env-file backend/.env studijni-asistent
```

Otevřete <http://localhost:8080> – frontend je součástí jaru, takže v kontejneru běží celá aplikace.
Port lze změnit proměnnou `PORT` (`-e PORT=9090 -p 9090:9090`); pro přihlášení Gmailem ale musí být
odpovídající redirect URI (`http://localhost:9090/login/oauth2/code/google`) povolená v Google Cloud.
Bez `--env-file` (tj. bez `AI_API_KEY`) kontejner nenastartuje – klíč není v image ani v repozitáři.

V Cloud Run nastavte `GOOGLE_CLIENT_ID` a `GOOGLE_CLIENT_SECRET` jako proměnné prostředí služby a klíč na AI
předejte ze **Secret Manageru** (servisní účet Cloud Run potřebuje roli `Secret Manager Secret Accessor`):

```bash
gcloud secrets create anthropic-api-key --data-file=-        # vložit klíč, ukončit Ctrl+Z / Ctrl+D
gcloud run deploy studijni-asistent --source . --set-secrets=AI_API_KEY=anthropic-api-key:latest
```

Nový klíč (po zrušení starého) = jen nová verze secretu: `gcloud secrets versions add anthropic-api-key --data-file=-`.
Port nastavuje Cloud Run přes `PORT`.

## Nasazení (Google Cloud Run)

**Aplikace běží na <https://studijni-asistent-958157353371.europe-west1.run.app>**

- Účet `tym301024@gmail.com`, projekt `studijni-asistent` (`project-bd1fab00-11b5-4cb6-9cf`), region `europe-west1`,
  max. 1 instance, 1 GB RAM.
- **Každý push do `main` se nasadí sám** – Cloud Build trigger `deploy-main` podle [`cloudbuild.yaml`](cloudbuild.yaml)
  (build z `Dockerfile` → Artifact Registry → nová revize Cloud Run). Build trvá cca 5–8 min,
  průběh: Cloud Build → History.
- Klíče jsou v **Secret Manageru** a služba je čte jako proměnné prostředí:
  `anthropic-api-key` → `AI_API_KEY`, `google-client-id` → `GOOGLE_CLIENT_ID`, `google-client-secret` → `GOOGLE_CLIENT_SECRET`.
  Nová hodnota = nová verze secretu a pak nová revize (`gcloud run services update studijni-asistent --region europe-west1
  --update-secrets=AI_API_KEY=anthropic-api-key:latest`).
- `SERVER_FORWARD_HEADERS_STRATEGY=framework` – Spring za proxy Cloud Run vytváří `https://` redirect URI pro OAuth.
- OAuth klient je v témže projektu; povolené redirect URI: Cloud Run adresa, `localhost:8080` a `localhost:5173`
  (vše `/login/oauth2/code/google`). Přihlásit se mohou jen účty v *Audience → Test users*.

## Testy

```bash
cd backend
.\mvnw.cmd test               # PowerShell; v cmd: mvnw.cmd test; Linux/Mac: ./mvnw test
```

Rychleji bez buildu frontendu: `.\mvnw.cmd test "-Dskip.installnodenpm" "-Dskip.npm"`.
