package cz.osu.tym06.asistent.anonymization;

/** Druhy osobnich udaju, ktere anonymizace hleda. */
public enum PiiType {
    /**
     * Odkaz (URL) - skryje se cely: v adrese byvaji tokeny, e-maily a jmena. Do AI jde jen [ODKAZ_1]
     * (a domena jako napoveda), po odpovedi se doplni zpet. Prvni v poradi = pri prekryvu ma prednost.
     */
    ODKAZ,
    EMAIL,
    TELEFON,
    RODNE_CISLO,
    TITUL,
    OSOBA,
    /** Neznamé slovo s velkým písmenem uprostřed věty - pravděpodobně jméno, skryje se pro jistotu. */
    MOZNE_JMENO
}
