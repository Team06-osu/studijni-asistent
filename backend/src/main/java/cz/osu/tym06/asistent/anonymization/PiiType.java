package cz.osu.tym06.asistent.anonymization;

/** Druhy osobnich udaju, ktere anonymizace hleda. */
public enum PiiType {
    EMAIL,
    TELEFON,
    RODNE_CISLO,
    TITUL,
    OSOBA,
    /** Neznamé slovo s velkým písmenem uprostřed věty - pravděpodobně jméno, skryje se pro jistotu. */
    MOZNE_JMENO
}
