package com.africa.dinthialma_backend.notification.sms;

import java.text.Normalizer;
import java.util.Map;

/**
 * Alphabet GSM 03.38 (table de base) : un SMS qui n'emploie que ces caractères tient en 160
 * caractères ; un seul caractère hors table (émoji, « ’ », « ê », « ç »…) le fait passer en Unicode
 * (70 caractères par SMS, donc plusieurs SMS facturés). Les caractères de la table d'extension (« €
 * », « [ »…) comptent double : ils sont remplacés eux aussi.
 */
public final class Gsm7 {

  /** Table de base, sans le caractère d'échappement. */
  static final String BASIQUE =
      "@£$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?"
          + "¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà";

  /** Remplacements explicites, avant la suppression des accents. */
  private static final Map<Character, String> REMPLACEMENTS =
      Map.ofEntries(
          Map.entry('’', "'"),
          Map.entry('‘', "'"),
          Map.entry('`', "'"),
          Map.entry('´', "'"),
          Map.entry('“', "\""),
          Map.entry('”', "\""),
          Map.entry('«', "\""),
          Map.entry('»', "\""),
          Map.entry('…', "..."),
          Map.entry('–', "-"),
          Map.entry('—', "-"),
          Map.entry('\u00a0', " "),
          Map.entry('\u202f', " "),
          Map.entry('\t', " "),
          Map.entry('\n', " "),
          Map.entry('\r', " "),
          Map.entry('œ', "oe"),
          Map.entry('Œ', "OE"),
          Map.entry('ç', "c"),
          Map.entry('€', "EUR"),
          Map.entry('[', "("),
          Map.entry(']', ")"),
          Map.entry('{', "("),
          Map.entry('}', ")"),
          Map.entry('\\', "/"),
          Map.entry('|', "/"),
          Map.entry('^', " "),
          Map.entry('~', "-"));

  private Gsm7() {}

  /** Vrai si chaque caractère est dans la table de base (pas d'Unicode, rien qui compte double). */
  public static boolean estBasique(String texte) {
    return texte.chars().allMatch(c -> BASIQUE.indexOf(c) >= 0);
  }

  /**
   * Texte ramené à la table de base, sur une ligne : apostrophes et guillemets typographiques
   * remplacés, accents absents de la table retirés (« ê » → « e »), émojis et autres caractères
   * supprimés, espaces regroupés.
   */
  public static String normaliser(String texte) {
    if (texte == null) {
      return "";
    }
    StringBuilder sortie = new StringBuilder(texte.length());
    texte
        .codePoints()
        .forEach(
            cp -> {
              if (cp < Character.MIN_SUPPLEMENTARY_CODE_POINT) {
                char c = (char) cp;
                String remplacement = REMPLACEMENTS.get(c);
                if (remplacement != null) {
                  sortie.append(remplacement);
                } else if (BASIQUE.indexOf(c) >= 0) {
                  sortie.append(c);
                } else {
                  sortie.append(sansAccent(c));
                }
              }
              // au-delà du plan de base (émojis) : supprimé
            });
    return sortie.toString().replaceAll(" {2,}", " ").trim();
  }

  /** Lettre sans son accent si le résultat est dans la table de base, sinon rien. */
  private static String sansAccent(char c) {
    String decompose = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD);
    StringBuilder base = new StringBuilder();
    for (char d : decompose.toCharArray()) {
      if (BASIQUE.indexOf(d) >= 0) {
        base.append(d);
      }
    }
    return base.toString();
  }
}
