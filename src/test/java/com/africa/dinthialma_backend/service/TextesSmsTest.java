package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.notification.sms.Gsm7;
import com.africa.dinthialma_backend.notification.sms.TextesSms;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Modèles SMS : préfixe « Dinthialma : », 160 caractères au plus, alphabet GSM-7 de base, jamais «
 * Orange », même avec les valeurs les plus longues possibles.
 */
@DisplayName("TextesSms et Gsm7 – modèles des SMS")
class TextesSmsTest {

  /** Nom de tontine de 150 caractères (taille de la colonne), avec des caractères hors GSM-7. */
  private static final String NOM_MAX =
      ("Tontine des sœurs de l’Île-à-Morphil « Fête » 🎉 ").repeat(5).substring(0, 150);

  /** Montant le plus grand affichable (précision 12 des colonnes, avec marge). */
  private static final String MONTANT_MAX = "999999999999.00";

  private static final String MOTIF_MAX = "Motif très long… ".repeat(20);

  private static final String URL = "https://www.dinthialma.com";

  private static Map<String, String> modelesLesPlusLongs() {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("OTP", TextesSms.otp("123456"));
    m.put("JACKPOT", TextesSms.jackpotRemis(NOM_MAX, MONTANT_MAX + " FCFA"));
    m.put("RETRAIT_ACCEPTE", TextesSms.retraitAccepte(NOM_MAX, MONTANT_MAX));
    m.put("RETRAIT_REFUSE", TextesSms.retraitRefuse(NOM_MAX, MONTANT_MAX, MOTIF_MAX));
    m.put("RAPPEL_VEILLE", TextesSms.rappelVeille(NOM_MAX, new BigDecimal(MONTANT_MAX), "23h59"));
    m.put(
        "RAPPEL_HEURES_AVANT",
        TextesSms.rappelHeuresAvant(NOM_MAX, new BigDecimal(MONTANT_MAX), 24, "23h59"));
    m.put("RETRAIT_REMIS", TextesSms.retraitRemis(NOM_MAX, MONTANT_MAX, MONTANT_MAX));
    m.put("DISTRIBUTION_FINALE", TextesSms.distributionFinale(NOM_MAX, MONTANT_MAX, MONTANT_MAX));
    m.put("INVITATION", TextesSms.invitation(NOM_MAX, URL));
    return m;
  }

  @Test
  @DisplayName(
      "chaque modèle, valeurs maximales : préfixe, ≤ 160 caractères, GSM-7 de base, sans"
          + " « Orange » ni astérisque, nom tronqué par « ... »")
  void valeursMaximales() {
    modelesLesPlusLongs()
        .forEach(
            (nom, texte) -> {
              assertThat(texte).as(nom).startsWith("Dinthialma : ");
              assertThat(texte.length()).as(nom + " : " + texte).isLessThanOrEqualTo(160);
              assertThat(Gsm7.estBasique(texte)).as(nom + " : " + texte).isTrue();
              assertThat(texte.toLowerCase()).as(nom).doesNotContain("orange");
              assertThat(texte).as(nom).doesNotContain("*").doesNotContain("’");
            });
    assertThat(modelesLesPlusLongs().get("JACKPOT")).contains("...").contains("999 999 999 999 F");
  }

  @Test
  @DisplayName("valeurs courantes : textes exacts")
  void textesExacts() {
    assertThat(TextesSms.otp("123456"))
        .isEqualTo(
            "Dinthialma : votre code est 123456. Valable 10 min. Ne le communiquez à personne.");
    assertThat(TextesSms.jackpotRemis("Hebdo", "45000 FCFA"))
        .isEqualTo(
            "Dinthialma : félicitations ! Le jackpot de la tontine Hebdo vous revient : 45 000 F."
                + " Votre gestionnaire vous le remet.");
    assertThat(TextesSms.retraitAccepte("Tabaski", "15000"))
        .isEqualTo(
            "Dinthialma : votre demande de retrait de 15 000 F sur Tabaski est acceptée. Votre"
                + " gestionnaire vous remettra l'argent.");
    assertThat(TextesSms.retraitRefuse("Tabaski", "15000", "Solde à vérifier"))
        .isEqualTo(
            "Dinthialma : votre demande de retrait de 15 000 F sur Tabaski est refusée. Motif :"
                + " Solde à vérifier");
    assertThat(TextesSms.retraitRefuse("Tabaski", "15000", "  "))
        .isEqualTo("Dinthialma : votre demande de retrait de 15 000 F sur Tabaski est refusée.");
    assertThat(TextesSms.rappelVeille("Hebdo", null, "20h00"))
        .isEqualTo("Dinthialma : votre cotisation pour Hebdo est attendue demain avant 20h00.");
    assertThat(TextesSms.rappelHeuresAvant("Hebdo", new BigDecimal("5000"), 3, "20h00"))
        .isEqualTo(
            "Dinthialma : plus que 3 h ! Votre cotisation de 5 000 F pour Hebdo est attendue"
                + " avant 20h00.");
    assertThat(TextesSms.retraitRemis("Tabaski", "10000.00", "2500"))
        .isEqualTo(
            "Dinthialma : retrait de 10 000 F remis sur votre épargne Tabaski. Solde restant :"
                + " 2 500 F.");
    assertThat(TextesSms.distributionFinale("Tabaski", "98000", "100000"))
        .isEqualTo(
            "Dinthialma : la tontine Tabaski est terminée. Vous recevez 98 000 F (votre mise"
                + " totale : 100 000 F).");
    assertThat(TextesSms.invitation("Hebdo", URL))
        .isEqualTo(
            "Dinthialma : vous avez été ajouté(e) à la tontine Hebdo. Inscrivez-vous avec ce"
                + " numéro sur https://www.dinthialma.com pour suivre vos cotisations.");
  }

  @Test
  @DisplayName("montants : séparateur de milliers, « F », arrondi ; texte non numérique repris")
  void montants() {
    assertThat(TextesSms.francs(new BigDecimal("1250000.00"))).isEqualTo("1 250 000 F");
    assertThat(TextesSms.francs(new BigDecimal("499.5"))).isEqualTo("500 F");
    assertThat(TextesSms.francs((BigDecimal) null)).isEmpty();
    assertThat(TextesSms.francs((String) null)).isEmpty();
    assertThat(TextesSms.francs("4500 FCFA")).isEqualTo("4 500 F");
    assertThat(TextesSms.francs("environ 4 500")).isEqualTo("environ 4 500");
  }

  @Test
  @DisplayName(
      "Gsm7 : typographie remplacée, accents hors table retirés, émojis supprimés, table"
          + " d'extension évitée")
  void gsm7() {
    assertThat(Gsm7.normaliser("L’épargne «Fête» … – ça ê œ €5 [x] {y} a|b ~ 🎉  fin"))
        .isEqualTo("L'épargne \"Fete\" ... - ca e oe EUR5 (x) (y) a/b - fin");
    assertThat(Gsm7.normaliser(null)).isEmpty();
    assertThat(Gsm7.normaliser("Ligne 1\nLigne 2\tfin")).isEqualTo("Ligne 1 Ligne 2 fin");
    assertThat(Gsm7.estBasique("Dinthialma : à é è ù ì ò Ç Ä Ö Ñ Ü ä ö ñ ü @ £ $")).isTrue();
    assertThat(Gsm7.estBasique("ê")).isFalse();
    assertThat(Gsm7.estBasique("€")).isFalse();
    assertThat(Gsm7.estBasique("’")).isFalse();
  }
}
