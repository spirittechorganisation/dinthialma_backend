package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.contribution.codeList.MotifRejetCahier;
import com.africa.dinthialma_backend.contribution.dto.RepriseImportResponse;
import com.africa.dinthialma_backend.contribution.reprise.CahierCsv;
import com.africa.dinthialma_backend.contribution.reprise.ControleCahier;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.support.Fixtures;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Import du cahier (B41, lot 3) : lecture du CSV et contrôle des lignes")
class CahierCsvTest {

  private static byte[] utf8(String texte) {
    return texte.getBytes(StandardCharsets.UTF_8);
  }

  @Nested
  @DisplayName("lecture du fichier")
  class Lecture {

    @Test
    @DisplayName(
        "en-tête dans n'importe quel ordre, accents et majuscules, BOM, CRLF, lignes vides,"
            + " guillemets ; numéro de ligne du fichier conservé")
    void lectureTolerante() {
      String texte =
          "\uFEFFMontant;Téléphone;DATE;Commentaire\r\n"
              + "1000;221770000101;02/11/2026;\"page 1; colonne B\"\r\n"
              + "\r\n"
              + "500;221770000102;03/11/2026;\"dit \"\"Ndeye\"\"\"\r\n";

      List<CahierCsv.Ligne> lignes = CahierCsv.lire(utf8(texte));

      assertThat(lignes).hasSize(2);
      assertThat(lignes.get(0))
          .isEqualTo(
              new CahierCsv.Ligne(2, "221770000101", "02/11/2026", "1000", "page 1; colonne B"));
      assertThat(lignes.get(1).numero()).isEqualTo(4);
      assertThat(lignes.get(1).note()).isEqualTo("dit \"Ndeye\"");
    }

    @Test
    @DisplayName("séparateur virgule ou tabulation ; note absente ; ligne courte complétée à vide")
    void separateurs() {
      assertThat(CahierCsv.lire(utf8("tel,date,somme\n221770000101,02/11/2026,1000")).get(0))
          .isEqualTo(new CahierCsv.Ligne(2, "221770000101", "02/11/2026", "1000", ""));
      assertThat(CahierCsv.lire(utf8("telephone\tjour\tmontant\n221770000101\t02/11/2026")).get(0))
          .isEqualTo(new CahierCsv.Ligne(2, "221770000101", "02/11/2026", "", ""));
    }

    @Test
    @DisplayName("Windows-1252 (tableur Windows) : accents lus correctement")
    void windows1252() {
      byte[] octets =
          "telephone;date;montant;note\n221770000101;02/11/2026;1000;réglé à Thiès"
              .getBytes(Charset.forName("windows-1252"));

      assertThat(CahierCsv.lire(octets).get(0).note()).isEqualTo("réglé à Thiès");
    }

    @Test
    @DisplayName(
        "fichier inexploitable : vide, blanc, plus de 1 Mo, colonnes manquantes, sans ligne, plus"
            + " de 10 000 lignes")
    void illisible() {
      assertThatThrownBy(() -> CahierCsv.lire(null)).isInstanceOf(CahierCsv.CahierIllisible.class);
      assertThatThrownBy(() -> CahierCsv.lire(utf8(" \n \n"))).hasMessageContaining("vide");
      assertThatThrownBy(() -> CahierCsv.lire(new byte[CahierCsv.OCTETS_MAX + 1]))
          .hasMessageContaining("1 Mo");
      assertThatThrownBy(() -> CahierCsv.lire(utf8("telephone;note\n1;2")))
          .hasMessageContaining("date, montant");
      assertThatThrownBy(() -> CahierCsv.lire(utf8("telephone;date;montant\n\n")))
          .hasMessageContaining("aucune ligne");

      StringBuilder trop = new StringBuilder("telephone;date;montant\n");
      for (int i = 0; i <= CahierCsv.LIGNES_MAX; i++) {
        trop.append("1;2;3\n");
      }
      assertThatThrownBy(() -> CahierCsv.lire(utf8(trop.toString())))
          .hasMessageContaining("10000 lignes");
    }

    @ParameterizedTest(name = "« {0} » → {1}")
    @CsvSource(
        delimiter = '|',
        value = {
          "1000|1000",
          "1 000|1000",
          "1.000|1000",
          "1,000|1000",
          "100 000 F|100000",
          "2500 FCFA|2500",
          "1000,00|1000",
          "1000.0|1000",
          "1000,50|",
          "0|",
          "-500|",
          "abc|",
          "1.2.3|",
          "100000001|"
        })
    @DisplayName("montants")
    void montants(String valeur, String attendu) {
      Optional<BigDecimal> lu = CahierCsv.montant(valeur);
      if (attendu == null) {
        assertThat(lu).isEmpty();
      } else {
        assertThat(lu).contains(new BigDecimal(attendu));
      }
    }

    @ParameterizedTest(name = "« {0} » → {1}")
    @CsvSource(
        delimiter = '|',
        value = {
          "02/11/2026|2026-11-02",
          "2/1/2026|2026-01-02",
          "02-11-2026|2026-11-02",
          "02.11.2026|2026-11-02",
          "2026-11-02|2026-11-02",
          "31/02/2026|",
          "02/11/26|",
          "hier|"
        })
    @DisplayName("dates")
    void dates(String valeur, String attendu) {
      Optional<LocalDate> lue = CahierCsv.date(valeur);
      if (attendu == null) {
        assertThat(lue).isEmpty();
      } else {
        assertThat(lue).contains(LocalDate.parse(attendu));
      }
    }

    @Test
    @DisplayName("téléphones : séparateurs, + et 00 retirés ; lettres refusées")
    void telephones() {
      assertThat(CahierCsv.chiffres("+221 77 000 01 01")).isEqualTo("221770000101");
      assertThat(CahierCsv.chiffres("00221-77.000.01.01")).isEqualTo("221770000101");
      assertThat(CahierCsv.chiffres("(77) 000/01/01")).isEqualTo("770000101");
      assertThat(CahierCsv.chiffres("77 ABC")).isEmpty();
    }
  }

  @Nested
  @DisplayName("contrôle des lignes")
  class Controle {

    private static final LocalDate DEBUT = LocalDate.of(2026, 12, 10);
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 5);

    private final Tontine tontine = Fixtures.tontine(Fixtures.user("Gestionnaire"));
    private final TontineMembre awa = membre("Awa", "221770000101", 1);
    private final TontineMembre binta = membre("Binta", "221770000102", 2);

    private TontineMembre membre(String prenom, String phone, int ordre) {
      User u = Fixtures.user(prenom);
      u.setPhone(phone);
      return Fixtures.membre(tontine, u, ordre);
    }

    private ControleCahier.Resultat controler(List<TontineMembre> membres, String... lignes) {
      return ControleCahier.controler(
          CahierCsv.lire(utf8("telephone;date;montant;note\n" + String.join("\n", lignes))),
          membres,
          DEBUT,
          AUJOURDHUI);
    }

    private static List<MotifRejetCahier> motifs(ControleCahier.Resultat r) {
      return r.lignes().stream().map(RepriseImportResponse.Ligne::getMotif).toList();
    }

    @Test
    @DisplayName(
        "lignes acceptées : membre par numéro complet ou local, note conservée, identité dans le"
            + " rapport")
    void acceptees() {
      ControleCahier.Resultat r =
          controler(
              List.of(awa, binta),
              "221770000101;01/12/2026;1000;  page 3 ",
              "770000102;02/12/2026;500;");

      assertThat(r.rejetees()).isZero();
      assertThat(r.versements())
          .extracting(ControleCahier.Versement::membre)
          .containsExactly(awa, binta);
      assertThat(r.versements().get(0).note()).isEqualTo("page 3");
      assertThat(r.versements().get(1).note()).isNull();
      assertThat(r.lignes().get(0).getFirstName()).isEqualTo("Awa");
      assertThat(r.lignes().get(0).isAcceptee()).isTrue();
    }

    @Test
    @DisplayName(
        "rejets : champ manquant, téléphone illisible, membre inconnu, date future, date au début"
            + " de la tontine, montant, note trop longue, doublon du même jour")
    void rejets() {
      ControleCahier.Resultat r =
          controler(
              List.of(awa, binta),
              ";01/12/2026;1000;",
              "12;01/12/2026;1000;",
              "221779999999;01/12/2026;1000;",
              "221770000101;06/12/2026;1000;",
              "221770000101;10/12/2026;1000;",
              "221770000101;01/12/2026;0;",
              "221770000101;01/12/2026;1000;" + "x".repeat(501),
              "221770000102;01/12/2026;1000;",
              "221770000102;01/12/2026;300;");

      assertThat(motifs(r))
          .containsExactly(
              MotifRejetCahier.CHAMP_MANQUANT,
              MotifRejetCahier.TELEPHONE_INVALIDE,
              MotifRejetCahier.MEMBRE_INCONNU,
              MotifRejetCahier.DATE_FUTURE,
              MotifRejetCahier.DATE_NON_ANTERIEURE,
              MotifRejetCahier.MONTANT_INVALIDE,
              MotifRejetCahier.NOTE_TROP_LONGUE,
              null,
              MotifRejetCahier.DOUBLON);
      assertThat(r.rejetees()).isEqualTo(8);
      assertThat(r.lignes().get(8).getMessage()).contains("ligne 9");
      // Une ligne rejetée garde ce qui a été lu, pour aider à corriger
      assertThat(r.lignes().get(2).getDate()).isEqualTo(LocalDate.of(2026, 12, 1));
    }

    @Test
    @DisplayName(
        "numéro local partagé par deux membres : ambigu ; un membre sans téléphone est ignoré")
    void ambigu() {
      TontineMembre homonyme = membre("Coumba", "223770000101", 3);
      TontineMembre sansTel = membre("Sans", "221000000000", 4);
      sansTel.getUser().setPhone(null);

      ControleCahier.Resultat r =
          controler(
              List.of(awa, homonyme, sansTel),
              "770000101;01/12/2026;1000;",
              "223770000101;01/12/2026;1000;");

      assertThat(motifs(r)).containsExactly(MotifRejetCahier.MEMBRE_AMBIGU, null);
      assertThat(r.versements().get(0).membre()).isSameAs(homonyme);
    }
  }
}
