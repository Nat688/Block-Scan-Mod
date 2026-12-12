package fr.blockscan;

/** Que faire d'un bloc selon la règle d'argent : message normal, message sans ping (jaune) ou aucun message. */
public enum MoneyMode {
    BASIC("blockscan.mode.basic"),
    NO_PING("blockscan.mode.no_ping"),
    NO_MESSAGE("blockscan.mode.no_message");

    /** Clé de traduction du libellé du bouton. */
    public final String translationKey;

    MoneyMode(String translationKey) { this.translationKey = translationKey; }
}
