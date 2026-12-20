package com.africa.dinthialma_backend.contribution.reprise;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.contribution.codeList.MotifRejetCahier;
import com.africa.dinthialma_backend.contribution.dto.RepriseImportResponse;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Contrôle des lignes du cahier importé (B41, lot 3), sans base : chaque ligne est acceptée ou
 * rejetée avec son motif. Membre reconnu par son téléphone parmi les membres de la tontine (numéro
 * complet, ou 9 derniers chiffres s'ils ne désignent qu'un membre) ; date antérieure au début de la
 * tontine dans l'application et pas dans le futur ; montant en francs entiers positif ; un seul
 * versement par membre et par jour.
 */
public final class ControleCahier {

  /** Longueur d'un numéro local sénégalais, sans indicatif. */
  private static final int CHIFFRES_LOCAUX = 9;

  private static final int NOTE_MAX = 500;
  private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private ControleCahier() {}

  /** Versement accepté, prêt à être enregistré. */
  public record Versement(TontineMembre membre, LocalDate date, BigDecimal montant, String note) {}

  /** Toutes les lignes (pour le rapport) et les seuls versements acceptés. */
  public record Resultat(List<RepriseImportResponse.Ligne> lignes, List<Versement> versements) {

    public int rejetees() {
      return lignes.size() - versements.size();
    }
  }

  /**
   * Contrôle chaque ligne.
   *
   * @param membres membres de la tontine (tout statut, hors retirés)
   * @param debutTontine date de début de la tontine dans l'application (exclue)
   * @param aujourdHui date du jour à Dakar (incluse)
   */
  public static Resultat controler(
      List<CahierCsv.Ligne> lignes,
      List<TontineMembre> membres,
      LocalDate debutTontine,
      LocalDate aujourdHui) {
    Annuaire annuaire = new Annuaire(membres);
    Map<String, Integer> dejaVus = new HashMap<>();
    List<RepriseImportResponse.Ligne> rapport = new ArrayList<>();
    List<Versement> versements = new ArrayList<>();
    for (CahierCsv.Ligne ligne : lignes) {
      Controle c = new Controle(ligne);
      c.verifier(annuaire, debutTontine, aujourdHui);
      if (c.motif == null) {
        String cle = c.membre.getId() + "|" + c.date;
        Integer precedente = dejaVus.putIfAbsent(cle, ligne.numero());
        if (precedente != null) {
          c.rejeter(
              MotifRejetCahier.DOUBLON,
              "Même membre et même jour que la ligne "
                  + precedente
                  + " : additionnez les montants sur une seule ligne");
        }
      }
      rapport.add(c.ligneDuRapport());
      if (c.motif == null) {
        versements.add(new Versement(c.membre, c.date, c.montant, c.note));
      }
    }
    return new Resultat(rapport, versements);
  }

  /** État du contrôle d'une ligne : le premier motif de rejet trouvé l'emporte. */
  private static final class Controle {
    private final CahierCsv.Ligne ligne;
    private final String note;
    private TontineMembre membre;
    private LocalDate date;
    private BigDecimal montant;
    private MotifRejetCahier motif;
    private String message;

    Controle(CahierCsv.Ligne ligne) {
      this.ligne = ligne;
      this.note = ligne.note() == null || ligne.note().isBlank() ? null : ligne.note().trim();
    }

    void verifier(Annuaire annuaire, LocalDate debutTontine, LocalDate aujourdHui) {
      if (ligne.telephone().isBlank() || ligne.date().isBlank() || ligne.montant().isBlank()) {
        rejeter(MotifRejetCahier.CHAMP_MANQUANT, "Téléphone, date et montant sont obligatoires");
        return;
      }
      membre(annuaire);
      lireDate(debutTontine, aujourdHui);
      lireMontant();
      if (motif == null && note != null && note.length() > NOTE_MAX) {
        rejeter(MotifRejetCahier.NOTE_TROP_LONGUE, "Note de plus de 500 caractères");
      }
    }

    private void membre(Annuaire annuaire) {
      String chiffres = CahierCsv.chiffres(ligne.telephone());
      if (chiffres.length() < 8 || chiffres.length() > 15) {
        rejeter(MotifRejetCahier.TELEPHONE_INVALIDE, "Numéro de téléphone illisible");
        return;
      }
      List<TontineMembre> trouves = annuaire.chercher(chiffres);
      if (trouves.isEmpty()) {
        rejeter(
            MotifRejetCahier.MEMBRE_INCONNU,
            "Aucun membre de la tontine avec ce numéro : ajoutez-le d'abord aux membres");
      } else if (trouves.size() > 1) {
        rejeter(
            MotifRejetCahier.MEMBRE_AMBIGU,
            "Plusieurs membres ont ce numéro local : écrivez-le avec l'indicatif");
      } else {
        membre = trouves.get(0);
      }
    }

    private void lireDate(LocalDate debutTontine, LocalDate aujourdHui) {
      Optional<LocalDate> lue = CahierCsv.date(ligne.date());
      if (lue.isEmpty()) {
        rejeter(MotifRejetCahier.DATE_INVALIDE, "Date illisible (attendu : JJ/MM/AAAA)");
        return;
      }
      date = lue.get();
      if (!date.isBefore(debutTontine)) {
        rejeter(
            MotifRejetCahier.DATE_NON_ANTERIEURE,
            "Le cahier s'arrête la veille du début dans l'application ("
                + JOUR.format(debutTontine)
                + ")");
      } else if (date.isAfter(aujourdHui)) {
        rejeter(MotifRejetCahier.DATE_FUTURE, "Date dans le futur");
      }
    }

    private void lireMontant() {
      Optional<BigDecimal> lu = CahierCsv.montant(ligne.montant());
      if (lu.isEmpty()) {
        rejeter(
            MotifRejetCahier.MONTANT_INVALIDE,
            "Montant illisible : francs entiers positifs (ex. 1000 ou 1 000)");
        return;
      }
      montant = lu.get();
    }

    void rejeter(MotifRejetCahier motifRejet, String explication) {
      if (motif == null) {
        motif = motifRejet;
        message = explication;
      }
    }

    RepriseImportResponse.Ligne ligneDuRapport() {
      User user = membre != null ? membre.getUser() : null;
      return RepriseImportResponse.Ligne.builder()
          .numero(ligne.numero())
          .telephone(ligne.telephone())
          .membreId(membre != null ? membre.getId() : null)
          .firstName(user != null ? user.getFirstName() : null)
          .lastName(user != null ? user.getLastName() : null)
          .date(date)
          .montant(montant)
          .note(note)
          .acceptee(motif == null)
          .motif(motif)
          .message(message)
          .build();
    }
  }

  /** Membres indexés par numéro complet et par leurs 9 derniers chiffres. */
  private static final class Annuaire {
    private final Map<String, List<TontineMembre>> parNumero = new HashMap<>();
    private final Map<String, List<TontineMembre>> parFin = new HashMap<>();

    Annuaire(List<TontineMembre> membres) {
      for (TontineMembre m : membres) {
        String tel = m.getUser() != null ? m.getUser().getPhone() : null;
        String chiffres = tel == null ? "" : CahierCsv.chiffres(tel);
        if (chiffres.isEmpty()) {
          continue;
        }
        parNumero.computeIfAbsent(chiffres, k -> new ArrayList<>()).add(m);
        if (chiffres.length() >= CHIFFRES_LOCAUX) {
          parFin.computeIfAbsent(fin(chiffres), k -> new ArrayList<>()).add(m);
        }
      }
    }

    /** Numéro complet d'abord ; un numéro local (9 chiffres) par la fin des numéros connus. */
    List<TontineMembre> chercher(String chiffres) {
      List<TontineMembre> exacts = parNumero.get(chiffres);
      if (exacts != null) {
        return distincts(exacts);
      }
      if (chiffres.length() == CHIFFRES_LOCAUX) {
        return distincts(parFin.getOrDefault(chiffres, List.of()));
      }
      return List.of();
    }

    private static String fin(String chiffres) {
      return chiffres.substring(chiffres.length() - CHIFFRES_LOCAUX);
    }

    private static List<TontineMembre> distincts(List<TontineMembre> membres) {
      Map<UUID, TontineMembre> uniques = new HashMap<>();
      membres.forEach(m -> uniques.putIfAbsent(m.getId(), m));
      return new ArrayList<>(uniques.values());
    }
  }
}
