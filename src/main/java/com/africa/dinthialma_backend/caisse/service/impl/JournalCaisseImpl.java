package com.africa.dinthialma_backend.caisse.service.impl;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.caisse.codeList.ReferenceMouvement;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import com.africa.dinthialma_backend.caisse.repository.MouvementCaisseRepository;
import com.africa.dinthialma_backend.caisse.service.interfaces.JournalCaisse;
import com.africa.dinthialma_backend.contribution.entity.Cotisation;
import com.africa.dinthialma_backend.epargne.codeList.NatureRetrait;
import com.africa.dinthialma_backend.epargne.entity.RetraitEpargne;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.tontine.entity.CycleGagnant;
import com.africa.dinthialma_backend.tontine.entity.CycleTontine;
import com.africa.dinthialma_backend.tontine.entity.DistributionEvenementielle;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class JournalCaisseImpl implements JournalCaisse {

  private final MouvementCaisseRepository repository;
  private final Clock horloge;

  /** Écriture d'un mouvement : un objet par appel, montant signé ramené à un sens. */
  private record Ecriture(
      Tontine tontine,
      TypeMouvement type,
      SensMouvement sens,
      BigDecimal montant,
      LocalDateTime date,
      TontineMembre membre,
      ReferenceMouvement referenceType,
      UUID referenceId,
      String libelle,
      User par,
      UUID inverseDe) {}

  // ─── Cotisations ─────────────────────────────────────────────────────────

  @Override
  public MouvementCaisse cotisationValidee(Cotisation cotisation, User par) {
    return ecrire(
        entreeCotisation(
            cotisation,
            cotisation.getMontant(),
            dateOu(cotisation.getDateValidation()),
            "Cotisation validée · " + tour(cotisation.getCycle()),
            par));
  }

  @Override
  public void cotisationCorrigee(Cotisation cotisation, BigDecimal ancienMontant, User par) {
    inverserEntreeCotisation(
        cotisation,
        "Correction du montant (ancien : "
            + francs(ancienMontant)
            + " F) · "
            + tour(cotisation.getCycle()),
        par);
    ecrire(
        entreeCotisation(
            cotisation,
            cotisation.getMontant(),
            maintenant(),
            "Cotisation corrigée · " + tour(cotisation.getCycle()),
            par));
  }

  @Override
  public void cotisationAnnulee(Cotisation cotisation, User par, String motif) {
    inverserEntreeCotisation(
        cotisation,
        "Cotisation annulée"
            + (motif != null && !motif.isBlank() ? " : " + motif.trim() : "")
            + " · "
            + tour(cotisation.getCycle()),
        par);
  }

  private Ecriture entreeCotisation(
      Cotisation cotisation, BigDecimal montant, LocalDateTime date, String libelle, User par) {
    return new Ecriture(
        cotisation.getTontine(),
        TypeMouvement.COTISATION,
        SensMouvement.ENTREE,
        montant,
        date,
        cotisation.getMembre(),
        ReferenceMouvement.COTISATION,
        cotisation.getId(),
        libelle,
        par,
        null);
  }

  /** Inverse de l'entrée COTISATION encore en vigueur de cette cotisation, s'il y en a une. */
  private void inverserEntreeCotisation(Cotisation cotisation, String libelle, User par) {
    repository
        .findByReferenceTypeAndReferenceIdAndTypeOrderByCreatedAtDesc(
            ReferenceMouvement.COTISATION, cotisation.getId(), TypeMouvement.COTISATION)
        .stream()
        .filter(m -> m.getSens() == SensMouvement.ENTREE && m.getInverseDe() == null)
        .filter(m -> !repository.existsByInverseDe(m.getId()))
        .findFirst()
        .ifPresent(
            entree ->
                ecrire(
                    new Ecriture(
                        cotisation.getTontine(),
                        TypeMouvement.COTISATION,
                        SensMouvement.SORTIE,
                        entree.getMontant(),
                        maintenant(),
                        cotisation.getMembre(),
                        ReferenceMouvement.COTISATION,
                        cotisation.getId(),
                        libelle,
                        par,
                        entree.getId())));
  }

  @Override
  public void soldesDepartFiges(Tontine tontine, List<Cotisation> soldes, User par) {
    for (Cotisation solde : soldes) {
      LocalDateTime date =
          solde.getDatePaiement() != null
              ? solde.getDatePaiement()
              : tontine.getDateDebutReelle() != null
                  ? tontine.getDateDebutReelle().atStartOfDay()
                  : maintenant();
      ecrire(
          new Ecriture(
              tontine,
              TypeMouvement.SOLDE_DEPART,
              SensMouvement.ENTREE,
              solde.getMontant(),
              date,
              solde.getMembre(),
              ReferenceMouvement.COTISATION,
              solde.getId(),
              "Solde de départ (cahier)",
              par,
              null));
    }
  }

  // ─── Tours rotatifs ──────────────────────────────────────────────────────

  @Override
  public void tourRemis(CycleTontine cycle, User par) {
    LocalDateTime date = maintenant();
    ecrire(
        horsMembre(
            cycle,
            TypeMouvement.AVANCE_GESTIONNAIRE,
            SensMouvement.ENTREE,
            cycle.getMontantAvance(),
            date,
            "Avance du gestionnaire · " + tour(cycle),
            par));
    ecrire(
        horsMembre(
            cycle,
            TypeMouvement.COMMISSION_GESTIONNAIRE,
            SensMouvement.SORTIE,
            cycle.getMontantCommission(),
            date,
            "Commission du gestionnaire · " + tour(cycle),
            par));
  }

  @Override
  public void jackpotRemis(CycleGagnant gagnant, BigDecimal montant, boolean complement, User par) {
    CycleTontine cycle = gagnant.getCycle();
    ecrire(
        new Ecriture(
            cycle.getTontine(),
            TypeMouvement.JACKPOT,
            SensMouvement.SORTIE,
            montant,
            maintenant(),
            gagnant.getMembre(),
            ReferenceMouvement.GAGNANT,
            gagnant.getId(),
            (complement ? "Complément de jackpot · " : "Jackpot remis · ") + tour(cycle),
            par,
            null));
  }

  @Override
  public void tourRegularise(
      CycleTontine cycle, BigDecimal ecartCommission, BigDecimal ecartAvance) {
    LocalDateTime date = maintenant();
    if (ecartAvance != null && ecartAvance.signum() > 0) {
      ecrire(
          horsMembre(
              cycle,
              TypeMouvement.AVANCE_GESTIONNAIRE,
              SensMouvement.ENTREE,
              ecartAvance,
              date,
              "Avance du gestionnaire · " + tour(cycle),
              null));
    } else if (ecartAvance != null && ecartAvance.signum() < 0) {
      ecrire(
          horsMembre(
              cycle,
              TypeMouvement.REMBOURSEMENT_AVANCE,
              SensMouvement.SORTIE,
              ecartAvance.negate(),
              date,
              "Avance du gestionnaire remboursée · " + tour(cycle),
              null));
    }
    ecrire(
        horsMembre(
            cycle,
            TypeMouvement.COMMISSION_GESTIONNAIRE,
            SensMouvement.SORTIE,
            ecartCommission,
            date,
            "Commission du gestionnaire (régularisation) · " + tour(cycle),
            null));
  }

  private Ecriture horsMembre(
      CycleTontine cycle,
      TypeMouvement type,
      SensMouvement sens,
      BigDecimal montant,
      LocalDateTime date,
      String libelle,
      User par) {
    return new Ecriture(
        cycle.getTontine(),
        type,
        sens,
        montant,
        date,
        null,
        ReferenceMouvement.CYCLE,
        cycle.getId(),
        libelle,
        par,
        null);
  }

  // ─── Épargne événementielle ──────────────────────────────────────────────

  @Override
  public void distributionFinale(
      CycleTontine cycle, List<DistributionEvenementielle> parts, User par) {
    LocalDateTime date = maintenant();
    BigDecimal commission = BigDecimal.ZERO;
    for (DistributionEvenementielle part : parts) {
      ecrire(
          new Ecriture(
              cycle.getTontine(),
              TypeMouvement.DISTRIBUTION,
              SensMouvement.SORTIE,
              part.getMontantNet(),
              date,
              part.getMembre(),
              ReferenceMouvement.DISTRIBUTION,
              part.getId(),
              "Part de la distribution finale",
              par,
              null));
      if (part.getMontantCommission() != null) {
        commission = commission.add(part.getMontantCommission());
      }
    }
    ecrire(
        horsMembre(
            cycle,
            TypeMouvement.COMMISSION_GESTIONNAIRE,
            SensMouvement.SORTIE,
            commission,
            date,
            "Commission du gestionnaire · distribution finale",
            par));
  }

  @Override
  public MouvementCaisse retraitRemis(RetraitEpargne retrait, User par) {
    return ecrire(
        new Ecriture(
            retrait.getTontine(),
            TypeMouvement.RETRAIT,
            SensMouvement.SORTIE,
            retrait.getMontant(),
            dateOu(retrait.getDateRemise()),
            retrait.getMembre(),
            ReferenceMouvement.RETRAIT,
            retrait.getId(),
            retrait.getNature() == NatureRetrait.TOTAL
                ? "Retrait d'épargne (total)"
                : "Retrait d'épargne (partiel)",
            par,
            null));
  }

  @Override
  public void retraitAnnule(RetraitEpargne retrait, User par, String motif) {
    repository
        .findByReferenceTypeAndReferenceIdAndTypeOrderByCreatedAtDesc(
            ReferenceMouvement.RETRAIT, retrait.getId(), TypeMouvement.RETRAIT)
        .stream()
        .filter(m -> m.getSens() == SensMouvement.SORTIE && m.getInverseDe() == null)
        .filter(m -> !repository.existsByInverseDe(m.getId()))
        .findFirst()
        .ifPresent(
            sortie ->
                ecrire(
                    new Ecriture(
                        retrait.getTontine(),
                        TypeMouvement.RETRAIT,
                        SensMouvement.ENTREE,
                        sortie.getMontant(),
                        dateOu(retrait.getDateAnnulation()),
                        retrait.getMembre(),
                        ReferenceMouvement.RETRAIT,
                        retrait.getId(),
                        "Retrait annulé" + (motif != null ? " : " + motif : ""),
                        par,
                        sortie.getId())));
  }

  @Override
  public MouvementCaisse ajustement(
      Tontine tontine, SensMouvement sens, BigDecimal montant, String motif, User par) {
    return ecrire(
        new Ecriture(
            tontine,
            TypeMouvement.AJUSTEMENT,
            sens,
            montant,
            maintenant(),
            null,
            ReferenceMouvement.AJUSTEMENT,
            null,
            "Ajustement : " + motif,
            par,
            null));
  }

  // ─── Écriture ────────────────────────────────────────────────────────────

  /**
   * Écrit le mouvement ; montant absent ou nul : rien ; négatif : sens inverse, montant positif (un
   * écart qui baisse est une correction).
   */
  private MouvementCaisse ecrire(Ecriture e) {
    if (e.montant() == null || e.montant().signum() == 0) {
      return null;
    }
    boolean negatif = e.montant().signum() < 0;
    MouvementCaisse mouvement =
        repository.save(
            MouvementCaisse.builder()
                .tontine(e.tontine())
                .type(e.type())
                .sens(negatif ? e.sens().inverse() : e.sens())
                .montant(e.montant().abs())
                .dateMouvement(e.date())
                .membre(e.membre())
                .referenceType(e.referenceType())
                .referenceId(e.referenceId())
                .libelle(libelle(e.libelle()))
                .creePar(e.par())
                .inverseDe(e.inverseDe())
                .reconstitue(false)
                .build());
    log.debug(
        "Mouvement de caisse – tontineId={} type={} sens={} montant={}",
        e.tontine().getId(),
        e.type(),
        mouvement.getSens(),
        mouvement.getMontant());
    return mouvement;
  }

  /** Libellé ramené à sa colonne (300). */
  private static String libelle(String libelle) {
    return libelle.length() <= 300 ? libelle : libelle.substring(0, 299) + "…";
  }

  private static String tour(CycleTontine cycle) {
    return cycle == null ? "" : "tour " + cycle.getNumeroCycle();
  }

  private static String francs(BigDecimal montant) {
    return montant == null ? "0" : montant.stripTrailingZeros().toPlainString();
  }

  private LocalDateTime dateOu(LocalDateTime date) {
    return date != null ? date : maintenant();
  }

  private LocalDateTime maintenant() {
    return LocalDateTime.now(horloge);
  }
}
