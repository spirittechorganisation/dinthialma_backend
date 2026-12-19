package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.common.exception.ConflictException;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.contribution.codeList.CotisationStatut;
import com.africa.dinthialma_backend.contribution.dto.AdminRecordCotisationRequest;
import com.africa.dinthialma_backend.contribution.dto.CotisationResponse;
import com.africa.dinthialma_backend.contribution.dto.SaisieGroupeeRequest;
import com.africa.dinthialma_backend.contribution.dto.SaisieGroupeeResponse;
import com.africa.dinthialma_backend.contribution.service.impl.SaisieGroupeeServiceImpl;
import com.africa.dinthialma_backend.contribution.service.interfaces.CotisationService;
import com.africa.dinthialma_backend.support.Fixtures;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.repository.TontineRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("SaisieGroupeeServiceImpl : saisie groupée des encaissements (B49)")
class SaisieGroupeeServiceImplTest {

  @Mock private CotisationService cotisationService;
  @Mock private TontineRepository tontineRepository;
  @Mock private AccessControl accessControl;

  @InjectMocks private SaisieGroupeeServiceImpl service;

  private User gestionnaire;
  private Tontine tontine;
  private final UUID cycleId = UUID.randomUUID();

  @BeforeEach
  void setUp() throws CustomException {
    gestionnaire = Fixtures.user("Gestionnaire");
    tontine = Fixtures.tontine(gestionnaire);
    lenient()
        .when(accessControl.utilisateur(gestionnaire.getKeycloakId()))
        .thenReturn(gestionnaire);
    lenient()
        .when(tontineRepository.findByIdAndDeletedAtIsNull(tontine.getId()))
        .thenReturn(Optional.of(tontine));
  }

  private static SaisieGroupeeRequest.Ligne ligne(UUID membreId, String montant) {
    SaisieGroupeeRequest.Ligne l = new SaisieGroupeeRequest.Ligne();
    l.setMembreId(membreId);
    l.setMontant(montant == null ? null : new BigDecimal(montant));
    return l;
  }

  private SaisieGroupeeRequest lot(SaisieGroupeeRequest.Ligne... lignes) {
    SaisieGroupeeRequest r = new SaisieGroupeeRequest();
    r.setCycleId(cycleId);
    r.setLignes(new ArrayList<>(List.of(lignes)));
    return r;
  }

  private static CotisationResponse creee(BigDecimal montant) {
    return CotisationResponse.builder()
        .id(UUID.randomUUID())
        .montant(montant)
        .statut(CotisationStatut.VALIDE)
        .build();
  }

  @Test
  @DisplayName(
      "ligne par ligne : réussites et échecs (code métier, code déduit du statut, erreur"
          + " inattendue) sans s'annuler ; totaux ; champs du lot et surcharges transmis")
  void ligneParLigne() throws Exception {
    UUID awa = UUID.randomUUID();
    UUID binta = UUID.randomUUID();
    UUID coumba = UUID.randomUUID();
    UUID dior = UUID.randomUUID();
    UUID fatou = UUID.randomUUID();
    SaisieGroupeeRequest.Ligne avecSurcharge = ligne(binta, "1500");
    avecSurcharge.setMethodePaiement("WAVE");
    avecSurcharge.setReferenceTransaction("REF-1");
    avecSurcharge.setNote("reçu au marché");
    SaisieGroupeeRequest r =
        lot(
            ligne(awa, null),
            avecSurcharge,
            ligne(coumba, null),
            ligne(dior, null),
            ligne(fatou, null));
    UUID echeanceId = UUID.randomUUID();
    LocalDateTime paye = LocalDateTime.of(2026, 12, 19, 18, 0);
    r.setEcheanceId(echeanceId);
    r.setMethodePaiement("CASH");
    r.setDatePaiement(paye);

    when(cotisationService.adminRecordCotisation(anyString(), eq(tontine.getId()), any()))
        .thenAnswer(
            i -> {
              AdminRecordCotisationRequest s = i.getArgument(2);
              if (s.getMembreId().equals(coumba)) {
                throw new ConflictException("déjà payé", ErrorCode.COTISATION_ALREADY_EXISTS);
              }
              if (s.getMembreId().equals(dior)) {
                throw new NotFoundException("Membre introuvable dans cette tontine");
              }
              if (s.getMembreId().equals(fatou)) {
                throw new IllegalStateException("panne");
              }
              return creee(s.getMontant());
            });

    SaisieGroupeeResponse res =
        service.enregistrer(gestionnaire.getKeycloakId(), tontine.getId(), r);

    assertThat(res.getTotal()).isEqualTo(5);
    assertThat(res.getEnregistrees()).isEqualTo(2);
    assertThat(res.getEchecs()).isEqualTo(3);
    assertThat(res.getMontantTotal()).isEqualByComparingTo("2500");
    assertThat(res.getResultats())
        .extracting(SaisieGroupeeResponse.Resultat::getLigne)
        .containsExactly(1, 2, 3, 4, 5);
    assertThat(res.getResultats())
        .extracting(SaisieGroupeeResponse.Resultat::getCode)
        .containsExactly(
            null,
            null,
            ErrorCode.COTISATION_ALREADY_EXISTS,
            ErrorCode.NOT_FOUND,
            ErrorCode.INTERNAL_ERROR);
    SaisieGroupeeResponse.Resultat premiere = res.getResultats().get(0);
    assertThat(premiere.isSucces()).isTrue();
    assertThat(premiere.getCotisationId()).isNotNull();
    assertThat(premiere.getStatut()).isEqualTo(CotisationStatut.VALIDE);
    assertThat(premiere.getMontant()).isEqualByComparingTo("1000");
    assertThat(res.getResultats().get(2).getMessage()).isEqualTo("déjà payé");
    assertThat(res.getResultats().get(2).getMembreId()).isEqualTo(coumba);

    ArgumentCaptor<AdminRecordCotisationRequest> saisies =
        ArgumentCaptor.forClass(AdminRecordCotisationRequest.class);
    verify(cotisationService, org.mockito.Mockito.times(5))
        .adminRecordCotisation(
            eq(gestionnaire.getKeycloakId()), eq(tontine.getId()), saisies.capture());
    AdminRecordCotisationRequest a = saisies.getAllValues().get(0);
    assertThat(a.getCycleId()).isEqualTo(cycleId);
    assertThat(a.getEcheanceId()).isEqualTo(echeanceId);
    assertThat(a.getMontant()).isEqualByComparingTo("1000");
    assertThat(a.getMethodePaiement()).isEqualTo("CASH");
    assertThat(a.getDatePaiement()).isEqualTo(paye);
    AdminRecordCotisationRequest b = saisies.getAllValues().get(1);
    assertThat(b.getMontant()).isEqualByComparingTo("1500");
    assertThat(b.getMethodePaiement()).isEqualTo("WAVE");
    assertThat(b.getReferenceTransaction()).isEqualTo("REF-1");
    assertThat(b.getNote()).isEqualTo("reçu au marché");
  }

  @Test
  @DisplayName("montant libre : ligne sans montant refusée (VALIDATION_ERROR), les autres passent")
  void montantLibre() throws Exception {
    tontine.setMontantLibre(true);
    UUID sansMontant = UUID.randomUUID();
    when(cotisationService.adminRecordCotisation(anyString(), any(), any()))
        .thenAnswer(i -> creee(((AdminRecordCotisationRequest) i.getArgument(2)).getMontant()));

    SaisieGroupeeResponse res =
        service.enregistrer(
            gestionnaire.getKeycloakId(),
            tontine.getId(),
            lot(ligne(sansMontant, null), ligne(UUID.randomUUID(), "750")));

    assertThat(res.getResultats().get(0).getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
    assertThat(res.getResultats().get(1).isSucces()).isTrue();
    assertThat(res.getMontantTotal()).isEqualByComparingTo("750");
    verify(cotisationService, never())
        .adminRecordCotisation(
            anyString(), any(), argThat(s -> sansMontant.equals(s.getMembreId())));
  }

  @Test
  @DisplayName(
      "droits vérifiés une fois pour tout le lot : tiers 403, tontine inconnue 404 ; SUPER_ADMIN"
          + " admis")
  void droits() throws Exception {
    User tiers = Fixtures.user("Tiers");
    when(accessControl.utilisateur(tiers.getKeycloakId())).thenReturn(tiers);
    SaisieGroupeeRequest r = lot(ligne(UUID.randomUUID(), null));

    assertThatThrownBy(() -> service.enregistrer(tiers.getKeycloakId(), tontine.getId(), r))
        .isInstanceOf(ForbiddenException.class);
    assertThatThrownBy(
            () -> service.enregistrer(gestionnaire.getKeycloakId(), UUID.randomUUID(), r))
        .isInstanceOf(NotFoundException.class);
    verify(cotisationService, never()).adminRecordCotisation(anyString(), any(), any());

    when(accessControl.estSuperAdmin(tiers)).thenReturn(true);
    when(cotisationService.adminRecordCotisation(anyString(), any(), any()))
        .thenReturn(creee(new BigDecimal("1000")));
    assertThat(service.enregistrer(tiers.getKeycloakId(), tontine.getId(), r).getEnregistrees())
        .isEqualTo(1);
  }
}
