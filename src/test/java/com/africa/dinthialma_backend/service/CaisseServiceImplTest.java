package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.caisse.codeList.ReferenceMouvement;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.codeList.VisibiliteCaisse;
import com.africa.dinthialma_backend.caisse.dto.AjustementCaisseRequest;
import com.africa.dinthialma_backend.caisse.dto.CaisseResponse;
import com.africa.dinthialma_backend.caisse.dto.MouvementCaisseResponse;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import com.africa.dinthialma_backend.caisse.mapper.MouvementCaisseMapper;
import com.africa.dinthialma_backend.caisse.repository.MouvementCaisseRepository;
import com.africa.dinthialma_backend.caisse.service.impl.CaisseServiceImpl;
import com.africa.dinthialma_backend.caisse.service.interfaces.JournalCaisse;
import com.africa.dinthialma_backend.common.audit.AuditService;
import com.africa.dinthialma_backend.common.exception.BadRequestException;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.common.util.FichierExport;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.member.repository.TontineMembreRepository;
import com.africa.dinthialma_backend.support.Fixtures;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.repository.TontineRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/** Lecture de la caisse commune, droits de visibilité et ajustement du super-admin (B29). */
@ExtendWith(MockitoExtension.class)
@DisplayName("CaisseServiceImpl : lecture, visibilité, export, ajustement")
class CaisseServiceImplTest {

  @Mock private MouvementCaisseRepository repository;
  @Spy private MouvementCaisseMapper mapper = Mappers.getMapper(MouvementCaisseMapper.class);
  @Mock private JournalCaisse journalCaisse;
  @Mock private TontineRepository tontineRepository;
  @Mock private TontineMembreRepository membreRepository;
  @Mock private AccessControl accessControl;
  @Mock private AuditService auditService;
  @InjectMocks private CaisseServiceImpl service;

  private User gestionnaire;
  private User membreUser;
  private Tontine tontine;
  private TontineMembre membre;

  @BeforeEach
  void preparer() {
    gestionnaire = Fixtures.user("Awa");
    membreUser = Fixtures.user("Moussa");
    tontine = Fixtures.tontine(gestionnaire);
    tontine.setVisibiliteCaisse(VisibiliteCaisse.MEMBRES);
    membre = Fixtures.membre(tontine, membreUser, 1);
  }

  private void appelant(User user) throws CustomException {
    when(accessControl.utilisateur(user.getKeycloakId())).thenReturn(user);
  }

  private void tontineTrouvee() {
    when(tontineRepository.findByIdAndDeletedAtIsNull(tontine.getId()))
        .thenReturn(Optional.of(tontine));
  }

  private void totaux(String entrees, String sorties) {
    when(repository.totalParSens(tontine.getId(), SensMouvement.ENTREE))
        .thenReturn(new BigDecimal(entrees));
    when(repository.totalParSens(tontine.getId(), SensMouvement.SORTIE))
        .thenReturn(new BigDecimal(sorties));
  }

  // ─── Lecture et droits ───────────────────────────────────────────────────

  @Test
  @DisplayName("gestionnaire : solde = entrées − sorties, reprise ouverte signalée")
  void lireGestionnaire() throws CustomException {
    appelant(gestionnaire);
    tontineTrouvee();
    totaux("120000", "75000");
    tontine.setDateDebutReelle(LocalDate.of(2026, 1, 1));

    CaisseResponse r = service.lire(gestionnaire.getKeycloakId(), tontine.getId());

    assertThat(r.getCommune().getSolde()).isEqualByComparingTo("45000");
    assertThat(r.getCommune().getTotalEntrees()).isEqualByComparingTo("120000");
    assertThat(r.getCommune().getTotalSorties()).isEqualByComparingTo("75000");
    assertThat(r.isRepriseEnCours()).isTrue();
    assertThat(r.getVisibilite()).isEqualTo(VisibiliteCaisse.MEMBRES);
    verify(membreRepository, never()).existsByTontine_IdAndUser_IdAndDeletedAtIsNull(any(), any());
  }

  @Test
  @DisplayName("reprise figée ou absente : repriseEnCours false")
  void repriseFigee() throws CustomException {
    appelant(gestionnaire);
    tontineTrouvee();
    totaux("0", "0");
    tontine.setDateDebutReelle(LocalDate.of(2026, 1, 1));
    tontine.setRepriseFigeeLe(LocalDateTime.now());
    assertThat(service.lire(gestionnaire.getKeycloakId(), tontine.getId()).isRepriseEnCours())
        .isFalse();
    tontine.setDateDebutReelle(null);
    assertThat(service.lire(gestionnaire.getKeycloakId(), tontine.getId()).isRepriseEnCours())
        .isFalse();
  }

  @Test
  @DisplayName("super-admin : voit une caisse réservée au gestionnaire")
  void superAdmin() throws CustomException {
    User admin = Fixtures.user("Admin");
    appelant(admin);
    when(accessControl.estSuperAdmin(admin)).thenReturn(true);
    tontineTrouvee();
    totaux("10", "0");
    tontine.setVisibiliteCaisse(VisibiliteCaisse.GESTIONNAIRE);

    assertThat(service.lire(admin.getKeycloakId(), tontine.getId()).getCommune().getSolde())
        .isEqualByComparingTo("10");
  }

  @Test
  @DisplayName("membre (ACTIF, SUSPENDU ou SORTI) : voit la caisse ouverte aux membres")
  void membreVisible() throws CustomException {
    appelant(membreUser);
    tontineTrouvee();
    totaux("5000", "0");
    when(membreRepository.existsByTontine_IdAndUser_IdAndDeletedAtIsNull(
            tontine.getId(), membreUser.getId()))
        .thenReturn(true);

    assertThat(service.lire(membreUser.getKeycloakId(), tontine.getId()).getCommune().getSolde())
        .isEqualByComparingTo("5000");
  }

  @Test
  @DisplayName("membre, caisse réservée au gestionnaire : 403 CAISSE_NON_VISIBLE")
  void membreNonVisible() throws CustomException {
    appelant(membreUser);
    tontineTrouvee();
    tontine.setVisibiliteCaisse(VisibiliteCaisse.GESTIONNAIRE);
    when(membreRepository.existsByTontine_IdAndUser_IdAndDeletedAtIsNull(
            tontine.getId(), membreUser.getId()))
        .thenReturn(true);

    assertThatThrownBy(() -> service.lire(membreUser.getKeycloakId(), tontine.getId()))
        .isInstanceOf(ForbiddenException.class)
        .satisfies(
            e ->
                assertThat(((CustomException) e).getCode())
                    .isEqualTo(ErrorCode.CAISSE_NON_VISIBLE));
  }

  @Test
  @DisplayName("tontine antérieure (visibilité non renseignée) : réservée au gestionnaire")
  void visibiliteParDefaut() throws CustomException {
    appelant(membreUser);
    tontineTrouvee();
    tontine.setVisibiliteCaisse(null);
    when(membreRepository.existsByTontine_IdAndUser_IdAndDeletedAtIsNull(
            tontine.getId(), membreUser.getId()))
        .thenReturn(true);

    assertThatThrownBy(() -> service.lire(membreUser.getKeycloakId(), tontine.getId()))
        .isInstanceOf(ForbiddenException.class);
  }

  @Test
  @DisplayName("pas membre (ou membre supprimé) : 403 ; tontine inconnue : 404")
  void pasMembre() throws CustomException {
    User inconnu = Fixtures.user("Inconnu");
    appelant(inconnu);
    tontineTrouvee();
    assertThatThrownBy(() -> service.lire(inconnu.getKeycloakId(), tontine.getId()))
        .isInstanceOf(ForbiddenException.class)
        .satisfies(e -> assertThat(((CustomException) e).getCode()).isNull());

    UUID absente = UUID.randomUUID();
    when(tontineRepository.findByIdAndDeletedAtIsNull(absente)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.lire(inconnu.getKeycloakId(), absente))
        .isInstanceOf(NotFoundException.class);
  }

  // ─── Mouvements et export ────────────────────────────────────────────────

  private MouvementCaisse mouvement(TontineMembre m) {
    return MouvementCaisse.builder()
        .id(UUID.randomUUID())
        .tontine(tontine)
        .sens(SensMouvement.ENTREE)
        .type(TypeMouvement.COTISATION)
        .montant(new BigDecimal("1000.00"))
        .dateMouvement(LocalDateTime.of(2026, 12, 20, 9, 0))
        .membre(m)
        .referenceType(ReferenceMouvement.COTISATION)
        .referenceId(UUID.randomUUID())
        .libelle("Cotisation validée · tour 1")
        .creePar(gestionnaire)
        .reconstitue(true)
        .build();
  }

  @Test
  @DisplayName("mouvements : page filtrée, membre et auteur exposés")
  @SuppressWarnings("unchecked")
  void mouvements() throws CustomException {
    appelant(gestionnaire);
    tontineTrouvee();
    Pageable page = PageRequest.of(0, 20);
    when(repository.findAll(any(Specification.class), eq(page)))
        .thenReturn(new PageImpl<>(List.of(mouvement(membre))));

    Page<MouvementCaisseResponse> r =
        service.mouvements(
            gestionnaire.getKeycloakId(),
            tontine.getId(),
            List.of(TypeMouvement.COTISATION),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31),
            page);

    MouvementCaisseResponse m = r.getContent().get(0);
    assertThat(m.getMembreId()).isEqualTo(membre.getId());
    assertThat(m.getFirstName()).isEqualTo("Moussa");
    assertThat(m.getCreeParId()).isEqualTo(gestionnaire.getId());
    assertThat(m.getTontineId()).isEqualTo(tontine.getId());
    assertThat(m.getDate()).isEqualTo(LocalDateTime.of(2026, 12, 20, 9, 0));
    assertThat(m.isReconstitue()).isTrue();
  }

  @Test
  @DisplayName("période inversée (du > au) : 400 INVALID_PARAMETER")
  void periodeInversee() throws CustomException {
    appelant(gestionnaire);
    tontineTrouvee();
    assertThatThrownBy(
            () ->
                service.mouvements(
                    gestionnaire.getKeycloakId(),
                    tontine.getId(),
                    null,
                    LocalDate.of(2026, 12, 31),
                    LocalDate.of(2026, 12, 1),
                    PageRequest.of(0, 20)))
        .isInstanceOf(BadRequestException.class)
        .satisfies(
            e ->
                assertThat(((CustomException) e).getCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
  }

  @Test
  @DisplayName("export CSV : une ligne par mouvement, membre absent pour une commission")
  @SuppressWarnings("unchecked")
  void export() throws CustomException {
    appelant(gestionnaire);
    tontineTrouvee();
    MouvementCaisse commission = mouvement(null);
    commission.setType(TypeMouvement.COMMISSION_GESTIONNAIRE);
    commission.setSens(SensMouvement.SORTIE);
    commission.setReconstitue(false);
    when(repository.findAll(any(Specification.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(mouvement(membre), commission)));

    FichierExport f =
        service.exporter(gestionnaire.getKeycloakId(), tontine.getId(), null, null, null, "csv");

    String csv = new String(f.contenu(), StandardCharsets.UTF_8);
    assertThat(f.nomFichier()).isEqualTo("caisse-" + tontine.getId() + ".csv");
    assertThat(csv)
        .contains("Montant (FCFA)", "Moussa Test", "COMMISSION_GESTIONNAIRE", "oui", "non");
    assertThat(csv).contains(";1000;").doesNotContain("1000.00");
  }

  @Test
  @DisplayName("export : format autre que csv refusé")
  void exportFormat() {
    assertThatThrownBy(
            () ->
                service.exporter(
                    gestionnaire.getKeycloakId(), tontine.getId(), null, null, null, "pdf"))
        .isInstanceOf(BadRequestException.class);
  }

  // ─── Ajustement ──────────────────────────────────────────────────────────

  private AjustementCaisseRequest ajustement(String montant) {
    AjustementCaisseRequest r = new AjustementCaisseRequest();
    r.setSens(SensMouvement.ENTREE);
    r.setMontant(new BigDecimal(montant));
    r.setMotif("  Écart constaté au comptage ");
    return r;
  }

  @Test
  @DisplayName("ajustement : super-admin, verrou, écriture et audit")
  void ajuster() throws CustomException {
    User admin = Fixtures.user("Admin");
    appelant(admin);
    when(accessControl.estSuperAdmin(admin)).thenReturn(true);
    tontineTrouvee();
    MouvementCaisse ecrit = mouvement(null);
    ecrit.setType(TypeMouvement.AJUSTEMENT);
    when(journalCaisse.ajustement(
            tontine,
            SensMouvement.ENTREE,
            new BigDecimal("1000"),
            "Écart constaté au comptage",
            admin))
        .thenReturn(ecrit);

    MouvementCaisseResponse r =
        service.ajuster(admin.getKeycloakId(), tontine.getId(), ajustement("1000"));

    assertThat(r.getType()).isEqualTo(TypeMouvement.AJUSTEMENT);
    verify(tontineRepository).verrouiller(tontine.getId());
    verify(auditService).logCreate(admin, "mouvements_caisse", ecrit.getId());
    verify(auditService)
        .log(
            eq(admin),
            eq("mouvements_caisse"),
            eq(ecrit.getId()),
            eq("ajustement"),
            eq(null),
            anyString());
  }

  @Test
  @DisplayName("ajustement : gestionnaire refusé (403), centimes refusés (400)")
  void ajusterRefus() throws CustomException {
    appelant(gestionnaire);
    assertThatThrownBy(
            () -> service.ajuster(gestionnaire.getKeycloakId(), tontine.getId(), ajustement("10")))
        .isInstanceOf(ForbiddenException.class);

    User admin = Fixtures.user("Admin");
    appelant(admin);
    when(accessControl.estSuperAdmin(admin)).thenReturn(true);
    assertThatThrownBy(
            () -> service.ajuster(admin.getKeycloakId(), tontine.getId(), ajustement("10.50")))
        .isInstanceOf(BadRequestException.class)
        .satisfies(
            e ->
                assertThat(((CustomException) e).getCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
    verify(journalCaisse, never()).ajustement(any(), any(), any(), any(), any());
  }
}
